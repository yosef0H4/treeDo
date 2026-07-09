#!/usr/bin/env sh
set -eu

ROOT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"

cd "$ROOT_DIR"

./gradlew :desktopTui:installDist

exec "$ROOT_DIR/desktopTui/build/install/desktopTui/bin/desktopTui"
