#!/usr/bin/env bash
# Runs all automated tests of the project:
#   1) room-booking-application  (Java, JUnit 5, via Maven)
#   2) uni-external-service      (Python, pytest)
#
# Needs: JDK 21+, Maven, Python 3.10+.
# Does NOT need PostgreSQL, a password, or any running application.
#
# Usage:  ./scripts/test.sh
# Exit code: 0 if both test suites pass, 1 otherwise. Both suites always run.

set -uo pipefail   # no "set -e": a failing Java suite must not skip the Python suite

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APP_ROOT="$ROOT_DIR/source" 
UNI_DIR="$APP_ROOT/uni-external-service"
APP_DIR="$APP_ROOT/room-booking-application"

# --- 1) Java tests ----------------------------------------------------------
echo
echo "=================== Java tests (room-booking-application) ==================="
( cd "$APP_DIR" && mvn test )
JAVA_STATUS=$?

# --- 2) Python tests --------------------------------------------------------
echo
echo "=================== Python tests (uni-external-service) ====================="
(
  set -e
  cd "$UNI_DIR"

  if [[ ! -d .venv ]]; then
    echo ">> Creating Python virtual environment (first run only)..."
    "$PYTHON" -m venv .venv
  fi
  if [[ -f .venv/Scripts/activate ]]; then
    source .venv/Scripts/activate
  else
    source .venv/bin/activate
  fi

  if [[ ! -f .venv/.deps-installed || requirements.txt -nt .venv/.deps-installed ]]; then
    echo ">> Installing Python dependencies..."
    tr -d '\r' < requirements.txt > .venv/requirements.clean.txt
    python -m pip install -q -r .venv/requirements.clean.txt
    touch .venv/.deps-installed
  fi

  python -m pytest -v
)
PYTHON_STATUS=$?

# --- summary ----------------------------------------------------------------
echo
echo "=================================== Summary =================================="
[[ $JAVA_STATUS -eq 0 ]]   && echo "  Java tests   : PASSED" || echo "  Java tests   : FAILED"
[[ $PYTHON_STATUS -eq 0 ]] && echo "  Python tests : PASSED" || echo "  Python tests : FAILED"
echo "=============================================================================="

if [[ $JAVA_STATUS -ne 0 || $PYTHON_STATUS -ne 0 ]]; then
  exit 1
fi