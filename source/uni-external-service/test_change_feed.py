import datetime as dt

import pytest
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker
from sqlalchemy.pool import StaticPool

from change_feed import TimetableWatcher, install_triggers
from database import Base
from models import ChangeLog, ClassMeeting, Room, Student

engine = create_engine(
    "sqlite:///:memory:",
    connect_args={"check_same_thread": False},
    poolclass=StaticPool,
)
Session = sessionmaker(autocommit=False, autoflush=False, bind=engine)


@pytest.fixture(autouse=True)
def database():
    Base.metadata.create_all(bind=engine)
    install_triggers(engine)
    yield
    Base.metadata.drop_all(bind=engine)


def logged():
    with Session() as db:
        return [(row.table_name, row.operation) for row in db.query(ChangeLog).order_by(ChangeLog.id)]


def add_room(code="A101"):
    with Session() as db:
        db.add(Room(code=code, block=code[0], floor=int(code[1])))
        db.commit()


def add_class(room="A101"):
    with Session() as db:
        db.add(ClassMeeting(room_code=room, day_of_week=0, start_time=dt.time(9, 30),
                            end_time=dt.time(11, 20), course_name="Calculus I", instructor="Dr. Ivanova"))
        db.commit()


def test_insert_update_and_delete_are_logged():
    add_room()
    add_class()
    with Session() as db:
        db.query(ClassMeeting).update({"course_name": "Calculus II"})
        db.commit()
    with Session() as db:
        db.query(ClassMeeting).delete()
        db.commit()

    assert logged() == [
        ("rooms", "INSERT"),
        ("class_meetings", "INSERT"),
        ("class_meetings", "UPDATE"),
        ("class_meetings", "DELETE"),
    ]


def test_students_are_not_tracked():
    with Session() as db:
        db.add(Student(student_id="240107001", full_name="A", major="CS", password_hash="x"))
        db.commit()

    assert logged() == []


def test_installing_the_triggers_twice_does_not_log_twice():
    install_triggers(engine)
    add_room()

    assert logged() == [("rooms", "INSERT")]


def test_many_changes_are_sent_as_one_event_and_the_log_is_cleared():
    add_room()
    add_class()
    add_class()
    sent = []
    watcher = TimetableWatcher(Session, sent.append)

    assert watcher.poll_once() is True

    assert len(sent) == 1
    assert sent[0].event_type == "TimetableChanged"
    assert sent[0].tables == ("class_meetings", "rooms")
    assert logged() == []


def test_nothing_is_sent_without_changes():
    sent = []
    watcher = TimetableWatcher(Session, sent.append)

    assert watcher.poll_once() is False
    assert sent == []


def test_changes_stay_in_the_log_when_sending_fails_and_are_sent_later():
    add_room()
    attempts = []

    def flaky_send(event):
        attempts.append(event)
        if len(attempts) == 1:
            raise ConnectionError("booking application is down")

    watcher = TimetableWatcher(Session, flaky_send)

    with pytest.raises(ConnectionError):
        watcher.poll_once()
    assert logged() == [("rooms", "INSERT")]

    assert watcher.poll_once() is True
    assert logged() == []


def test_changes_made_while_sending_are_kept_for_the_next_event():
    add_room()

    def send_and_change_meanwhile(event):
        add_room("B101")   # another change arrives while the event is on its way

    watcher = TimetableWatcher(Session, send_and_change_meanwhile)
    watcher.poll_once()

    assert logged() == [("rooms", "INSERT")]
