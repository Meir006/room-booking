# Security Plan

The application uses several security measures to protect student accounts, bookings, and contributions.

| Risk | Security Control | Status |
|---|---|---|
| User impersonation | Login is verified through the university API using student ID and password. Session ID is regenerated after login. |
| Unauthenticated access | Services check authentication before creating bookings or accepting contributions. |
| Unauthorized record access | Ownership checks prevent students from accessing other students' bookings and contributions. |
| Forged university webhook | The X-Uni-Secret header is checked using constant-time comparison. |
| Double booking | Database transactions, optimistic locking (@Version), and slot availability checks prevent conflicts. |
| Exposed credentials | Secrets and database passwords are stored in environment variables, not in the repository. |