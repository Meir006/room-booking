from dataclasses import dataclass, field
from datetime import datetime, timezone
from typing import Callable, Dict, List, Type
import uuid

from sqlalchemy import Column, Integer, String, DateTime
from sqlalchemy.orm import Session


@dataclass(frozen=True)
class StudentLoggedIn:
    student_id: str
    full_name: str
    event_id: str = field(default_factory=lambda: str(uuid.uuid4()))
    event_type: str = "StudentLoggedIn"
    occurred_at: datetime = field(default_factory=lambda: datetime.now(timezone.utc))


@dataclass(frozen=True)
class TimetableChanged:
    """Rooms or classes changed: the booking application should refresh its room slots."""
    tables: tuple
    event_id: str = field(default_factory=lambda: str(uuid.uuid4()))
    event_type: str = "TimetableChanged"
    occurred_at: datetime = field(default_factory=lambda: datetime.now(timezone.utc))

    def to_payload(self) -> dict:
        return {
            "event_id": self.event_id,
            "event_type": self.event_type,
            "tables": list(self.tables),
            "occurred_at": self.occurred_at.isoformat(),
        }


class InProcessEventBus:
    def __init__(self) -> None:
        self._subscribers: Dict[Type, List[Callable]] = {}
        self.published_events: List[object] = []

    def subscribe(self, event_type: Type, handler: Callable) -> None:
        self._subscribers.setdefault(event_type, []).append(handler)

    def publish(self, event: object) -> None:
        self.published_events.append(event)
        for handler in self._subscribers.get(type(event), []):
            handler(event)


def create_event_models(Base):
    class LoginAuditRecord(Base):
        __tablename__ = "login_audit_records"

        id = Column(Integer, primary_key=True, index=True)
        event_id = Column(String, unique=True, index=True, nullable=False)
        event_type = Column(String, nullable=False)
        student_id = Column(String, index=True, nullable=False)
        full_name = Column(String, nullable=False)
        occurred_at = Column(DateTime, nullable=False)

    class ProcessedEvent(Base):
        __tablename__ = "processed_events"

        event_id = Column(String, primary_key=True, index=True)
        processed_at = Column(DateTime, nullable=False)

    return LoginAuditRecord, ProcessedEvent


class LoginAuditConsumer:
    def __init__(
        self,
        session_factory: Callable[[], Session],
        audit_model,
        processed_model,
    ) -> None:
        self.session_factory = session_factory
        self.audit_model = audit_model
        self.processed_model = processed_model

    def handle(self, event: StudentLoggedIn) -> None:
        db: Session = self.session_factory()
        try:
            exists = (
                db.query(self.processed_model)
                .filter(self.processed_model.event_id == event.event_id)
                .first()
            )
            if exists:
                return

            audit = self.audit_model(
                event_id=event.event_id,
                event_type=event.event_type,
                student_id=event.student_id,
                full_name=event.full_name,
                occurred_at=event.occurred_at,
            )
            processed = self.processed_model(
                event_id=event.event_id,
                processed_at=datetime.now(timezone.utc),
            )
            db.add(audit)
            db.add(processed)
            db.commit()
        except Exception:
            db.rollback()
            raise
        finally:
            db.close()