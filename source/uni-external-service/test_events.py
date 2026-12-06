import pytest
from fastapi.testclient import TestClient
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker
from sqlalchemy.pool import StaticPool

from database import Base, get_db
from events import StudentLoggedIn
from main import (
    app,
    event_bus,
    login_audit_consumer,
    LoginAuditRecord,
    ProcessedEvent,
)
from models import Student
from security import hash_password


SQLALCHEMY_TEST_URL = "sqlite:///:memory:"
engine = create_engine(
    SQLALCHEMY_TEST_URL,
    connect_args={"check_same_thread": False},
    poolclass=StaticPool,
)
TestingSessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)


@pytest.fixture(autouse=True)
def setup_test_db():
    Base.metadata.create_all(bind=engine)
    event_bus.published_events.clear()
    login_audit_consumer.session_factory = TestingSessionLocal

    def override_get_db():
        db = TestingSessionLocal()
        try:
            yield db
        finally:
            db.close()

    app.dependency_overrides[get_db] = override_get_db

    db = TestingSessionLocal()
    db.add(
        Student(
            student_id="240107038",
            full_name="Jubanissov Daniyar",
            major="Information Systems",
            password_hash=hash_password("password123"),
        )
    )
    db.commit()
    db.close()

    yield

    app.dependency_overrides.clear()
    Base.metadata.drop_all(bind=engine)


client = TestClient(app)


def test_successful_login_publishes_event_and_records_audit():
    response = client.post(
        "/api/uni/login",
        json={"student_id": "240107038", "password": "password123"},
    )

    assert response.status_code == 200
    assert response.json()["authenticated"] is True

    assert len(event_bus.published_events) == 1
    published = event_bus.published_events[0]
    assert isinstance(published, StudentLoggedIn)
    assert published.student_id == "240107038"

    db = TestingSessionLocal()
    records = db.query(LoginAuditRecord).all()
    assert len(records) == 1
    assert records[0].event_id == published.event_id
    assert records[0].event_type == "StudentLoggedIn"
    assert records[0].student_id == "240107038"
    db.close()


def test_duplicate_event_delivery_executes_effect_only_once():
    duplicate_event = StudentLoggedIn(
        student_id="240107038",
        full_name="Jubanissov Daniyar",
    )

    event_bus.publish(duplicate_event)
    event_bus.publish(duplicate_event)

    db = TestingSessionLocal()
    audit_records = db.query(LoginAuditRecord).all()
    processed_records = db.query(ProcessedEvent).all()

    assert len(audit_records) == 1
    assert audit_records[0].event_id == duplicate_event.event_id
    assert len(processed_records) == 1
    db.close()