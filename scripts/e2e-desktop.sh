#!/usr/bin/env sh
set -eu

ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
ARTIFACT_DIR="${ROOT_DIR}/artifacts/e2e"
DB_PATH="${ARTIFACT_DIR}/todo.db"
LOG_PATH="${ARTIFACT_DIR}/desktop-app.log"
E2E_DISPLAY=":99"
LOCK_DIR="${ARTIFACT_DIR}/.e2e-lock"
APP_PID=""

mkdir -p "$ARTIFACT_DIR"
if ! mkdir "$LOCK_DIR" 2>/dev/null; then
  echo "Another desktop E2E run owns ${LOCK_DIR}"
  exit 1
fi

stop_app() {
  if [ -n "$APP_PID" ]; then
    kill -TERM -- "-$APP_PID" >/dev/null 2>&1 || true
    wait "$APP_PID" 2>/dev/null || true
    APP_PID=""
  fi
}

cleanup() {
  stop_app
  kill "$XVFB_PID" >/dev/null 2>&1 || true
  rm -rf "$LOCK_DIR"
}

Xvfb "$E2E_DISPLAY" -screen 0 1200x800x24 -ac >/tmp/todo-e2e-xvfb.log 2>&1 &
XVFB_PID=$!
export DISPLAY="$E2E_DISPLAY"
trap cleanup EXIT INT TERM

sleep 0.2
if ! kill -0 "$XVFB_PID" 2>/dev/null; then
  cat /tmp/todo-e2e-xvfb.log
  exit 1
fi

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

  xdotool search --name '^treeDo$' windowkill %@ >/dev/null 2>&1 || true

  setsid sh -c "
    cd '$ROOT_DIR'
    TODO_DESKTOP_DB_PATH='$DB_PATH' TODO_DESKTOP_START_MODE='$start_mode' ./gradlew :desktopApp:run >'$LOG_PATH' 2>&1
  " &
  APP_PID=$!

  WINDOW_ID=""
  for _ in $(seq 1 120); do
    WINDOW_ID="$(xdotool search --class 'com-todo-desktop-MainKt' 2>/dev/null | tail -n 1 || true)"
    if [ -n "$WINDOW_ID" ]; then
      break
    fi
    sleep 1
  done

  if [ -z "$WINDOW_ID" ]; then
    echo "treeDo window did not appear"
    exit 1
  fi

  for _ in $(seq 1 20); do
    xdotool windowraise "$WINDOW_ID" >/dev/null 2>&1 || true
    xdotool windowfocus "$WINDOW_ID" >/dev/null 2>&1 || true
    [ "$(xdotool getwindowfocus 2>/dev/null || true)" = "$WINDOW_ID" ] && break
    sleep 0.1
  done
  [ "$(xdotool getwindowfocus)" = "$WINDOW_ID" ] || { echo "treeDo window did not receive focus"; exit 1; }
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
  stop_app
}

