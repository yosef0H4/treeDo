#!/usr/bin/env sh
set -eu

ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
ARTIFACT_DIR="${ROOT_DIR}/artifacts/e2e"
DB_PATH="${ARTIFACT_DIR}/todo.db"
LOG_PATH="${ARTIFACT_DIR}/desktop-app.log"
E2E_DISPLAY=":99"

Xvfb "$E2E_DISPLAY" -screen 0 1200x800x24 -ac >/tmp/todo-e2e-xvfb.log 2>&1 &
XVFB_PID=$!
export DISPLAY="$E2E_DISPLAY"
trap 'kill "$XVFB_PID" >/dev/null 2>&1 || true' EXIT INT TERM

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
    WINDOW_ID="$(xdotool search --class 'com-todo-desktop-MainKt' 2>/dev/null | tail -n 1 || true)"
    if [ -n "$WINDOW_ID" ]; then
      break
    fi
    sleep 1
  done

  if [ -z "$WINDOW_ID" ]; then
    echo "Todo window did not appear"
    exit 1
  fi

  for _ in $(seq 1 20); do
    xdotool windowraise "$WINDOW_ID" >/dev/null 2>&1 || true
    xdotool windowfocus "$WINDOW_ID" >/dev/null 2>&1 || true
    [ "$(xdotool getwindowfocus 2>/dev/null || true)" = "$WINDOW_ID" ] && break
    sleep 0.1
  done
  [ "$(xdotool getwindowfocus)" = "$WINDOW_ID" ] || { echo "Todo window did not receive focus"; exit 1; }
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

capture_swipe_result() {
  output_path="$1"

  # Keep the visible Task2 task among the four closest tasks after rescheduling,
  # so the test proves it returns to the UI instead of merely being persisted.
  prepared=0
  for _ in $(seq 1 100); do
    if sqlite3 "$DB_PATH" "UPDATE TodoItem SET nextDueAt = nextDueAt + 259200000 WHERE id = 'task-child-2'; UPDATE TodoItem SET nextDueAt = nextDueAt + 345600000 WHERE id IN ('task-late', 'task-fourth', 'task-fifth', 'rotation-legs', 'rotation-arms', 'type-demo-task');" 2>/dev/null; then
      prepared=1
      break
    fi
    sleep 0.1
  done
  [ "$prepared" -eq 1 ] || { echo "Could not prepare swipe database"; exit 1; }
  before_due="$(sqlite3 "$DB_PATH" "SELECT nextDueAt FROM TodoItem WHERE id = 'task-child-2';")"

  setsid sh -c "
    cd '$ROOT_DIR'
    TODO_DESKTOP_DB_PATH='$DB_PATH' TODO_DESKTOP_START_MODE=main ./gradlew :desktopApp:run >'$LOG_PATH' 2>&1
  " &
  APP_PID=$!

  cleanup() {
    kill -TERM -- "-$APP_PID" >/dev/null 2>&1 || true
  }
  trap cleanup EXIT INT TERM

  WINDOW_ID=""
  for _ in $(seq 1 120); do
    WINDOW_ID="$(xdotool search --class 'com-todo-desktop-MainKt' 2>/dev/null | tail -n 1 || true)"
    [ -n "$WINDOW_ID" ] && break
    sleep 1
  done
  [ -n "$WINDOW_ID" ] || { echo "Todo window did not appear for swipe test"; exit 1; }

  for _ in $(seq 1 20); do
    xdotool windowraise "$WINDOW_ID" >/dev/null 2>&1 || true
    xdotool windowfocus "$WINDOW_ID" >/dev/null 2>&1 || true
    [ "$(xdotool getwindowfocus 2>/dev/null || true)" = "$WINDOW_ID" ] && break
    sleep 0.1
  done
  [ "$(xdotool getwindowfocus)" = "$WINDOW_ID" ] || { echo "Todo window did not receive focus for swipe test"; exit 1; }
  xdotool windowsize "$WINDOW_ID" 1000 1100 >/dev/null 2>&1 || true
  xdotool windowmove "$WINDOW_ID" 0 0 >/dev/null 2>&1 || true
  sleep 2
  # Compose may render a smaller surface inside the native window when the
  # X display is constrained. Measure the non-black rendered surface so the
  # gesture never lands in the unused part of the window.
  if [ "$CAPTURE_TOOL" = "import" ]; then
    import -window "$WINDOW_ID" "${ARTIFACT_DIR}/swipe-before.png"
    rendered_size="$(convert "${ARTIFACT_DIR}/swipe-before.png" -trim -format '%w %h' info:)"
    set -- $rendered_size
    rendered_width="$1"
    rendered_height="$2"
  else
    rendered_width=800
    rendered_height=600
  fi
  swipe_y=$((rendered_height - 80))
  swipe_start_x=$((rendered_width / 2 - 45))
  swipe_end_x=$((rendered_width - 35))

  # Coordinates are relative to Todo's own window, not the desktop. Task2 is the
  # visible bottom task in the deterministic seed at this window size.
  xdotool mousemove --window "$WINDOW_ID" "$swipe_start_x" "$swipe_y"
  xdotool mousedown 1
  for fraction in 1 2 3 4 5; do
    x=$((swipe_start_x + (swipe_end_x - swipe_start_x) * fraction / 5))
    xdotool mousemove --window "$WINDOW_ID" "$x" "$swipe_y"
    sleep 0.08
  done
  xdotool mouseup 1

  updated=0
  for _ in $(seq 1 100); do
    after_due="$(sqlite3 "$DB_PATH" "SELECT nextDueAt FROM TodoItem WHERE id = 'task-child-2';" 2>/dev/null || true)"
    if [ -n "$after_due" ] && [ "$after_due" -gt "$before_due" ]; then
      updated=1
      break
    fi
    sleep 0.1
  done
  [ "$updated" -eq 1 ] || { echo "Swipe did not reschedule task-child-2"; exit 1; }

  sleep 1
  if [ "$CAPTURE_TOOL" = "import" ]; then
    import -window "$WINDOW_ID" "$output_path"
  else
    grim "$output_path"
  fi

  xdotool windowkill "$WINDOW_ID" >/dev/null 2>&1 || true
  kill -TERM -- "-$APP_PID" >/dev/null 2>&1 || true
  wait "$APP_PID" 2>/dev/null || true
  trap - EXIT INT TERM
}

"${ROOT_DIR}/scripts/seed-e2e-db.sh" "$DB_PATH"
capture_screen "${ARTIFACT_DIR}/desktop-main.png" main
capture_screen "${ARTIFACT_DIR}/desktop-editor.png" editor
"${ROOT_DIR}/scripts/seed-e2e-db.sh" "$DB_PATH"
capture_swipe_result "${ARTIFACT_DIR}/desktop-main-after-swipe.png"

echo "Saved screenshots:"
echo "  ${ARTIFACT_DIR}/desktop-main.png"
echo "  ${ARTIFACT_DIR}/desktop-editor.png"
echo "  ${ARTIFACT_DIR}/desktop-editor-bottom.png"
echo "  ${ARTIFACT_DIR}/desktop-main-after-swipe.png"
