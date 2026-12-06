# room-booking
App lets students book empty rooms safely while locking taken slots. Built with Spring Boot, Python and PostgreSQL.

## Team

| Name | ID |
|---|---|
| Turgunbay Meiirbek   |   240107022
| Daulet Aladi         |   240107102
| Jubanissov Daniyar   |   240107038



# Container diagram:
![Container_diagram.jpg](room-booking-application/src/main/resources/Container_diagram.jpg)




# Architecture style
The architecture we are using is Layered Modular Monolith. The Layered architecture was chosen due to the fixed order of access flow, and Modular Monolith architecture was added since some layers have to consist of several modules, hence the combination of the 2.

# Architecture Decision Record (ADR #1): Asynchronous Email Notifications

### 1. Context

Email delivery may be delayed or temporarily unavailable. Booking submissions and approval decisions should remain responsive even when notifications cannot be delivered immediately.

---

### 2. Decision

The system will process email notifications asynchronously after a booking request is submitted, approved, or rejected, allowing booking and approval operations to complete without waiting for email delivery.

---

### 3. Alternatives Considered

Send email notifications synchronously as part of the booking or approval operation. This would avoid the need to manage a queue of pending notifications, but slow email delivery would still delay the booking response.

---

### 4. Consequences

Booking and approval operations can complete without waiting for email delivery. The system must track pending notifications and handle delivery failures or delays.


# Architecture Decision Record (ADR #2): Automatic Booking Request Approval

### 1. Context

Booking requests require a mechanism to determine when a room reservation should be confirmed. Manual approval would require staff involvement and introduce additional delays. The system instead uses contributions from other students to determine whether a booking request should be accepted.

---

### 2. Decision

A booking request will be automatically approved once it receives five contributions. Until that threshold is reached, the request remains pending and continues accepting contributions. Once approved, further contributions will no longer be accepted, and the corresponding room slot will be marked as unavailable. The existing requests for this slot will be rejected.

---

### 3. Alternatives Considered

Require university staff to manually review and approve each booking request. This would provide additional administrative control but introduce processing delays and require staff involvement.
Approve booking requests immediately after submission. This would simplify the booking process but eliminate the contribution-based acceptance mechanism.

---

### 4. Consequences

The approval process becomes automated, reducing the need for administrative involvement. Booking status transitions can be handled by the application based on contribution counts.
The system must ensure that contribution counts are updated consistently and that simultaneous contributions cannot cause incorrect approval decisions. Room availability must also be updated when a request is approved.



## Repository structure

```
room-booking/
├──room-booking-application/
│  ├── src/            # Spring Boot code
│  └── pom.xml
├──uni-external-service/ # mock university system (FastAPI)
├── .gitattributes
├── .gitignore
└── README.md
```

# Setup

Requirements:

- Java 21 (JDK) and Maven
- Python 3.10+
- PostgreSQL 18
- On Windows: Git Bash (comes with Git for Windows) to run the start script

Check your versions before the first start:

```
java -version
mvn -version      # the "Java version" line must say 21 or higher
python --version
```

# How to run

## 1. Create the database (once)

Start PostgreSQL, then create an empty database named `room-booking`. In pgAdmin 4 this is right-click on Databases, then Create, then Database. From the command line:

```
createdb -U postgres room-booking
```

The tables are created automatically when the application starts.

## 2. Start both applications with one command

From the project root:

```bash
export DB_PASSWORD=your_postgres_password
./scripts/run.sh
```

If your PostgreSQL user is not `postgres`, also set `DB_USERNAME`:

```bash
export DB_USERNAME=your_user
```

The script:

1. Checks that Java 21, Maven, Python and PostgreSQL (localhost:5432) are available.
2. Starts the university service (FastAPI) on port 8001. On the first run it creates a `.venv` in `uni-external-service/` and installs the Python dependencies.
3. Waits until the university service is up, then starts the Spring Boot application on port 8080.

