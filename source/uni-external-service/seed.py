"""Creates the tables and fills them with mock university data on the first run.

The data itself lives in seed_data.py.
"""
import datetime as dt

from change_feed import install_triggers
from database import Base, SessionLocal, engine
from models import ClassMeeting, Enrollment, Room, Student
from security import hash_password
from seed_data import CLASSES, ROOMS, STUDENTS


def seed_students(db) -> None:
    if db.query(Student).count() > 0:
        return
    for student_id, full_name, major, password in STUDENTS:
        db.add(Student(student_id=student_id, full_name=full_name, major=major,
                       password_hash=hash_password(password)))
    db.commit()


def seed_timetable(db) -> None:
    if db.query(Room).count() > 0:
        return

    for code, block, floor in ROOMS:
        db.add(Room(code=code, block=block, floor=floor))
    db.flush()

    for room, weekday, start, end, course, instructor, student_ids in CLASSES:
        meeting = ClassMeeting(
            room_code=room,
            day_of_week=weekday,
            start_time=dt.time.fromisoformat(start),
            end_time=dt.time.fromisoformat(end),
            course_name=course,
            instructor=instructor,
        )
        db.add(meeting)
        db.flush()  # gives the meeting its id
        for student_id in student_ids:
            db.add(Enrollment(student_id=student_id, class_meeting_id=meeting.id))
    db.commit()


def init_db() -> None:
    Base.metadata.create_all(bind=engine)
    with SessionLocal() as db:
        seed_students(db)
        seed_timetable(db)
    # after the seed, so filling an empty database does not report itself as a change
    install_triggers(engine)
