# KMP Todo

A cross-platform to-do list app built with **Kotlin Multiplatform** and **Compose Multiplatform**. Runs on Android (phone), Wear OS (watch), and Desktop (Linux / Windows). All three clients share business logic through a common `shared` module and sync their data through a self-hosted **Ktor** backend.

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

Contains everything that runs on all platforms:

- `model/TodoItem.kt` — the domain model (`@Serializable`)
- `repository/TodoRepository.kt` — CRUD and sync-cursor helpers over SQLDelight
- `sync/SyncEngine.kt` — push pending items, pull from server cursor, merge LWW
- `sync/PhoneSyncCoordinator.kt` — wraps `SyncEngine` + pushes to watch after each sync
- `sync/WatchDataReceiver.kt` — applies items pushed by phone into the watch's local DB
- `sync/WatchActionHandler.kt` — handles watch user actions (toggle), sends command to phone
- `viewmodel/TodoListViewModel.kt` — `StateFlow<UiState>` consumed by all three UIs
- `wear/WearDataPusher.kt` — interface for phone→watch DataClient push
- `wear/WatchCommandSender.kt` — interface for watch→phone MessageClient send

Platform-specific source sets in `shared`:

| Source set | Content |
|---|---|
| `androidMain` | `AndroidSqliteDriver` wiring via Koin |
| `desktopMain` | `JdbcSqliteDriver` wiring via Koin |

### `server`

Ktor (Netty) + Exposed + H2 (dev) / Postgres (prod).

| Endpoint | Description |
|---|---|
| `POST /sync/push` | Upsert a batch of items; LWW on `updatedAt` |
| `GET /sync/pull?since=<ts>` | Return items changed after `since` timestamp |
| `GET /health` | Liveness check |

Run with H2 in-memory for local dev. Switch to Postgres by changing the JDBC URL in `Main.kt`.

### `androidApp`

- `MainActivity` — phone Compose UI (list, add, toggle, delete, sync button)
- `TodoApplication` — Koin setup; loads `phoneWearModule` which wires `AndroidWearDataPusher`
- `wear/AndroidWearDataPusher.kt` — real `DataClient.putDataItem` push to watch
- `wear/PhoneWearListenerService.kt` — `WearableListenerService` that receives toggle messages from watch; delegates to `PhoneSyncCoordinator.handleWatchToggle()`
- `SyncWorker.kt` — WorkManager periodic background sync

### `wearApp`

- `WearMainActivity` — Compose-for-Wear-OS UI (`ScalingLazyColumn` of tasks, tap to toggle)
- `WearApplication` — Koin setup; loads `wearModule` which wires `WearMessageSender`
- `wear/impl/WatchDataLayerService.kt` — `WearableListenerService` that receives DataItem pushes from phone; delegates to `WatchDataReceiver.applyItems()`
- `wear/impl/WearMessageSender.kt` — real `MessageClient.sendMessage` command sender

### `desktopTui`

The primary way to run the app on desktop — a keyboard-driven terminal UI built with [Mosaic](https://github.com/JakeWharton/mosaic) (Jetpack Compose rendered to a terminal instead of a window). Reuses `TodoListViewModel`/`TodoRepository`/Koin wiring from `shared` unchanged.

- `Main.kt` — entry point; wires Koin (`desktopModule` + `sharedModule`), enters/exits the terminal's alternate screen buffer (like `vim`/`nano`)
- `TodoTuiApp.kt` — the composable UI (list, selection highlight, colors, add/edit input)
- `onTodoKeyEvent.kt` — keyboard handling (arrows/vim keys to move, Enter/Space to toggle, `a`/`d`/`s`/`q`)

A plain JVM module using Gradle's `application` plugin, **not** Compose Desktop — Mosaic requires a real TTY and does not work via `./gradlew run` or an IDE run button (no pty is allocated). Build a distribution and run the generated script directly in a terminal emulator instead — see "Running" below.

### `desktopApp`

- Compose Desktop window with task list, add field, sync button
- `nativeDistributions` configured for `.deb` (Linux now), `.msi` (Windows scaffolding), `.dmg` (macOS scaffolding)
- Kept alongside `desktopTui` for debugging (visual state inspection) and for users who prefer a simple point-and-click GUI over a terminal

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

Keys: `↑`/`k` `↓`/`j` move · `Enter`/`Space` toggle done · `a` add · `d` delete · `s` sync · `q`/`Escape` quit.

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

### What's covered

| Test class | What it proves |
|---|---|
| `RepositoryTest` | CRUD, soft-delete tombstones, LWW upsert, sync cursor |
| `SyncEngineTest` | Push/pull with `MockEngine`, LWW conflict resolution |
| `PhoneSyncCoordinatorTest` | Server sync + watch push coordination, toggle handling, tombstone propagation |
| `WatchSyncTest` | Watch item receive, phone-push → watch-apply → watch-toggle → phone-handle round trip |
| `SyncTest` (server) | REST endpoints: push/pull round trip, LWW on server, tombstones |
| `E2ESyncTest` (server) | In-process Ktor server + two shared clients; edit on A appears on B after sync |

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
