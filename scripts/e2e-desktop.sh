#!/usr/bin/env sh
set -eu

ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
ARTIFACT_DIR="${ROOT_DIR}/artifacts/e2e"
DB_PATH="${ARTIFACT_DIR}/todo.db"
LOG_PATH="${ARTIFACT_DIR}/desktop-app.log"

mkdir -p "$ARTIFACT_DIR"
rm -f "$ARTIFACT_DIR"/desktop-*.png "$LOG_PATH"

command -v xdotool >/dev/null 2>&1 || { echo "xdotool is required"; exit 1; }

CAPTURE_TOOL=""
if command -v import >/dev/null 2>&1; then
  CAPTURE_TOOL="import"
elif command -v grim >/dev/null 2>&1; then
  CAPTURE_TOOL="grim"
else
  echo "Either ImageMagick 'import' or grim is required"
  exit 1
fi

capture_screen() {
  output_path="$1"
  start_mode="$2"

  xdotool search --name '^Todo$' windowkill %@ >/dev/null 2>&1 || true

  setsid sh -c "
    cd '$ROOT_DIR'
    TODO_DESKTOP_DB_PATH='$DB_PATH' TODO_DESKTOP_START_MODE='$start_mode' ./gradlew :desktopApp:run >'$LOG_PATH' 2>&1
  " &
  APP_PID=$!

  cleanup() {
    kill -TERM -- "-$APP_PID" >/dev/null 2>&1 || true
  }
  trap cleanup EXIT INT TERM

  WINDOW_ID=""
  for _ in $(seq 1 120); do
    WINDOW_ID="$(xdotool search --name '^Todo$' 2>/dev/null | head -n 1 || true)"
    if [ -n "$WINDOW_ID" ]; then
      break
    fi
    sleep 1
  done

  if [ -z "$WINDOW_ID" ]; then
    echo "Todo window did not appear"
    exit 1
  fi

  xdotool windowactivate "$WINDOW_ID" >/dev/null 2>&1 || true
  xdotool windowsize "$WINDOW_ID" 1000 1100 >/dev/null 2>&1 || true
  xdotool windowmove "$WINDOW_ID" 0 0 >/dev/null 2>&1 || true
  sleep 2

  if [ "$CAPTURE_TOOL" = "import" ]; then
    import -window "$WINDOW_ID" "$output_path"
  else
    grim "$output_path"
  fi

  if [ "$start_mode" = "editor" ]; then
    xdotool key --window "$WINDOW_ID" End >/dev/null 2>&1 || true
    sleep 1
    bottom_path="${output_path%.png}-bottom.png"
    if [ "$CAPTURE_TOOL" = "import" ]; then
      import -window "$WINDOW_ID" "$bottom_path"
    else
      grim "$bottom_path"
    fi
  fi

  xdotool windowkill "$WINDOW_ID" >/dev/null 2>&1 || true
  kill -TERM -- "-$APP_PID" >/dev/null 2>&1 || true
  wait "$APP_PID" 2>/dev/null || true
  trap - EXIT INT TERM
}

"${ROOT_DIR}/scripts/seed-e2e-db.sh" "$DB_PATH"
capture_screen "${ARTIFACT_DIR}/desktop-main.png" main
capture_screen "${ARTIFACT_DIR}/desktop-editor.png" editor

echo "Saved screenshots:"
echo "  ${ARTIFACT_DIR}/desktop-main.png"
echo "  ${ARTIFACT_DIR}/desktop-editor.png"
echo "  ${ARTIFACT_DIR}/desktop-editor-bottom.png"