capture_swipe_result() {
  output_path="$1"

  # Move the ordinary seeded tasks away so the visible E2E leaf is the deterministic
  # swipe target in the four-item shared projection.
  prepared=0
  for _ in $(seq 1 100); do
    if sqlite3 "$DB_PATH" "UPDATE TodoItem SET nextDueAt = nextDueAt + 259200000 WHERE id = 'task-child-2'; UPDATE TodoItem SET nextDueAt = nextDueAt + 345600000 WHERE id IN ('task-late', 'task-fourth', 'task-fifth', 'rotation-legs', 'rotation-arms', 'type-demo-task');" 2>/dev/null; then
      prepared=1
      break
    fi
    sleep 0.1
  done
  [ "$prepared" -eq 1 ] || { echo "Could not prepare swipe database"; exit 1; }
  before_due="$(sqlite3 "$DB_PATH" "SELECT nextDueAt FROM TodoItem WHERE id = 'e2e-world-leaf';")"

  setsid sh -c "
    cd '$ROOT_DIR'
    TODO_DESKTOP_DB_PATH='$DB_PATH' TODO_DESKTOP_START_MODE=main ./gradlew :desktopApp:run >'$LOG_PATH' 2>&1
  " &
  APP_PID=$!

  WINDOW_ID=""
  for _ in $(seq 1 120); do
    WINDOW_ID="$(xdotool search --class 'com-todo-desktop-MainKt' 2>/dev/null | tail -n 1 || true)"
    [ -n "$WINDOW_ID" ] && break
    sleep 1
  done
  [ -n "$WINDOW_ID" ] || { echo "treeDo window did not appear for swipe test"; exit 1; }

  for _ in $(seq 1 20); do
    xdotool windowraise "$WINDOW_ID" >/dev/null 2>&1 || true
    xdotool windowfocus "$WINDOW_ID" >/dev/null 2>&1 || true
    [ "$(xdotool getwindowfocus 2>/dev/null || true)" = "$WINDOW_ID" ] && break
    sleep 0.1
  done
  [ "$(xdotool getwindowfocus)" = "$WINDOW_ID" ] || { echo "treeDo window did not receive focus for swipe test"; exit 1; }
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
  # The Next view bottom-anchors its rows above the bottom bar; the E2E leaf is the
  # second-from-bottom of the three visible rows (row pitch ~103px at this size).
  swipe_y=$((rendered_height - 225))
  swipe_start_x=$((rendered_width / 2 - 45))
  swipe_end_x=$((rendered_width - 35))

  # Coordinates are relative to treeDo's own window, not the desktop. The drag may pass
  # over the view switcher, which is fine — the row owns the pointer once dragging.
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
    after_due="$(sqlite3 "$DB_PATH" "SELECT nextDueAt FROM TodoItem WHERE id = 'e2e-world-leaf';" 2>/dev/null || true)"
    if [ -n "$after_due" ] && [ "$after_due" -gt "$before_due" ]; then
      updated=1
      break
    fi
    sleep 0.1
  done
  [ "$updated" -eq 1 ] || { echo "Swipe did not reschedule e2e-world-leaf"; exit 1; }

  sleep 1
  if [ "$CAPTURE_TOOL" = "import" ]; then
    import -window "$WINDOW_ID" "$output_path"
  else
    grim "$output_path"
  fi

  xdotool windowkill "$WINDOW_ID" >/dev/null 2>&1 || true
  stop_app
}

