# KMP Todo

A cross-platform recurring task app built with **Kotlin Multiplatform** and **Compose Multiplatform**. It runs on Android, Wear OS, a desktop GUI, and a desktop TUI. Tasks use absolute daily deadlines, reset to the next day after success or failure, and feed a rank/MMR system with configurable difficulty.

---

## Architecture

```
todo/
├── shared/        ← KMP: models, SQLDelight DB, repository, sync engine, wear interfaces
├── server/        ← Ktor backend + H2/Postgres, REST sync endpoints
├── androidApp/    ← Compose phone UI + Wearable Data Layer push implementation
├── wearApp/       ← Compose-for-Wear-OS UI + WearableListenerService
├── desktopTui/    ← Mosaic terminal UI (Linux/Windows/macOS) — primary desktop client
└── desktopApp/    ← Compose Desktop GUI — kept for debugging / non-terminal users
```

### Sync topology

```
Desktop  ──── Ktor REST ────┐
Android  ──── Ktor REST ────┤  server (Ktor + Postgres/H2)
              │              └──────────────────────────────
     Wearable Data Layer
              │
           Wear OS
```

- **Phone ↔ Server** — offline-first pull/push over Ktor. Last-write-wins (LWW) conflict resolution using `updatedAt` timestamp. Soft-deletes via tombstone flag.
- **Desktop ↔ Server** — same sync engine, different SQLite driver.
- **Phone ↔ Watch** — Google Wearable Data Layer API (Bluetooth, no internet required on watch).
  - Phone pushes the full item list to the watch via `DataClient` after every sync or local change.
  - Watch sends toggle commands back to the phone via `MessageClient`.
  - Watch does **not** talk to the server directly — the phone is the bridge.

### Key design choices

| Concern | Choice | Why |
|---|---|---|
| Shared UI | Compose Multiplatform | Single Kotlin UI across all targets |
| Local DB | SQLDelight | Type-safe SQL, works on Android + JVM |
| Networking | Ktor client | KMP-native, pluggable engine per platform |
| DI | Koin | Lightweight, works in KMP commonMain |
| Sync conflicts | Last-write-wins on `updatedAt` | Simple, correct for a single-user app |
| Watch ↔ Phone | Wearable Data Layer | Native Android, no extra server needed |
| Testing | Pure JVM unit tests + fake interfaces | No emulator or device needed |

---

## Modules

### `shared`

Contains the cross-platform task model, recurring scheduling, ranking/MMR rules, SQLDelight persistence, sync, and the shared `TodoListViewModel`.

Platform-specific source sets in `shared`:

| Source set | Content |
|---|---|
| `androidMain` | `AndroidSqliteDriver` wiring via Koin |
| `desktopMain` | `JdbcSqliteDriver` wiring via Koin |

### `server`

Ktor (Netty) + Exposed + H2 (dev) / Postgres (prod). It syncs tasks, ranking profile, and app settings.

| Endpoint | Description |
|---|---|
| `POST /sync/push` | Upsert tasks plus ranking profile/settings; LWW on `updatedAt` |
| `GET /sync/pull?since=<ts>` | Return changed tasks plus current profile/settings |
| `GET /health` | Liveness check |

Run with H2 in-memory for local dev. Switch to Postgres by changing the JDBC URL in `Main.kt`.

### `androidApp`

Compose phone UI with:

- main screen limited to the 4 most urgent tasks
- tree editor with a fixed day root, folders, and nested tasks
- custom in-app hour/minute selector with AM/PM controls
- rarity selection
- rank progress header
- settings dialog for rank target MMR

### `wearApp`

- `WearMainActivity` — Compose-for-Wear-OS UI (`ScalingLazyColumn` of tasks, tap to toggle)
- `WearApplication` — Koin setup; loads `wearModule` which wires `WearMessageSender`
- `wear/impl/WatchDataLayerService.kt` — `WearableListenerService` that receives DataItem pushes from phone; delegates to `WatchDataReceiver.applyItems()`
- `wear/impl/WearMessageSender.kt` — real `MessageClient.sendMessage` command sender

### `desktopTui`

