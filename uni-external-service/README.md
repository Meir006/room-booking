# Uni External Service

Standalone external university service providing student authentication, class schedule lookup, and login audit event publishing.

## Run Service
```bash
pip install -r requirements.txt
uvicorn main:app --reload --port 8001
```

## Endpoints
- POST /api/uni/login (student_id, password)
- GET /api/uni/schedule/{student_id}

## Run Tests
```bash
pytest test_events.py -v
```