The university service log is written to `logs/uni-service.log`, and the Spring Boot application logs to `logs/app.log`. Press `Ctrl+C` to stop both applications.

## 3. Open the app

Go to http://localhost:8080 and log in with a university account, for example `240107038` / `password123`. The other mock students use `pass123` (see `uni-external-service/seed_data.py`).

On startup the app fetches the rooms and taken class times from the university service and creates the room slots for the next days by itself. It refreshes them every night at 3:00. No SQL script is needed.

## Running the applications manually

Use this if you prefer separate terminals or want to run the app from your IDE.

**Terminal 1: university service** (start this first)
```
cd uni-external-service
python -m pip install -r requirements.txt
python -m uvicorn main:app --port 8001
```
On the first start it creates `uni.db` with mock students, rooms and classes. If you have a `uni.db` from an older version, delete it once.

**Terminal 2: booking application**
```
cd room-booking-application
export DB_PASSWORD=your_postgres_password
mvn spring-boot:run
```
Alternatively, run `RoomBookingApplication.java` from your IDE with the `DB_PASSWORD` environment variable set.

## 3. Email notifications (optional)

The app emails students when they receive a contribution request and when their booking is approved or rejected. A student's address is `<student id>@<domain>`, for example `240107010@unimail.com`.

Without a mail server the app still works and simply sends no emails. To try it locally, run [Mailpit](https://github.com/axllent/mailpit), a fake mail server that catches all emails instead of delivering them.

Run it in a seperate terminal before running the application, and open http://localhost:8025 in a seperate browser tab. Thats where the mails will go.

Then set these variables in the same terminal before starting the app:

```bash
export SPRING_MAIL_HOST=localhost
export SPRING_MAIL_PORT=1025
export DB_PASSWORD=your_postgres_password
./scripts/run.sh
```

| Variable | Default | Purpose |
|---|---|---|
| `SPRING_MAIL_HOST` | not set | Mail server. If it is not set, no emails are sent. |
| `SPRING_MAIL_PORT` | 25 | Mail server port (Mailpit uses 1025) |
| `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | not set | Login for a real mail server (not needed for Mailpit) |
| `MAIL_DOMAIN` | `unimail.com` | Domain of the student addresses |
| `MAIL_FROM` | `no-reply@unimail.com` | Sender address |
| `APP_BASE_URL` | `http://localhost:8080` | Base of the links in the emails |

> **Warning:** with a real mail server, emails go to real addresses at `MAIL_DOMAIN`. For testing, use Mailpit.

## Troubleshooting

| Problem | Cause and fix |
|---|---|
| `release version 21 not supported` | Maven is using a JDK older than 21. Install JDK 21 or newer and set `JAVA_HOME` to it. |
| `Connection to localhost:5432 refused` | PostgreSQL is not running. Start the PostgreSQL service. |
| `password authentication failed` | `DB_PASSWORD` (or `DB_USERNAME`) is wrong. |
| `database "room-booking" does not exist` | Create the database (step 1). |
| `uvicorn: command not found` | Use `python -m uvicorn ...` or the start script. |
| Port 8001 or 8080 already in use | Stop the other process using it, or a previous run that is still open. |
| Script cannot find PostgreSQL inside WSL | Run the script from Git Bash on Windows when PostgreSQL is installed on Windows. |

# Automated tests

## Run the tests

The tests need **only JDK 21+ and Maven**. They do not need PostgreSQL, the university service, a password or any environment variable: the database is an in-memory H2 database (test dependency in `pom.xml`, settings in `src/test/resources/application-test.properties`), and the university service is replaced by a mock.

**Booking application (Java, JUnit 5):**

```bash
cd room-booking-application
mvn test
```

**University service (Python, pytest):**

```bash
cd uni-external-service
python -m pip install -r requirements.txt
python -m pytest -v
```

A successful run ends with `Tests run: ..., Failures: 0, Errors: 0` and `BUILD SUCCESS` (Maven), or `... passed` (pytest).