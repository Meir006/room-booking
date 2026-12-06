import datetime as dt
from contextlib import asynccontextmanager
from typing import List

from fastapi import Depends, FastAPI, HTTPException, Query
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from sqlalchemy.orm import Session

from change_feed import build_watcher
from database import Base, SessionLocal, get_db
from events import (
    StudentLoggedIn,
    InProcessEventBus,
    create_event_models,
    LoginAuditConsumer,
)
from models import ClassMeeting, Enrollment, Room, Student
from security import hash_password
from seed import init_db
from timetable import DAY_NAMES, MAX_RANGE_DAYS, expand_meetings

LoginAuditRecord, ProcessedEvent = create_event_models(Base)
event_bus = InProcessEventBus()
login_audit_consumer = LoginAuditConsumer(SessionLocal, LoginAuditRecord, ProcessedEvent)
event_bus.subscribe(StudentLoggedIn, login_audit_consumer.handle)


class LoginRequest(BaseModel):
    student_id: str
    password: str


class LoginResponse(BaseModel):
    authenticated: bool
    student_id: str
    full_name: str
    major: str


class StudentResponse(BaseModel):
    student_id: str


class ScheduleResponseItem(BaseModel):
    day_of_week: str
    start_time: str
    end_time: str
    course_name: str
    room: str
    instructor: str


class RoomResponse(BaseModel):
    code: str
    block: str
    floor: int


class TakenTimeResponse(BaseModel):
    room: str
    day: dt.date
    start_time: dt.time
    end_time: dt.time


@asynccontextmanager
async def lifespan(app: FastAPI):
    # Runs once when the service starts: create the tables and seed mock data.
    init_db()
    # tells the booking application when rooms or classes change
    watcher = build_watcher()
    watcher.start()
    yield
    watcher.stop()


app = FastAPI(title="Uni External Service", version="1.2.0", lifespan=lifespan)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.post("/api/uni/login", response_model=LoginResponse)
def verify_student_login(payload: LoginRequest, db: Session = Depends(get_db)):
    student = db.query(Student).filter(Student.student_id == payload.student_id).first()
    if not student or student.password_hash != hash_password(payload.password):
        raise HTTPException(status_code=401, detail="Invalid student ID or password")

    event_bus.publish(
        StudentLoggedIn(
            student_id=student.student_id,
            full_name=student.full_name,
        )
    )

    return LoginResponse(
        authenticated=True,
        student_id=student.student_id,
        full_name=student.full_name,
        major=student.major,
    )


@app.get("/api/uni/students/{student_id}", response_model=StudentResponse)
def get_student(student_id: str, db: Session = Depends(get_db)):
    """Lets the booking app check that an ID belongs to a real student. Only the ID is returned."""
    student = db.query(Student).filter(Student.student_id == student_id).first()
    if not student:
        raise HTTPException(status_code=404, detail="Student not found in university database")
    return StudentResponse(student_id=student.student_id)


@app.get("/api/uni/schedule/{student_id}", response_model=List[ScheduleResponseItem])
def get_student_schedule(student_id: str, db: Session = Depends(get_db)):
    student = db.query(Student).filter(Student.student_id == student_id).first()
    if not student:
        raise HTTPException(status_code=404, detail="Student not found in university database")

    meetings = (
        db.query(ClassMeeting)
        .join(Enrollment, Enrollment.class_meeting_id == ClassMeeting.id)
        .filter(Enrollment.student_id == student_id)
        .order_by(ClassMeeting.day_of_week, ClassMeeting.start_time)
        .all()
    )
    return [
        ScheduleResponseItem(
            day_of_week=DAY_NAMES[meeting.day_of_week],
            start_time=meeting.start_time.strftime("%H:%M"),
            end_time=meeting.end_time.strftime("%H:%M"),
            course_name=meeting.course_name,
            room=meeting.room_code,
            instructor=meeting.instructor,
        )
        for meeting in meetings
    ]


@app.get("/api/uni/rooms", response_model=List[RoomResponse])
def list_rooms(db: Session = Depends(get_db)):
    rooms = db.query(Room).order_by(Room.code).all()
    return [RoomResponse(code=r.code, block=r.block, floor=r.floor) for r in rooms]


@app.get("/api/uni/rooms/taken", response_model=List[TakenTimeResponse])
def taken_times(
    start: dt.date = Query(..., alias="from"),
    end: dt.date = Query(..., alias="to"),
    db: Session = Depends(get_db),
):
    """When rooms are occupied by classes, for the dates from..to (both inclusive)."""
    if end < start:
        raise HTTPException(status_code=400, detail="'to' must not be before 'from'")
    if (end - start).days + 1 > MAX_RANGE_DAYS:
        raise HTTPException(status_code=400, detail=f"range must not exceed {MAX_RANGE_DAYS} days")

    meetings = db.query(ClassMeeting).all()
    return [
        TakenTimeResponse(room=t.room_code, day=t.day, start_time=t.start_time, end_time=t.end_time)
        for t in expand_meetings(meetings, start, end)
    ]
