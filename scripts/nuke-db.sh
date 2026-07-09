#!/usr/bin/env sh
set -eu

DESKTOP_DB="${HOME}/.todo/todo.db"
ANDROID_PACKAGE="com.todo.android"
WEAR_PACKAGE="com.todo.wear"

echo "Nuking desktop database..."
rm -f "$DESKTOP_DB"

if command -v adb >/dev/null 2>&1; then
  echo "Clearing Android app data for ${ANDROID_PACKAGE}..."
  adb shell pm clear "$ANDROID_PACKAGE" >/dev/null 2>&1 || echo "Skipping ${ANDROID_PACKAGE} (no connected device/emulator or package missing)"

  echo "Clearing Wear app data for ${WEAR_PACKAGE}..."
  adb shell pm clear "$WEAR_PACKAGE" >/dev/null 2>&1 || echo "Skipping ${WEAR_PACKAGE} (no connected device/watch or package missing)"
else
  echo "adb not found; skipped Android/Wear app data reset."
fi

echo "Done."