A keyboard-driven terminal UI built with [Mosaic](https://github.com/JakeWharton/mosaic). It stays aligned with the desktop GUI:

- main screen limited to the 4 most urgent tasks
- tree editor with a fixed day root, folders, and nested tasks
- visible rank/progress header
- settings screen for rank target MMR
- task success, skip, sync, add, edit, and delete flows

A plain JVM module using Gradle's `application` plugin, **not** Compose Desktop — Mosaic requires a real TTY and does not work via `./gradlew run` or an IDE run button (no pty is allocated). Build a distribution and run the generated script directly in a terminal emulator instead — see "Running" below.

### `desktopApp`

Compose Desktop GUI with the same two-screen model as the TUI:

- main screen limited to the 4 most urgent tasks
- tree editor with a fixed day root, folders, and nested tasks
- rank/MMR header
- settings dialog for rank target MMR

---

## Prerequisites

| Tool | Minimum |
|---|---|
| JDK | 17+ (JBR 21 from Android Studio is detected automatically) |
| Android SDK | API 35+ (`~/Android/Sdk`) |
| Gradle | Wrapper included (`./gradlew`) |

Set `ANDROID_HOME` or add `sdk.dir` to `local.properties` (auto-created on first build).

---

## Running

### Start the sync server

```bash
./gradlew :server:run
# Listening on http://localhost:8080
curl http://localhost:8080/health   # {"status":"ok"}
```

### Desktop TUI (recommended)

Mosaic needs a real TTY, so it must be run directly in a terminal emulator — **not** via `./gradlew run` or an IDE run button (both fail with "Unable to run in non-interactive mode.").

```bash
./gradlew :desktopTui:installDist
./desktopTui/build/install/desktopTui/bin/desktopTui
```

Or use the wrapper that rebuilds and launches the current TUI in the same terminal:

```bash
./scripts/run-tui.sh
```

Keys:

- main screen: `↑`/`k` and `↓`/`j` move, `Enter` success, `f` skip, `g` settings, `e` editor, `m` switch screens, `s` sync, `q` quit
- editor screen: `Enter` opens a selected folder (or edits a leaf), `e` edits any selected row, `Esc` goes back one focused-folder level, `Home` returns to the base tree, `a` adds a child, `x` expands/collapses, `[`/`]` reorder rotation slots, `m` switches screens, `g` opens settings
- editor form: `↑`/`↓` switch fields, `Enter` toggles field editing, deadline accepts `h:mmam`, `h:mmpm`, or `HH:mm`
- tree rows are nested under a fixed day root and only leaf tasks appear on the main screen

### Desktop app (GUI, Linux)

```bash
DISPLAY=:0 ./gradlew :desktopApp:run
```

Package as `.deb`:

```bash
./gradlew :desktopApp:packageDeb
# output: desktopApp/build/compose/binaries/main/deb/
```

Windows `.msi` scaffolding (run on Windows):

```bash
./gradlew :desktopApp:packageMsi
```

### Android phone

```bash
./gradlew :androidApp:installDebug
```

The app connects to `http://10.0.2.2:8080` (Android emulator host loopback). Change the URL in `TodoApplication.kt` for a real device.

### Wear OS watch

```bash
./gradlew :wearApp:installDebug
```

Requires the phone app to be installed and paired. The watch syncs via the Wearable Data Layer — no separate server connection needed.

---

## Testing

All tests run on the JVM — **no emulator, no physical device required**.

### Run all tests

```bash
./gradlew :shared:desktopTest :server:test
```

### Native desktop visual check

This project now uses the real desktop app for visual verification instead of a separate browser target.

```bash
./scripts/e2e-desktop.sh
```

What it does:

- seeds `~/.todo/todo.db` with a fixed scenario
- launches the real `desktopApp`
- captures the main screen and editor screen with Linux-native screenshot tools
- saves the images to `artifacts/e2e/`

The seeded scenario is designed to verify the current editor rules visually:

- leaf tasks appear on the main screen instead of their parent task-folder
- only the nearest 4 tasks appear on the main screen
- editor rows stay bottom-up, so children render above their parent while sibling groups still sort by time

### What's covered

| Test class | What it proves |
|---|---|
| `RepositoryTest` | CRUD, tombstones, profile/settings persistence, sync cursor |
| `SyncEngineTest` | Push/pull with `MockEngine`, task/profile/settings merge |
| `PhoneSyncCoordinatorTest` | Server sync + watch push coordination, toggle handling, tombstone propagation |
| `WatchSyncTest` | Watch item receive, phone-push → watch-apply → watch-toggle → phone-handle round trip |
| `RankingSystemTest` | Weighted task points, rank movement, configurable target MMR |
| `SyncTest` (server) | REST endpoints: push/pull round trip, LWW on server, tombstones |
| `E2ESyncTest` (server) | In-process Ktor server + two shared clients; edit on A appears on B after sync |

---

## Gameplay Model

- Every task has an absolute daily deadline.
- The editor is a tree rooted at a fixed `Day` node.
- Users create `Task`, `Task Folder`, `Folder`, and `Rotating Folder`. Only a `Task Folder` can organize task children and split its budget across them.
- Folders inherit deadline, rarity, and vanished status from the closest ancestor unless they override it.
- If you create a task with a time that has already passed today, it schedules for tomorrow.
- Success, deadline failure, and manual skip normally move a task to the next day. An effectively vanished task instead disappears after its normal outcome score is applied.
- Only the 4 nearest tasks appear on the main screen.
- Only actionable leaf tasks appear on the main screen and on Wear OS.
- Each task has a rarity: `Common`, `Uncommon`, `Rare`, `Epic`, `Legend`, `Mythic`.
- Task points are split dynamically from a shared pool of `2000` based on active task rarity weights.
- Normal folders never take points directly; task-folders split their budget across descendant actionable leaf tasks.
- Rotating folders expose one user-ordered child slot at a time; inactive slots do not consume points or time out.
- Success, skip, or a missed deadline resolves the current occurrence. A rotating slot advances after its required task-folder leaves resolve.
- Completed rows are shown in the editor until their next due day; folders never receive a separate score.
- The rank target MMR defaults to `12000` and can be changed in settings.

## Debugging

To wipe local databases during development:

```bash
./scripts/nuke-db.sh
```

### How we test without emulators

The Android/GMS-specific code (`DataClient`, `MessageClient`, `WearableListenerService`) is isolated in thin delegation wrappers that contain **no business logic**. All logic lives in pure Kotlin classes:

```
WearDataPusher (interface)
    ├── AndroidWearDataPusher   ← real GMS impl (verified by compilation)
    └── FakeWearDataPusher      ← in-memory, used in tests

WatchCommandSender (interface)
    ├── WearMessageSender       ← real GMS impl (verified by compilation)
    └── FakeWatchCommandSender  ← in-memory, used in tests
```

The `PhoneSyncCoordinator`, `WatchDataReceiver`, and `WatchActionHandler` classes are 100% plain Kotlin and tested with these fakes on the JVM.

### Android instrumented tests (requires device/emulator)

```bash
./gradlew :androidApp:connectedDebugAndroidTest
```

---

## Sync protocol details

### Push (client → server)

`POST /sync/push` sends a batch of `TodoItem` objects. Server applies LWW: if the incoming `updatedAt` is greater than the stored value, the item is overwritten.

### Pull (server → client)

`GET /sync/pull?since=<cursor>` returns all items with `updatedAt > cursor`. The cursor is the server's clock at the time of the previous pull, stored in the local `SyncMeta` table.

### Deletes

Items are never removed from the DB. `deleted = true` acts as a tombstone. Tombstones propagate through push/pull and through the Wearable Data Layer push.

### Phone → Watch

After every `PhoneSyncCoordinator.syncAll()` or local change, `pushToWatch()` serialises `getAllItems()` (including tombstones) to JSON and writes it to the `/todo/items` DataItem. The watch's `WatchDataLayerService` receives the `DATA_CHANGED` event and calls `WatchDataReceiver.applyItems()`.

### Watch → Phone

When the user taps a task on the watch, `WatchActionHandler.toggleDone()`:
1. Updates the local SQLite DB immediately (snappy UI).
2. Sends `/todo/toggle/{id}` via `MessageClient` to the nearest connected phone node.

`PhoneWearListenerService.onMessageReceived()` receives the message and calls `PhoneSyncCoordinator.handleWatchToggle(id)`, which toggles the item and pushes the updated list back to the watch.

---

## iOS (future)

The `shared` module has no iOS source sets yet, but the KMP structure is ready. Add `iosMain` to `shared/build.gradle.kts`, add Ktor's Darwin engine, and use `NativeSQLiteDriver`. The Wearable Data Layer is Android-only; iOS would sync directly to the Ktor server.
