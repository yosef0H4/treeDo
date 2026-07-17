#!/usr/bin/env sh
set -eu

# Renders the 4 redesign demo variants (TODO_DEMO_VARIANT=1..4) on the real
# desktop app and screenshots each in both MAIN and EDITOR modes.
# Output: artifacts/demos/demo{N}-{main,editor}.png

ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
ARTIFACT_DIR="${ROOT_DIR}/artifacts/demos"
LOG_PATH="${ARTIFACT_DIR}/demo-app.log"

mkdir -p "$ARTIFACT_DIR"
rm -f "$ARTIFACT_DIR"/demo*.png "$LOG_PATH"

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

capture() {
  output_path="$1"
  variant="$2"
  start_mode="$3"

  xdotool search --name '^treeDo$' windowkill %@ >/dev/null 2>&1 || true

  setsid sh -c "
    cd '$ROOT_DIR'
    TODO_DEMO_VARIANT='$variant' TODO_DESKTOP_START_MODE='$start_mode' ./gradlew :desktopApp:run >>'$LOG_PATH' 2>&1
  " &
  APP_PID=$!

  cleanup() { kill -TERM -- "-$APP_PID" >/dev/null 2>&1 || true; }
  trap cleanup EXIT INT TERM

  WINDOW_ID=""
  for _ in $(seq 1 120); do
    WINDOW_ID="$(xdotool search --name '^treeDo$' 2>/dev/null | head -n 1 || true)"
    [ -n "$WINDOW_ID" ] && break
    sleep 1
  done

  if [ -z "$WINDOW_ID" ]; then
    echo "treeDo window did not appear for variant $variant ($start_mode)"
    exit 1
  fi

  xdotool windowactivate "$WINDOW_ID" >/dev/null 2>&1 || true
  sleep 1
  # Enforce a consistent window size; the WM sometimes ignores the first request,
  # so retry until the geometry actually reports 1000x1100 (or we give up).
  for _ in $(seq 1 10); do
    xdotool windowmove "$WINDOW_ID" 0 0 >/dev/null 2>&1 || true
    xdotool windowsize "$WINDOW_ID" 420 920 >/dev/null 2>&1 || true
    sleep 0.5
    geom="$(xdotool getwindowgeometry "$WINDOW_ID" 2>/dev/null | grep -i geometry || true)"
    case "$geom" in
      *420x920*) break ;;
    esac
  done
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

for v in 1 2 3 4 5; do
  capture "${ARTIFACT_DIR}/demo${v}-main.png" "$v" main
  capture "${ARTIFACT_DIR}/demo${v}-editor.png" "$v" editor
done

# Rank-module demos (6-10) and background demos (11-21) only render the main
# screen — no editor variant. Variant 21 is animated; this captures a single
# static frame of it, not motion.
for v in 6 7 8 9 10 11 12 13 14 15 16 17 18 19 20 21; do
  capture "${ARTIFACT_DIR}/demo${v}-main.png" "$v" main
done

echo "Saved demo screenshots to ${ARTIFACT_DIR}:"
ls -1 "${ARTIFACT_DIR}"/demo*.png
