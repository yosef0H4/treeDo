#!/usr/bin/env sh
set -eu

DB_PATH="${1:-${HOME}/.todo/todo.db}"
NOW_MS="${NOW_MS:-$(date +%s000)}"

mkdir -p "$(dirname "$DB_PATH")"
rm -f "$DB_PATH"

sqlite3 "$DB_PATH" <<SQL
CREATE TABLE TodoItem (
    id TEXT NOT NULL PRIMARY KEY,
    parentId TEXT,
    title TEXT NOT NULL,
    icon TEXT NOT NULL,
    kind TEXT NOT NULL,
    explicitScheduledTimeMinutes INTEGER,
    effectiveScheduledTimeMinutes INTEGER NOT NULL,
    nextDueAt INTEGER,
    explicitRarity TEXT,
    effectiveRarity TEXT NOT NULL,
    isExpanded INTEGER NOT NULL DEFAULT 0,
    deleted INTEGER NOT NULL DEFAULT 0,
    createdAt INTEGER NOT NULL,
    updatedAt INTEGER NOT NULL,
    syncedAt INTEGER
);

CREATE TABLE SyncMeta (
    key TEXT NOT NULL PRIMARY KEY,
    value TEXT NOT NULL
);

INSERT INTO TodoItem VALUES
('day-root', NULL, 'Day', '☀️', 'FOLDER', 420, 420, NULL, 'RARE', 'RARE', 1, 0, $NOW_MS, $NOW_MS, NULL),
('task-early', 'day-root', 'Early', '📝', 'TASK', 360, 360, $((NOW_MS + 6 * 60 * 60 * 1000)), 'RARE', 'RARE', 0, 0, $NOW_MS, $NOW_MS, NULL),
('task-parent', 'day-root', 'Parent', '🧠', 'TASK', 420, 420, NULL, 'EPIC', 'EPIC', 1, 0, $NOW_MS, $NOW_MS, NULL),
('task-child', 'task-parent', 'Child', '🔍', 'TASK', 450, 450, $((NOW_MS + 7 * 60 * 60 * 1000)), 'EPIC', 'EPIC', 1, 0, $NOW_MS, $NOW_MS, NULL),
('task-child-2', 'task-child', 'Task2', '📌', 'TASK', 455, 455, $((NOW_MS + 7 * 60 * 60 * 1000)), 'EPIC', 'EPIC', 0, 0, $NOW_MS, $NOW_MS, NULL),
('task-late', 'day-root', 'Late', '📚', 'TASK', 480, 480, $((NOW_MS + 8 * 60 * 60 * 1000)), 'COMMON', 'COMMON', 0, 0, $NOW_MS, $NOW_MS, NULL),
('task-fourth', 'day-root', 'Fourth', '💪', 'TASK', 540, 540, $((NOW_MS + 9 * 60 * 60 * 1000)), 'UNCOMMON', 'UNCOMMON', 0, 0, $NOW_MS, $NOW_MS, NULL),
('task-empty-parent', 'day-root', 'Empty task folder', '🧩', 'TASK', 390, 390, NULL, 'RARE', 'RARE', 1, 0, $NOW_MS, $NOW_MS, NULL),
('task-empty-folder', 'task-empty-parent', 'Empty folder', '📁', 'FOLDER', NULL, 390, NULL, NULL, 'RARE', 1, 0, $NOW_MS, $NOW_MS, NULL),
('task-fifth', 'day-root', 'Fifth', '🚀', 'TASK', 600, 600, $((NOW_MS + 10 * 60 * 60 * 1000)), 'LEGEND', 'LEGEND', 0, 0, $NOW_MS, $NOW_MS, NULL);

INSERT INTO SyncMeta(key, value) VALUES
('profile_rank', 'BRONZE'),
('profile_mmr', '0'),
('profile_updated_at', '$NOW_MS'),
('settings_rank_target_mmr', '12000'),
('settings_updated_at', '$NOW_MS');
SQL

echo "Seeded $DB_PATH"
