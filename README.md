# room-booking
App lets students book empty rooms safely while locking taken slots. Built with Spring Boot, Python and PostgreSQL.

## Team

| Name | ID |
|---|---|
| Turgunbay Meiirbek   |   240107022
| Daulet Aladi         |   240107102
| Jubanissov Daniyar   |   240107038

## Installation, Deployment and Test Command 
See in README.md in source folder

## Architecture documentation
All of the documentation is in https://github.com/Meir006/room-booking/tree/develop/docs

## Known limitation
- **No professor side.** The professor role, which was supposed to have its own handling of user requests, is not implemented. Only students can use the application.
- **Mock university system.** The university service is a mock (FastAPI with a SQLite file and seeded data). It is not connected to a real student system.
- **Emails are caught locally.** We use a local mail catcher (Mailpit) instead of a real mail provider or our own mail server, so no email leaves the developer's machine. A student's address is built from the student ID (`<id>@<domain>`), not read from the university.
- **Basic security.** There is no Spring Security: no CSRF protection and no limit on repeated login attempts. The university webhook is protected only by a shared secret, which has a development default (`dev-secret`) that must be changed for any real deployment. Between the two services, login data is sent over plain HTTP in local development, so it needs HTTPS in production.
- **Login depends on the university service.** New logins fail while the university service is unavailable.
- **Tests run on H2, not PostgreSQL.** The Java integration tests use an in-memory H2 database, so a difference between H2 and PostgreSQL would not be caught. There are no browser (end-to-end) tests for the web pages.
