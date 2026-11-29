import hashlib
from typing import List
from fastapi import FastAPI, HTTPException, Depends
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from sqlalchemy import create_engine, Column, Integer, String, ForeignKey
from sqlalchemy.orm import declarative_base, sessionmaker, Session

from events import (
    StudentLoggedIn,
    InProcessEventBus,
    create_event_models,
    LoginAuditConsumer,
)

DATABASE_URL = "sqlite:///./uni.db"
engine = create_engine(DATABASE_URL, connect_args={"check_same_thread": False})
SessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)
Base = declarative_base()

LoginAuditRecord, ProcessedEvent = create_event_models(Base)
event_bus = InProcessEventBus()
login_audit_consumer = LoginAuditConsumer(SessionLocal, LoginAuditRecord, ProcessedEvent)
event_bus.subscribe(StudentLoggedIn, login_audit_consumer.handle)


class Student(Base):
    __tablename__ = "students"

    id = Column(Integer, primary_key=True, index=True)
    student_id = Column(String, unique=True, index=True, nullable=False)
    full_name = Column(String, nullable=False)
    major = Column(String, nullable=False)
    password_hash = Column(String, nullable=False)


class ScheduleItem(Base):
    __tablename__ = "schedules"

    id = Column(Integer, primary_key=True, index=True)
    student_id = Column(String, ForeignKey("students.student_id"), nullable=False)
    day_of_week = Column(String, nullable=False)
    start_time = Column(String, nullable=False)
    end_time = Column(String, nullable=False)
    course_name = Column(String, nullable=False)
    room = Column(String, nullable=False)
    instructor = Column(String, nullable=False)


class LoginRequest(BaseModel):
    student_id: str
    password: str


class LoginResponse(BaseModel):
    authenticated: bool
    student_id: str
    full_name: str
    major: str


class ScheduleResponseItem(BaseModel):
    day_of_week: str
    start_time: str
    end_time: str
    course_name: str
    room: str
    instructor: str


def hash_password(password: str) -> str:
    return hashlib.sha256(password.encode("utf-8")).hexdigest()


def init_db():
    Base.metadata.create_all(bind=engine)
    db = SessionLocal()
    try:
        if db.query(Student).count() == 0:
            student1 = Student(
                student_id="240107038",
                full_name="Jubanissov Daniyar",
                major="Information Systems",
                password_hash=hash_password("password123"),
            )
            student2 = Student(
                student_id="240107001",
                full_name="Test Teammate",
                major="Computer Science",
                password_hash=hash_password("pass123"),
            )
            db.add_all([student1, student2])
            db.commit()

            schedules = [
                ScheduleItem(
                    student_id="240107038",
                    day_of_week="Monday",
                    start_time="09:00",
                    end_time="10:50",
                    course_name="Software Architecture and Design Patterns",
                    room="F204",
                    instructor="Prof. Smith",
                ),
                ScheduleItem(
                    student_id="240107038",
                    day_of_week="Wednesday",
                    start_time="11:00",
                    end_time="12:50",
                    course_name="Database Management Systems",
                    room="G102",
                    instructor="Dr. Alimov",
                ),
                ScheduleItem(
                    student_id="240107038",
                    day_of_week="Friday",
                    start_time="14:00",
                    end_time="15:50",
                    course_name="Web Development & APIs",
                    room="Lab 305",
                    instructor="A. Nurlan",
                ),
                ScheduleItem(
                    student_id="240107001",
                    day_of_week="Tuesday",
                    start_time="10:00",
                    end_time="11:50",
                    course_name="Software Architecture and Design Patterns",
                    room="F204",
                    instructor="Prof. Smith",
                ),
            ]
            db.add_all(schedules)
            db.commit()
    finally:
        db.close()


init_db()

app = FastAPI(title="Uni External Service", version="1.0.0")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


def get_db():
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()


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


@app.get("/api/uni/schedule/{student_id}", response_model=List[ScheduleResponseItem])
def get_student_schedule(student_id: str, db: Session = Depends(get_db)):
    student = db.query(Student).filter(Student.student_id == student_id).first()
    if not student:
        raise HTTPException(status_code=404, detail="Student not found in university database")

    items = db.query(ScheduleItem).filter(ScheduleItem.student_id == student_id).all()
    return [
        ScheduleResponseItem(
            day_of_week=item.day_of_week,
            start_time=item.start_time,
            end_time=item.end_time,
            course_name=item.course_name,
            room=item.room,
            instructor=item.instructor,
        )
        for item in items
    ]