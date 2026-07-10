#!/usr/bin/env sh
set -eu

# Launch a single redesign or rank-module demo interactively for hands-on review.
# Usage: ./scripts/run-demo.sh <variant 1-10> [main|editor]
#
#   1 = RAIL      2 = MARQUEE      3 = DECK      4 = TICKET      5 = CHAT
#   6 = ARC       7 = LEDGER       8 = STRIP     9 = CONSTELLATION  10 = PLAQUE
#
# Opens a real 420x920 desktop window. Note: these are static visual demos —
# hover/click states like the mid-swipe or torn-ticket reveals are baked into
# the layout, not live gesture handling. Variants 6-10 (the rank-module demos)
# ignore the main/editor mode argument — they always render the main screen.

ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"

VARIANT="${1:-}"
MODE="${2:-main}"

case "$VARIANT" in
  1|2|3|4|5|6|7|8|9|10) ;;
  *)
    echo "Usage: $0 <variant 1-10> [main|editor]"
    echo ""
    echo "  1 = RAIL      2 = MARQUEE      3 = DECK      4 = TICKET      5 = CHAT"
    echo "  6 = ARC       7 = LEDGER       8 = STRIP     9 = CONSTELLATION  10 = PLAQUE"
    echo ""
    echo "Examples:"
    echo "  $0 1            # RAIL, main screen"
    echo "  $0 2 editor      # MARQUEE, editor screen"
    echo "  $0 7             # LEDGER rank-module demo"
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

names="RAIL MARQUEE DECK TICKET CHAT ARC LEDGER STRIP CONSTELLATION PLAQUE"
name="$(echo "$names" | tr ' ' '\n' | sed -n "${VARIANT}p")"

echo "Launching demo $VARIANT ($name) — $MODE screen. Close the window to exit."
cd "$ROOT_DIR"
TODO_DEMO_VARIANT="$VARIANT" TODO_DESKTOP_START_MODE="$MODE" ./gradlew :desktopApp:run