capture_editor_world_navigation() {
  # This is deliberately a single app session: the intermediate captures exercise the
  # interactive state machine, rather than merely showing independent final screens.
  setsid sh -c "
    cd '$ROOT_DIR'
    TODO_DESKTOP_DB_PATH='$DB_PATH' TODO_DESKTOP_START_MODE=editor ./gradlew :desktopApp:run >'$LOG_PATH' 2>&1
  " &
  APP_PID=$!

  WINDOW_ID=""
  for _ in $(seq 1 120); do
    WINDOW_ID="$(xdotool search --class 'com-todo-desktop-MainKt' 2>/dev/null | tail -n 1 || true)"
    [ -n "$WINDOW_ID" ] && break
    sleep 1
  done
  [ -n "$WINDOW_ID" ] || { echo "treeDo window did not appear for folder-world test"; exit 1; }

  for _ in $(seq 1 20); do
    xdotool windowraise "$WINDOW_ID" >/dev/null 2>&1 || true
    xdotool windowfocus "$WINDOW_ID" >/dev/null 2>&1 || true
    [ "$(xdotool getwindowfocus 2>/dev/null || true)" = "$WINDOW_ID" ] && break
    sleep 0.1
  done
  [ "$(xdotool getwindowfocus)" = "$WINDOW_ID" ] || { echo "treeDo window did not receive focus for folder-world test"; exit 1; }
  xdotool windowsize "$WINDOW_ID" 1000 1100 >/dev/null 2>&1 || true
  xdotool windowmove "$WINDOW_ID" 0 0 >/dev/null 2>&1 || true
  sleep 2

  world_before="${ARTIFACT_DIR}/desktop-editor-world-base.png"
  if [ "$CAPTURE_TOOL" = "import" ]; then
    import -window "$WINDOW_ID" "$world_before"
    rendered_size="$(convert "$world_before" -trim -format '%w %h' info:)"
    set -- $rendered_size
    rendered_width="$1"
    rendered_height="$2"
  else
    grim "$world_before"
    # The project CI image uses ImageMagick. Keep an explicit fallback for local grim-only runs.
    rendered_width=800
    rendered_height=600
  fi

  # seed-e2e-db keeps E2E world, E2E nested, E2E leaf, then Day as the final
  # bottom-up rows. These centers leave clear space around the row controls.
  world_y=$((rendered_height - 140))
  nested_y=$((rendered_height - 215))
  body_x=$((rendered_width / 2))
  forward_end_x=$((rendered_width / 10))
  back_start_x=$((rendered_width / 10))
  back_end_x=$((rendered_width - rendered_width / 10))

  capture_window() {
    if [ "$CAPTURE_TOOL" = "import" ]; then
      import -window "$WINDOW_ID" "$1"
    else
      grim "$1"
    fi
  }

  drag_forward_to_midpoint() {
    xdotool mousemove --window "$WINDOW_ID" "$body_x" "$1"
    xdotool mousedown 1
    xdotool mousemove --window "$WINDOW_ID" "$((body_x - (body_x - forward_end_x) * 3 / 5))" "$1"
    sleep 0.25
  }

  drag_back_to_midpoint() {
    xdotool mousemove --window "$WINDOW_ID" "$back_start_x" "$1"
    xdotool mousedown 1
    xdotool mousemove --window "$WINDOW_ID" "$((back_start_x + (back_end_x - back_start_x) * 3 / 5))" "$1"
    sleep 0.25
  }

  # Forward: capture the live page transition before release, then the committed folder world.
  drag_forward_to_midpoint "$world_y"
  capture_window "${ARTIFACT_DIR}/desktop-editor-world-forward-drag.png"
  xdotool mousemove --window "$WINDOW_ID" "$forward_end_x" "$world_y"
  xdotool mouseup 1
  sleep 0.7
  capture_window "${ARTIFACT_DIR}/desktop-editor-world-entered.png"

  # A short forward drag must spring fully back and must not leave reveal UI or a stale offset.
  xdotool mousemove --window "$WINDOW_ID" "$body_x" "$nested_y"
  xdotool mousedown 1
  xdotool mousemove --window "$WINDOW_ID" "$((body_x - (body_x - forward_end_x) / 6))" "$nested_y"
  sleep 0.2
  xdotool mouseup 1
  sleep 0.5
  capture_window "${ARTIFACT_DIR}/desktop-editor-world-forward-cancel.png"

  # Open a nested world, then use page-level back. The root of the entered world is
  # still bottom anchored, so the fixed nested-row coordinate remains deterministic.
  drag_forward_to_midpoint "$nested_y"
  xdotool mousemove --window "$WINDOW_ID" "$forward_end_x" "$nested_y"
  xdotool mouseup 1
  sleep 0.7
  capture_window "${ARTIFACT_DIR}/desktop-editor-world-nested.png"

  drag_back_to_midpoint "$world_y"
  capture_window "${ARTIFACT_DIR}/desktop-editor-world-back-drag.png"
  xdotool mousemove --window "$WINDOW_ID" "$back_end_x" "$world_y"
  xdotool mouseup 1
  sleep 0.7
  capture_window "${ARTIFACT_DIR}/desktop-editor-world-returned.png"

  xdotool windowkill "$WINDOW_ID" >/dev/null 2>&1 || true
  stop_app
}

"${ROOT_DIR}/scripts/seed-e2e-db.sh" "$DB_PATH"
capture_screen "${ARTIFACT_DIR}/desktop-main.png" main
capture_screen "${ARTIFACT_DIR}/desktop-editor.png" editor
capture_editor_world_navigation
"${ROOT_DIR}/scripts/seed-e2e-db.sh" "$DB_PATH"
capture_swipe_result "${ARTIFACT_DIR}/desktop-main-after-swipe.png"

echo "Saved screenshots:"
echo "  ${ARTIFACT_DIR}/desktop-main.png"
echo "  ${ARTIFACT_DIR}/desktop-editor.png"
echo "  ${ARTIFACT_DIR}/desktop-editor-bottom.png"
echo "  ${ARTIFACT_DIR}/desktop-editor-world-base.png"
echo "  ${ARTIFACT_DIR}/desktop-editor-world-forward-drag.png"
echo "  ${ARTIFACT_DIR}/desktop-editor-world-entered.png"
echo "  ${ARTIFACT_DIR}/desktop-editor-world-forward-cancel.png"
echo "  ${ARTIFACT_DIR}/desktop-editor-world-nested.png"
echo "  ${ARTIFACT_DIR}/desktop-editor-world-back-drag.png"
echo "  ${ARTIFACT_DIR}/desktop-editor-world-returned.png"
echo "  ${ARTIFACT_DIR}/desktop-main-after-swipe.png"
