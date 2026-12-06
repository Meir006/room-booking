# Uni External Service

Standalone mock of the university's student system for the room booking project.
It only knows what a university knows: who the students are, their schedules, and when rooms are
occupied by classes. Deciding which rooms can be booked is the booking application's job.

## Run
```bash
pip install -r requirements.txt
uvicorn main:app --reload --port 8001
```
Run it from this folder. On the first start it creates `uni.db` and fills it with mock data.
**If you have an `uni.db` from an older version, delete it once** (the tables changed).

## Endpoints
- `POST /api/uni/login` (student_id, password)
- `GET /api/uni/students/{student_id}`: 200 with the ID if the student exists, 404 otherwise
- `GET /api/uni/schedule/{student_id}`: the student's weekly classes
- `GET /api/uni/rooms`: room code, block, floor
- `GET /api/uni/rooms/taken?from=YYYY-MM-DD&to=YYYY-MM-DD`: when rooms are occupied by classes
  (dates inclusive, at most 31 days). Returns `room`, `day`, `start_time`, `end_time` for each
  occupied period. Weekly classes are expanded into concrete dates. Course and instructor are not exposed.

## Change events
When rooms or classes change, the service tells the booking application so it can refresh its room slots.
- Database triggers write every change to `rooms` or `class_meetings` into a `change_log` table, so edits made directly in `uni.db` are noticed too.
- A watcher thread (started with the service) checks the log every second and sends **one** `POST` to the booking application for all new changes, then clears them. If the booking application is down, the changes wait in the log and are sent later.
- The request goes to `http://localhost:8080/internal/university/events` with the header `X-Uni-Secret`. Settings (environment variables): `UNI_WEBHOOK_URL`, `UNI_WEBHOOK_SECRET` (default `dev-secret`, must match `UNI_WEBHOOK_SECRET` / `uni.webhook-secret` of the booking application) and `UNI_WATCH_INTERVAL` (seconds, default 1).
- Students and enrollments are not tracked: login is checked live and does not affect room slots.

## Where things are
| File | Purpose |
|---|---|
| `main.py` | the API endpoints and startup |
| `models.py` | database tables (students, rooms, class meetings, enrollments, change log) |
| `database.py` | database connection |
| `timetable.py` | turns weekly classes into dated taken times |
| `seed_data.py` | mock rooms, classes and students |
|`seed.py` | fills database with data from seed_data.py |
| `events.py` | login audit event and consumer, the `TimetableChanged` event |
| `change_feed.py` | change-log triggers, the watcher and the webhook sender |
| `security.py` | password hashing |

## Run Tests
```bash
pytest -v
```
