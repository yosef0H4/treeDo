# treeDo

treeDo is a deadline-driven routine and task app designed for people with ADHD.

Most to-do apps give you a long list and quietly leave overdue work there. treeDo takes a different approach: it shows only a few actionable tasks, turns deadlines into visible countdowns, and gives success, skipping, and missing a deadline real consequences through a ranked scoring system.

> treeDo is under active development. It is not currently distributed through an app store; developers can build it from this repository.

## Who treeDo is for

treeDo is aimed at people who:

- understand “2h left” more easily than “due at 5:00 PM”
- freeze when a task list becomes too large or vague
- need real urgency rather than gentle reminders
- enjoy the motivation of ranked games, progress bars, points, and visible stakes
- want to break large routines into small steps without inflating their score
- repeat daily, weekly, or monthly routines

It is intentionally opinionated. The main screen does not try to show everything at once, missed work is not silently ignored, and importance is chosen by the user rather than guessed from the task’s name.

## How it feels to use

1. Build your routines as a tree of folders and small actionable tasks.
2. Give each branch a deadline and a rarity based on how much it matters to you.
3. treeDo surfaces only the four closest actionable deadlines.
4. Complete, honestly skip, or miss each task.
5. Your result changes your MMR and rank, then the task moves to its next daily, weekly, or monthly occurrence.

The result is a small “what should I do now?” screen backed by a much richer routine structure.

## What makes it different

| Typical task or routine app | treeDo |
|---|---|
| Shows a large flat list | Shows only the four nearest actionable tasks |
| Displays a clock time | Displays a relative countdown such as `2h 18m left` |
| Leaves overdue work sitting silently | Resolves a missed deadline as a scored failure |
| Treats skipping as free or identical to failure | Honest skips cost half as much as timing out |
| Uses priority as a label | Uses rarity to divide a fixed point pool |
| Rewards creating many tiny tasks | Keeps the total pool fixed, so splitting work cannot create extra points |
| Keeps routines flat | Supports nested trees, inherited settings, task folders, and rotations |
| Uses streaks as the main motivation | Uses MMR, ranks, risk, reward, sound, and visual feedback |

## The task tree

The editor is organized around three permanent roots:

```text
Monthly
Weekly
Daily
```

Each root can contain a tree of folders and tasks. Children can inherit their parent’s deadline, rarity, reminder schedule, and vanished behavior, so a whole routine can be configured from one place.

For example:

```text
Daily
└── Morning routine · Epic · 10h left
    ├── Brush teeth
    ├── Take medication
    └── Pack bag
```

The “Morning routine” branch organizes the work, but only its leaf tasks are actionable and scored. On the main screen, treeDo reveals the next useful step instead of asking you to hold the whole routine in your head.

### Four building blocks

- **Task** — an actionable leaf. This is what can be completed, skipped, timed out, surfaced on the main screen, and scored.
- **Task Folder** — a larger piece of work broken into steps. Its point value is divided among its descendant tasks instead of multiplied by them.
- **Folder** — an organizational container for grouping independent branches without receiving points itself.
- **Rotating Folder** — exposes one user-ordered child slot at a time, then advances after the active work resolves. This works well for alternating workouts, cleaning zones, study topics, or meal plans.

You can enter a folder to focus on one part of the tree, expand and collapse branches, reorder rotation slots, move tasks, and use undo or redo while editing.

## Daily, weekly, and monthly routines

treeDo supports three recurrence rhythms:

- **Daily** tasks return on their next daily deadline.
- **Weekly** tasks can target a weekday.
- **Monthly** tasks can target a day of the month.

If a new task’s deadline has already passed for its current period, treeDo schedules the next valid occurrence instead of immediately failing it.

Weekly and monthly work can vanish after it resolves, keeping the editor focused until the next occurrence. Completed daily rows remain visible in the editor until their next day while staying out of the actionable main list.

The main screen has separate Daily, Weekly, and Monthly views. Only one view is shown at a time, selected from the thumb-friendly rail along the right edge.

## Deadlines instead of clock time

Every actionable task has a real `nextDueAt` deadline. The user-facing UI translates it into a changing countdown rather than presenting a bare time.

Countdown color communicates urgency:

- calm tasks stay visually quiet
- approaching tasks become more noticeable
- dangerous deadlines move toward warning and failure colors

When a deadline passes, the task receives a timeout failure and advances. This is deliberate: urgency is part of the mechanic, not a decorative notification.

## Rarity and point distribution

Rarity means **how much you care**, not how hard a task looks:

- Common
- Uncommon
- Rare
- Epic
- Legend
- Mythic

Common tasks are reminders and carry no scoring weight. Higher rarities claim a larger share of the available points.

### A fixed pool prevents score farming

treeDo starts with a fixed pool of **2,000 base points** across the active Daily, Weekly, and Monthly trees. It distributes that pool through the hierarchy according to rarity.

Imagine two active branches:

```text
Medication · Mythic
Laundry · Rare
```

Medication receives the larger share because the user said it matters more. If Laundry is later broken into “wash,” “dry,” and “fold,” those steps divide Laundry’s existing share. They do not manufacture three times as many points.

This produces three useful rules:

1. Creating extra subtasks does not increase the total reward.
2. Folder structure can reduce overwhelm without breaking scoring.
3. Rarity stays an honest statement of personal importance.

## Outcomes, MMR, and ranks

Every task occurrence ends in one of three outcomes:

- **Success** — earns MMR based on the task’s point value and the current rank.
- **Manual skip** — loses half of the normal failure amount. Being honest is still costly, but better than disappearing.
- **Timeout failure** — loses the full failure amount when the deadline passes unresolved.

