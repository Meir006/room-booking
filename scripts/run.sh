#!/usr/bin/env bash
# Runs both room-booking applications at once:
#   1) uni-external-service  (FastAPI mock university, port 8001)
#   2) room-booking-application (Spring Boot, port 8080)
#
# Usage:   DB_PASSWORD=yourpassword ./scripts/run.sh
# Stop:    Ctrl+C (stops both)

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APP_ROOT="$ROOT_DIR/source" 
UNI_DIR="$APP_ROOT/uni-external-service"
APP_DIR="$APP_ROOT/room-booking-application"
LOG_DIR="$ROOT_DIR/logs"
UNI_PORT=8001
UNI_LOG="$LOG_DIR/uni-service.log"

# --- checks -----------------------------------------------------------------
if [[ -z "${DB_PASSWORD:-}" ]]; then
  echo "ERROR: DB_PASSWORD is not set. Run it like:  DB_PASSWORD=secret ./scripts/run.sh" >&2
  exit 1
fi

# On Windows (Git Bash) Python is usually `python`/`py`, on Linux/macOS `python3`.
PYTHON=""
for cand in python3 python py; do
  if command -v "$cand" >/dev/null 2>&1 && "$cand" -c "import sys; sys.exit(0 if sys.version_info >= (3, 10) else 1)" 2>/dev/null; then
    PYTHON="$cand"
    break
  fi
done
if [[ -z "$PYTHON" ]]; then
  echo "ERROR: Python 3.10+ was not found (tried python3, python, py)." >&2
  exit 1
fi

for cmd in mvn java; do
  command -v "$cmd" >/dev/null 2>&1 || { echo "ERROR: '$cmd' is not installed or not on PATH." >&2; exit 1; }
done

# Maven must run on JDK 21 (the pom requires it). Maven uses JAVA_HOME if set,
# which may differ from the `java` on PATH, so ask Maven itself.
MVN_JAVA_VERSION="$(mvn -version 2>/dev/null | sed -n 's/^Java version: \([0-9]*\).*/\1/p' | head -n1)"
if [[ -z "$MVN_JAVA_VERSION" || "$MVN_JAVA_VERSION" -lt 21 ]]; then
  echo "ERROR: Maven is using Java '${MVN_JAVA_VERSION:-unknown}', but this project needs Java 21+." >&2
  echo "       Install JDK 21 and point JAVA_HOME at it, e.g.:" >&2
  echo "         export JAVA_HOME=/path/to/jdk-21" >&2
  echo "         export PATH=\"\$JAVA_HOME/bin:\$PATH\"" >&2
  echo "       Check with:  mvn -version" >&2
  exit 1
fi

# PostgreSQL must already be running on localhost:5432
if ! (exec 3<>"/dev/tcp/127.0.0.1/5432") 2>/dev/null; then
  echo "ERROR: PostgreSQL is not reachable on localhost:5432." >&2
  echo "       Start the PostgreSQL service (Windows: services.msc -> postgresql-x64-18)." >&2
  echo "       If you are running this inside WSL, run it from Git Bash on Windows instead." >&2
  exit 1
fi

mkdir -p "$LOG_DIR"

# --- cleanup on exit --------------------------------------------------------
UNI_PID=""
cleanup() {
  echo
  echo "Shutting down..."
  if [[ -n "$UNI_PID" ]] && kill -0 "$UNI_PID" 2>/dev/null; then
    kill "$UNI_PID" 2>/dev/null || true
    wait "$UNI_PID" 2>/dev/null || true
  fi
}
trap cleanup EXIT INT TERM

# --- 1) university service --------------------------------------------------
echo ">> Starting university service on port $UNI_PORT (log: $UNI_LOG)"
cd "$UNI_DIR"

if [[ ! -d .venv ]]; then
  echo ">> Creating Python virtual environment (first run only)..."
  "$PYTHON" -m venv .venv
fi
# venv layout: Scripts/ on Windows, bin/ on Linux/macOS
if [[ -f .venv/Scripts/activate ]]; then
  # shellcheck disable=SC1091
  source .venv/Scripts/activate
else
  # shellcheck disable=SC1091
  source .venv/bin/activate
fi

if [[ ! -f .venv/.deps-installed || requirements.txt -nt .venv/.deps-installed ]]; then
  echo ">> Installing Python dependencies..."
  tr -d '\r' < requirements.txt > .venv/requirements.clean.txt   # strip Windows line endings
  python -m pip install -q -r .venv/requirements.clean.txt
  touch .venv/.deps-installed
fi

python -m uvicorn main:app --port "$UNI_PORT" > "$UNI_LOG" 2>&1 &
UNI_PID=$!
deactivate

# Wait until the university service accepts connections (max ~30s)
echo -n ">> Waiting for university service"
for _ in $(seq 1 30); do
  if ! kill -0 "$UNI_PID" 2>/dev/null; then
    echo
    echo "ERROR: university service crashed on startup. Last log lines:" >&2
    tail -n 20 "$UNI_LOG" >&2
    exit 1
  fi
  if (exec 3<>"/dev/tcp/127.0.0.1/$UNI_PORT") 2>/dev/null; then
    echo " - up."
    break
  fi
  echo -n "."
  sleep 1
done

# --- 2) Spring Boot application (foreground) --------------------------------
echo ">> Starting room-booking application on http://localhost:8080"
cd "$APP_DIR"
mvn -q spring-boot:run
