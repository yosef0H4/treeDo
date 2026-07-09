#!/usr/bin/env sh
set -eu

# Launch a single redesign demo interactively for hands-on review.
# Usage: ./scripts/run-demo.sh <variant 1-5> [main|editor]
#
#   1 = RAIL      2 = MARQUEE      3 = DECK      4 = TICKET      5 = CHAT
#
# Opens a real 420x920 desktop window. Note: these are static visual demos —
# hover/click states like the mid-swipe or torn-ticket reveals are baked into
# the layout, not live gesture handling.

ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"

VARIANT="${1:-}"
MODE="${2:-main}"

case "$VARIANT" in
  1|2|3|4|5) ;;
  *)
    echo "Usage: $0 <variant 1-5> [main|editor]"
    echo ""
    echo "  1 = RAIL      2 = MARQUEE      3 = DECK      4 = TICKET      5 = CHAT"
    echo ""
    echo "Examples:"
    echo "  $0 1            # RAIL, main screen"
    echo "  $0 2 editor      # MARQUEE, editor screen"
    exit 1
    ;;
esac

case "$MODE" in
  main|editor) ;;
  *)
    echo "Mode must be 'main' or 'editor', got: $MODE"
    exit 1
    ;;
esac

names="RAIL MARQUEE DECK TICKET CHAT"
name="$(echo "$names" | tr ' ' '\n' | sed -n "${VARIANT}p")"

echo "Launching demo $VARIANT ($name) — $MODE screen. Close the window to exit."
cd "$ROOT_DIR"
TODO_DEMO_VARIANT="$VARIANT" TODO_DESKTOP_START_MODE="$MODE" ./gradlew :desktopApp:run
