"""Database tables of the university service."""
from sqlalchemy import Column, DateTime, ForeignKey, Integer, String, Time, func

from database import Base


class Student(Base):
    __tablename__ = "students"

    id = Column(Integer, primary_key=True, index=True)
    student_id = Column(String, unique=True, index=True, nullable=False)
    full_name = Column(String, nullable=False)
    major = Column(String, nullable=False)
    password_hash = Column(String, nullable=False)


class Room(Base):
    __tablename__ = "rooms"

    id = Column(Integer, primary_key=True, index=True)
    code = Column(String, unique=True, index=True, nullable=False)  # e.g. "A101"
    block = Column(String, nullable=False)                           # "A"
    floor = Column(Integer, nullable=False)                          # 1


class ClassMeeting(Base):
    """A weekly class in one room. This is a 'taken time': the room is busy then."""
    __tablename__ = "class_meetings"

    id = Column(Integer, primary_key=True, index=True)
    room_code = Column(String, ForeignKey("rooms.code"), index=True, nullable=False)
    day_of_week = Column(Integer, nullable=False)    # 0 = Monday ... 6 = Sunday (date.weekday())
    start_time = Column(Time, nullable=False)
    end_time = Column(Time, nullable=False)
    course_name = Column(String, nullable=False)
    instructor = Column(String, nullable=False)


class Enrollment(Base):
    """Which student attends which class. A student's schedule is built from this."""
    __tablename__ = "enrollments"

    student_id = Column(String, ForeignKey("students.student_id"), primary_key=True)
    class_meeting_id = Column(Integer, ForeignKey("class_meetings.id"), primary_key=True)


class ChangeLog(Base):
    """One row for every change to the rooms or class_meetings tables.

    Database triggers write these rows (see change_feed.py), so changes are noticed even when someone
    edits uni.db directly. The watcher turns the rows into one event for the booking application.
    """
    __tablename__ = "change_log"

    id = Column(Integer, primary_key=True, autoincrement=True)
    table_name = Column(String, nullable=False)
    operation = Column(String, nullable=False)       # INSERT, UPDATE or DELETE
    changed_at = Column(DateTime, nullable=False, server_default=func.now())