Ranks progress through:

```text
Bronze → Silver → Gold → Platinum → Diamond → Master → Grand Master
```

The climb becomes less forgiving at higher ranks: success gains become smaller while failure losses become larger. The default promotion target is 12,000 MMR and can be changed in settings.

Completing work releases point-scaled particles into the rank meter. Promotions have a full-screen rank-up ceremony, stronger effects at higher tiers, and dedicated fanfare sounds. A performance mode disables nonessential animation and decoration on slower devices.

## Keeping the main screen small

The main screen is intentionally not a full task browser.

- It shows no more than four tasks.
- It searches the entire selected tree rather than showing one item per folder.
- It only shows actionable leaves.
- It orders them by the nearest deadline, using rarity to break ties.
- Swiping in one direction completes a task; swiping in the other honestly skips it.

The full tree remains available in the editor, but it does not compete for attention while the user is trying to act.

## Reminders, widget, and sound

### Configurable reminders

Tasks can notify you before their deadline using offsets such as “15m before” or “2h before.” Reminder settings can be inherited from a parent branch, overridden for one task, or disabled.

Android schedules reminders locally, so they do not depend on the sync server. Tapping a reminder opens treeDo. Deadline-result notifications can be disabled without disabling the underlying score penalty.

### Android home-screen widget

The widget shows current task and rank information without requiring the app to be open. It refreshes after task, profile, and settings changes.

### Sound effects

Completion, skipping, point arrivals, failures, reminders, and rank promotions have sound feedback. Sounds can be disabled, and the in-app volume control uses a perceptual curve so quiet settings remain genuinely useful.

## Editing without friction

- **Quick add** remembers the last destination, making repeated capture faster.
- **Inherited settings** let a child reuse its parent’s deadline, rarity, reminders, and vanished behavior.
- **Focused folder navigation** lets you enter a crowded branch without displaying the entire world tree.
- **Undo and redo** cover changes made during the current app session.
- **Emoji icons** make branches recognizable without adding explanatory text.
- **Bottom-anchored controls** and the right-side rail keep frequent actions near the thumb.

## Platforms

| Platform | Experience |
|---|---|
| Android | Full phone app, local reminders, notification navigation, sounds, and home-screen widget |
| Desktop | Full graphical app with the same task and editor behavior |
| Desktop terminal | Keyboard-driven interface aligned with the desktop GUI |
| Wear OS | Shows actionable leaf tasks and lets a paired watch report outcomes through the phone |
| WebAssembly | Browser build for the shared Compose interface |

Data is stored locally first. Android and desktop can synchronize through the included server. Wear OS communicates with the paired phone over the Wearable Data Layer rather than requiring its own server connection.

## Current project status

treeDo is being actively developed. Stored data and internal formats may change, and there are no compatibility guarantees yet.

The repository currently contains:

- the shared task, scheduling, scoring, sync, reminder, and UI logic
- Android, Wear OS, desktop GUI, desktop terminal, and browser targets
- a Ktor synchronization server
- automated model, repository, sync, and scoring tests
- native desktop screenshot checks for the real Compose UI

## For developers

### Project layout

```text
treeDo/
├── shared/        shared models, database, scheduling, ranking, sync, and Compose UI
├── androidApp/    Android entry point, widget, and phone integrations
├── wearApp/       Wear OS client and phone/watch messaging
├── desktopApp/    Compose Desktop GUI
├── desktopTui/    keyboard-driven Mosaic terminal client
├── webApp/        browser entry point
└── server/        Ktor synchronization server
```

### Requirements

- JDK 17 or newer
- Android SDK API 35 or newer for Android builds
- the included Gradle wrapper

Set `ANDROID_HOME`, or add `sdk.dir` to `local.properties`.

### Run the sync server

```bash
./gradlew :server:run
```

The development server listens on `http://localhost:8080`. Android emulator builds use `http://10.0.2.2:8080` to reach the host machine.

### Run the desktop GUI

```bash
DISPLAY=:0 ./gradlew :desktopApp:run
```

### Run the desktop terminal client

Mosaic requires a real terminal, so use the wrapper rather than `./gradlew run`:

```bash
./scripts/run-tui.sh
```

Useful keys:

- `↑`/`k` and `↓`/`j` move through rows
- `Enter` completes on the main screen or enters/edits in the tree
- `f` skips
- `a` adds a child
- `e` opens the editor or edits a row
- `x` expands or collapses
- `[`/`]` reorders rotation slots
- `m` switches between main and editor
- `g` opens settings
- `s` synchronizes

### Install development Android builds

```bash
./gradlew :androidApp:installDebug
./gradlew :wearApp:installDebug
```

The Wear OS app requires the phone app to be installed and paired.

### Targeted verification

Do not run a whole-project aggregate build in this repository. Use the smallest relevant task:

```bash
./gradlew :shared:desktopTest
./gradlew :desktopApp:compileKotlinDesktop
./gradlew :desktopTui:compileKotlin
./gradlew :androidApp:compileDebugKotlin
```

For native visual checks:

```bash
./scripts/e2e-desktop.sh
```

Screenshots are written to `artifacts/e2e/`.

### Sync model

- Android and desktop are offline-first and keep local SQLite databases.
- The Ktor server accepts push/pull synchronization requests.
- Conflicts use last-write-wins timestamps for this single-user app.
- Deletes are synchronized as tombstones rather than immediately removed records.
- The phone pushes task changes to Wear OS; the watch sends outcomes back to the phone.

## License

treeDo is available under the [PolyForm Noncommercial License 1.0.0](LICENSE). It may be used, changed, and redistributed for permitted noncommercial purposes. Commercial use is not granted by this license.
