"""Tells the booking application when the rooms or the timetable change.

How it works:
  1. Database triggers on the rooms and class_meetings tables write a row to change_log for every
     insert, update or delete. This also catches edits made directly in uni.db.
  2. A watcher thread checks change_log every second. If there are rows, it sends ONE event
     (TimetableChanged) to the booking application's webhook and then deletes the rows it reported.
  3. If the booking application cannot be reached, the rows stay in change_log and the watcher
     tries again later. The booking application also refreshes by itself every night, so an event
     that is lost only delays the update.
"""
import json
import logging
import os
import threading
import urllib.request
from typing import Callable

from sqlalchemy.orm import Session

from database import SessionLocal, engine
from events import TimetableChanged
from models import ChangeLog

log = logging.getLogger("uvicorn.error")   # shows up in the uvicorn log next to the other messages

TRACKED_TABLES = ("rooms", "class_meetings")
OPERATIONS = ("INSERT", "UPDATE", "DELETE")

DEFAULT_WEBHOOK_URL = "http://localhost:8080/internal/university/events"
DEFAULT_WEBHOOK_SECRET = "dev-secret"      # must match uni.webhook-secret of the booking application


def install_triggers(bind=engine) -> None:
    """Creates the change-log triggers. Safe to run on every start."""
    with bind.begin() as connection:
        for table in TRACKED_TABLES:
            for operation in OPERATIONS:
                connection.exec_driver_sql(
                    f"CREATE TRIGGER IF NOT EXISTS trg_{table}_{operation.lower()} "
                    f"AFTER {operation} ON {table} "
                    f"BEGIN "
                    f"INSERT INTO change_log (table_name, operation) VALUES ('{table}', '{operation}'); "
                    f"END"
                )


class WebhookNotifier:
    def __init__(self, url: str, secret: str, timeout: float = 3.0) -> None:
        self.url = url
        self.secret = secret
        self.timeout = timeout

    def send(self, event: TimetableChanged) -> None:
        """Sends the event. Raises if the booking application is down or answers with an error."""
        request = urllib.request.Request(
            self.url,
            data=json.dumps(event.to_payload()).encode("utf-8"),
            method="POST",
            headers={"Content-Type": "application/json", "X-Uni-Secret": self.secret},
        )
        with urllib.request.urlopen(request, timeout=self.timeout):
            pass   # any 2xx answer is a success, 4xx and 5xx raise an error


class TimetableWatcher:
    def __init__(
        self,
        session_factory: Callable[[], Session],
        send: Callable[[TimetableChanged], None],
        interval: float = 1.0,
        retry_delay: float = 15.0,
    ) -> None:
        self.session_factory = session_factory
        self.send = send
        self.interval = interval
        self.retry_delay = retry_delay
        self._stop = threading.Event()
        self._thread = None

    def poll_once(self) -> bool:
        """Sends one event for all changes since the last time. Returns True if an event was sent."""
        db = self.session_factory()
        try:
            rows = db.query(ChangeLog).order_by(ChangeLog.id).all()
            if not rows:
                return False

            event = TimetableChanged(tables=tuple(sorted({row.table_name for row in rows})))
            self.send(event)   # raises when the booking application is not reachable: the rows stay

            db.query(ChangeLog).filter(ChangeLog.id <= rows[-1].id).delete(synchronize_session=False)
            db.commit()
            log.info("Reported %d change(s) in %s to the booking application", len(rows), ", ".join(event.tables))
            return True
        finally:
            db.close()

    def _run(self) -> None:
        delay = self.interval
        while not self._stop.wait(delay):
            try:
                self.poll_once()
                delay = self.interval
            except Exception as error:   # keep the thread alive whatever happens
                log.warning("Could not report a timetable change to the booking application: %s", error)
                delay = self.retry_delay

    def start(self) -> None:
        self._thread = threading.Thread(target=self._run, name="timetable-watcher", daemon=True)
        self._thread.start()

    def stop(self) -> None:
        self._stop.set()
        if self._thread is not None:
            self._thread.join(timeout=5)


def build_watcher() -> TimetableWatcher:
    """The watcher with its settings from the environment (the defaults work for local development)."""
    notifier = WebhookNotifier(
        url=os.getenv("UNI_WEBHOOK_URL", DEFAULT_WEBHOOK_URL),
        secret=os.getenv("UNI_WEBHOOK_SECRET", DEFAULT_WEBHOOK_SECRET),
    )
    interval = float(os.getenv("UNI_WATCH_INTERVAL", "1.0"))
    return TimetableWatcher(SessionLocal, notifier.send, interval=interval)
