#!/usr/bin/env sh
set -eu

# Launch a single redesign, rank-module, or background demo interactively for hands-on review.
# Usage: ./scripts/run-demo.sh <variant 1-21> [main|editor]
#
#   1 = RAIL      2 = MARQUEE      3 = DECK      4 = TICKET      5 = CHAT
#   6 = ARC       7 = LEDGER       8 = STRIP     9 = CONSTELLATION  10 = PLAQUE
#   11 = STARFIELD  12 = CONTOUR  13 = GRID  14 = AURORA  15 = TOPOGRAPHY
#   16 = GALAXY     17 = OCEAN    18 = NEBULA  19 = CIRCUIT  20 = DRIFT
#   21 = OCEAN (animated)  22 = RANK-UP CEREMONY (animated)  23 = RANK AMBIENCE (TODO_DEMO_RANK=0..6)
#
# Opens a real 420x920 desktop window. Note: variants 1-5 are static visual
# demos — hover/click states like the mid-swipe or torn-ticket reveals are
# baked into the layout, not live gesture handling. Variants 6-21 (rank-module
# and background demos) ignore the main/editor mode argument — they always
# render the main screen. Variant 21 is animated; the rest are static.

ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"

VARIANT="${1:-}"
MODE="${2:-main}"

case "$VARIANT" in
  1|2|3|4|5|6|7|8|9|10|11|12|13|14|15|16|17|18|19|20|21|22|23) ;;
  *)
    echo "Usage: $0 <variant 1-23> [main|editor]"
    echo ""
    echo "  1 = RAIL      2 = MARQUEE      3 = DECK      4 = TICKET      5 = CHAT"
    echo "  6 = ARC       7 = LEDGER       8 = STRIP     9 = CONSTELLATION  10 = PLAQUE"
    echo "  11 = STARFIELD  12 = CONTOUR  13 = GRID  14 = AURORA  15 = TOPOGRAPHY"
    echo "  16 = GALAXY     17 = OCEAN    18 = NEBULA  19 = CIRCUIT  20 = DRIFT"
    echo "  21 = OCEAN (animated)"
    echo ""
    echo "Examples:"
    echo "  $0 1            # RAIL, main screen"
    echo "  $0 2 editor      # MARQUEE, editor screen"
    echo "  $0 7             # LEDGER rank-module demo"
    echo "  $0 11            # STARFIELD background demo"
    echo "  $0 16            # GALAXY composite background demo"
    echo "  $0 21            # OCEAN animated background demo"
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

names="RAIL MARQUEE DECK TICKET CHAT ARC LEDGER STRIP CONSTELLATION PLAQUE STARFIELD CONTOUR GRID AURORA TOPOGRAPHY GALAXY OCEAN NEBULA CIRCUIT DRIFT OCEAN_ANIMATED"
name="$(echo "$names" | tr ' ' '\n' | sed -n "${VARIANT}p")"

echo "Launching demo $VARIANT ($name) — $MODE screen. Close the window to exit."
cd "$ROOT_DIR"
TODO_DEMO_VARIANT="$VARIANT" TODO_DESKTOP_START_MODE="$MODE" ./gradlew :desktopApp:run
