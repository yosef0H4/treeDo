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
    explicitScheduledDay INTEGER,
    effectiveScheduledDay INTEGER,
    nextDueAt INTEGER,
    explicitRarity TEXT,
    effectiveRarity TEXT NOT NULL,
    explicitVanished INTEGER,
    effectiveVanished INTEGER NOT NULL DEFAULT 0,
    sortPosition INTEGER,
    rotationCurrentChildId TEXT,
    rotationCycleStartedAt INTEGER,
    rotationAvailableAt INTEGER,
    lastOutcomeAt INTEGER,
    lastRotationCompletedAt INTEGER,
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

INSERT INTO TodoItem (id, parentId, title, icon, kind, explicitScheduledTimeMinutes, effectiveScheduledTimeMinutes, nextDueAt, explicitRarity, effectiveRarity, sortPosition, rotationCurrentChildId, rotationCycleStartedAt, rotationAvailableAt, lastOutcomeAt, lastRotationCompletedAt, isExpanded, deleted, createdAt, updatedAt, syncedAt) VALUES
('day-root', NULL, 'Day', '☀️', 'TASK_FOLDER', 420, 420, NULL, 'RARE', 'RARE', 0, NULL, NULL, NULL, NULL, NULL, 1, 0, $NOW_MS, $NOW_MS, NULL),
('task-early', 'day-root', 'Early', '📝', 'TASK', 360, 360, $((NOW_MS + 6 * 60 * 60 * 1000)), 'RARE', 'RARE', 0, NULL, NULL, NULL, NULL, NULL, 0, 0, $NOW_MS, $NOW_MS, NULL),
('task-parent', 'day-root', 'Parent', '🧠', 'TASK_FOLDER', 420, 420, NULL, 'EPIC', 'EPIC', 1, NULL, NULL, NULL, NULL, NULL, 1, 0, $NOW_MS, $NOW_MS, NULL),
('task-child', 'task-parent', 'Child', '🔍', 'TASK_FOLDER', 450, 450, NULL, 'EPIC', 'EPIC', 0, NULL, NULL, NULL, NULL, NULL, 1, 0, $NOW_MS, $NOW_MS, NULL),
('task-child-2', 'task-child', 'Task2', '📌', 'TASK', 455, 455, $((NOW_MS + 7 * 60 * 60 * 1000)), 'EPIC', 'EPIC', 0, NULL, NULL, NULL, NULL, NULL, 0, 0, $NOW_MS, $NOW_MS, NULL),
('task-late', 'day-root', 'Late', '📚', 'TASK', 480, 480, $((NOW_MS + 8 * 60 * 60 * 1000)), 'COMMON', 'COMMON', 2, NULL, NULL, NULL, NULL, NULL, 0, 0, $NOW_MS, $NOW_MS, NULL),
('task-fourth', 'day-root', 'Fourth', '💪', 'TASK', 540, 540, $((NOW_MS + 9 * 60 * 60 * 1000)), 'UNCOMMON', 'UNCOMMON', 3, NULL, NULL, NULL, NULL, NULL, 0, 0, $NOW_MS, $NOW_MS, NULL),
('task-empty-parent', 'day-root', 'Empty task folder', '🧩', 'TASK_FOLDER', 390, 390, NULL, 'RARE', 'RARE', 4, NULL, NULL, NULL, NULL, NULL, 1, 0, $NOW_MS, $NOW_MS, NULL),
('task-empty-folder', 'task-empty-parent', 'Empty folder', '📁', 'FOLDER', NULL, 390, NULL, NULL, 'RARE', 0, NULL, NULL, NULL, NULL, NULL, 1, 0, $NOW_MS, $NOW_MS, NULL),
('task-fifth', 'day-root', 'Fifth', '🚀', 'TASK', 600, 600, $((NOW_MS + 10 * 60 * 60 * 1000)), 'LEGEND', 'LEGEND', 5, NULL, NULL, NULL, NULL, NULL, 0, 0, $NOW_MS, $NOW_MS, NULL),
('type-demo-folder', 'day-root', 'Project steps', '🗂️', 'TASK_FOLDER', 1080, 1080, NULL, 'UNCOMMON', 'UNCOMMON', -3, NULL, NULL, NULL, NULL, NULL, 1, 0, $NOW_MS, $NOW_MS, NULL),
('type-demo-task', 'type-demo-folder', 'Draft outline', '✍️', 'TASK', 1090, 1090, $((NOW_MS + 14 * 60 * 60 * 1000)), 'UNCOMMON', 'UNCOMMON', 0, NULL, NULL, NULL, NULL, NULL, 0, 0, $NOW_MS, $NOW_MS, NULL),
('folder-reference', 'day-root', 'Reference folder', '📁', 'FOLDER', NULL, 420, NULL, NULL, 'RARE', -2, NULL, NULL, NULL, NULL, NULL, 0, 0, $NOW_MS, $NOW_MS, NULL),
('rotation-workout', 'day-root', 'Workout rotation', '🔄', 'ROTATING_FOLDER', 1020, 1020, NULL, 'RARE', 'RARE', -1, 'rotation-legs', $NOW_MS, NULL, NULL, NULL, 1, 0, $NOW_MS, $NOW_MS, NULL),
('rotation-legs', 'rotation-workout', 'Leg day', '🦵', 'TASK', 1030, 1030, $((NOW_MS + 12 * 60 * 60 * 1000)), 'EPIC', 'EPIC', 0, NULL, NULL, NULL, NULL, NULL, 0, 0, $NOW_MS, $NOW_MS, NULL),
('rotation-arms', 'rotation-workout', 'Arm day', '💪', 'TASK', 1040, 1040, $((NOW_MS + 13 * 60 * 60 * 1000)), 'RARE', 'RARE', 1, NULL, NULL, NULL, NULL, NULL, 0, 0, $NOW_MS, $NOW_MS, NULL),
-- Keep this branch last in the editor timeline.  Its three folder rows sit directly
-- above Day at the fixed E2E window size, making page-swipe coordinates deterministic.
('e2e-world', 'day-root', 'E2E world', '🗂️', 'FOLDER', 1430, 1430, NULL, 'RARE', 'RARE', 99, NULL, NULL, NULL, NULL, NULL, 1, 0, $NOW_MS, $NOW_MS, NULL),
('e2e-world-nested', 'e2e-world', 'E2E nested', '📁', 'FOLDER', 1431, 1431, NULL, 'RARE', 'RARE', 0, NULL, NULL, NULL, NULL, NULL, 1, 0, $NOW_MS, $NOW_MS, NULL),
('e2e-world-leaf', 'e2e-world-nested', 'E2E leaf', '📌', 'TASK', 1432, 1432, $((NOW_MS + 16 * 60 * 60 * 1000)), 'RARE', 'RARE', 0, NULL, NULL, NULL, NULL, NULL, 0, 0, $NOW_MS, $NOW_MS, NULL);

UPDATE TodoItem SET explicitVanished = 1, effectiveVanished = 1 WHERE id = 'task-fourth';

INSERT INTO SyncMeta(key, value) VALUES
('profile_rank', 'BRONZE'),
('profile_mmr', '0'),
('profile_updated_at', '$NOW_MS'),
('settings_rank_target_mmr', '12000'),
('settings_updated_at', '$NOW_MS');
SQL

echo "Seeded $DB_PATH"
