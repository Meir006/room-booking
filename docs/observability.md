# Observability Plan

### Logging

The application uses SLF4J to write logs to standard output.

- INFO: Booking creation, request approval, contributions sent, accepted or declined, automatic rejections, and email delivery.
- WARN: Unauthenticated access, unauthorized record access, invalid webhook secrets, booking conflicts, concurrent updates, university service failures, and email delivery failures.
- ERROR: Unexpected application exceptions, including full stack traces handled by GlobalExceptionHandler.

### Metrics

The main metrics are:

- Number of booking conflicts per hour.
- Number of concurrent update conflicts per hour.
- Approved and rejected requests per day.
- University service failures per hour.

Currently, these metrics are monitored by analyzing application logs. Actuator and Micrometer integration is planned for future monitoring.

### Failure Detection

- Application logs are stored in a log file or accessed through docker logs.
- The administrator checks logs daily using:

```bash
grep -E "ERROR|University service unavailable|Could not send email" app.log