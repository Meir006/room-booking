"""Tests for the rooms, taken-times and schedule endpoints. Uses an in-memory database."""
import datetime as dt

import pytest
from fastapi.testclient import TestClient
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker
from sqlalchemy.pool import StaticPool

from database import Base, get_db
from main import app
from models import ClassMeeting, Enrollment, Room, Student
from security import hash_password

engine = create_engine(
    "sqlite:///:memory:",
    connect_args={"check_same_thread": False},
    poolclass=StaticPool,
)
TestingSessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)


def t(text: str) -> dt.time:
    return dt.time.fromisoformat(text)


@pytest.fixture()
def db():
    Base.metadata.create_all(bind=engine)
    session = TestingSessionLocal()
    session.add_all([Room(code="A101", block="A", floor=1), Room(code="A201", block="A", floor=2)])
    session.commit()
    yield session
    session.close()
    Base.metadata.drop_all(bind=engine)


@pytest.fixture()
def client(db):
    def override_get_db():
        session = TestingSessionLocal()
        try:
            yield session
        finally:
            session.close()

    app.dependency_overrides[get_db] = override_get_db
    yield TestClient(app)
    app.dependency_overrides.clear()


def add_meeting(db, room, weekday, start="09:30", end="11:20", course="Course"):
    meeting = ClassMeeting(room_code=room, day_of_week=weekday, start_time=t(start),
                           end_time=t(end), course_name=course, instructor="Prof. X")
    db.add(meeting)
    db.flush()
    return meeting


def test_rooms_endpoint_lists_rooms(client):
    response = client.get("/api/uni/rooms")
    assert response.status_code == 200
    assert response.json() == [
        {"code": "A101", "block": "A", "floor": 1},
        {"code": "A201", "block": "A", "floor": 2},
    ]


def test_taken_endpoint_returns_dated_occupancy(client, db):
    add_meeting(db, "A101", 0)                 # Monday
    add_meeting(db, "A201", 1, "13:30", "15:20")  # Tuesday
    db.commit()

    response = client.get("/api/uni/rooms/taken", params={"from": "2026-12-07", "to": "2026-12-08"})

    assert response.status_code == 200
    assert response.json() == [
        {"room": "A101", "day": "2026-12-07", "start_time": "09:30:00", "end_time": "11:20:00"},
        {"room": "A201", "day": "2026-12-08", "start_time": "13:30:00", "end_time": "15:20:00"},
    ]


def test_taken_endpoint_does_not_expose_course_details(client, db):
    add_meeting(db, "A101", 0, course="Secret Course")
    db.commit()

    body = client.get("/api/uni/rooms/taken", params={"from": "2026-12-07", "to": "2026-12-07"}).json()

    assert "course_name" not in body[0] and "instructor" not in body[0]


def test_taken_endpoint_rejects_reversed_range(client):
    response = client.get("/api/uni/rooms/taken", params={"from": "2026-12-08", "to": "2026-12-07"})
    assert response.status_code == 400


def test_taken_endpoint_rejects_too_long_range(client):
    response = client.get("/api/uni/rooms/taken", params={"from": "2026-12-01", "to": "2027-01-15"})
    assert response.status_code == 400


def test_taken_endpoint_requires_both_dates(client):
    assert client.get("/api/uni/rooms/taken", params={"from": "2026-12-01"}).status_code == 422


def test_schedule_endpoint_is_built_from_enrollments(client, db):
    db.add(Student(student_id="240107038", full_name="Test", major="IS",
                   password_hash=hash_password("x")))
    meeting = add_meeting(db, "A101", 0, course="Software Architecture")
    db.add(Enrollment(student_id="240107038", class_meeting_id=meeting.id))
    db.commit()

    response = client.get("/api/uni/schedule/240107038")

    assert response.status_code == 200
    assert response.json() == [{
        "day_of_week": "Monday",
        "start_time": "09:30",
        "end_time": "11:20",
        "course_name": "Software Architecture",
        "room": "A101",
        "instructor": "Prof. X",
    }]


def test_schedule_endpoint_unknown_student_is_404(client):
    assert client.get("/api/uni/schedule/000000000").status_code == 404


def test_student_lookup_returns_only_the_id(client, db):
    db.add(Student(student_id="240107038", full_name="Test", major="IS",
                   password_hash=hash_password("x")))
    db.commit()

    response = client.get("/api/uni/students/240107038")

    assert response.status_code == 200
    assert response.json() == {"student_id": "240107038"}


def test_student_lookup_unknown_student_is_404(client):
    assert client.get("/api/uni/students/000000000").status_code == 404
