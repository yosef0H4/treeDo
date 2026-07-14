This app is currently under development.

## Philosophy: why this app is shaped the way it is

This is a to-do app designed specifically for ADHD, not a generic task list with ADHD branding. Every core mechanic below exists to counter a specific, documented ADHD trait. When adding features, prefer changes that reinforce these mechanics over ones that dilute them (e.g. don't add a plain clock-time display, don't make failure silent/free, don't let the main screen show more than a handful of items).

- **Deadlines, not clock time.** ADHD involves a real deficit in time perception ("time blindness") — a clock time like "5pm" doesn't register, but "3h left" does. Every task has a `nextDueAt` deadline, always shown to the user as a relative countdown (`RecurringTaskScheduler.formatCountdown`), never as a bare clock time.
- **Deadline pressure is the motivator, not a nag.** ADHD attention is often dopamine/norepinephrine-driven and responds to real urgency, not gentle reminders. Missing a deadline is a real, scored failure (`TIMEOUT_FAIL`), not a passive notification.
- **Ranked-game scoring on purpose.** Points, rank tiers, and MMR-style gain/loss (`RankingSystem.kt`) are deliberately game-like, the same loop that makes ranked games compelling is used to make follow-through compelling. Manually skipping a task is honest, so it's penalized at half the rate of silently timing out — don't make skip free, and don't make it as costly as a real failure.
- **Rarity reflects how much you care, not difficulty.** A `COMMON` task carries zero scoring weight and effectively behaves like a reminder; higher rarities claim a bigger share of the fixed daily point pool. Let users express importance via rarity, don't infer importance from task content.
- **Small, single-item surfacing to avoid task paralysis.** ADHD executive function struggles with ambiguous, multi-step tasks held all at once. Any task with children is just an organizational "task folder" — only leaf tasks are actionable and scored, and the main screen shows only the 4 nearest-deadline leaf tasks across the whole tree (not one per folder). Keep this surface small; resist adding more visible items or reintroducing whole-folder views to the main screen.

See README.md's "Gameplay Model" section for the exact mechanical rules (point formulas, rank multipliers, etc.); treat it as the source of truth for numbers, and this section as the source of truth for why they exist.

## UI copy

Show, don't tell. Keep app copy sparse: prefer clear labels, selected states, color, and small contextual cues over explanatory paragraphs. Add words only when they prevent a real ambiguity.

Destructive changes are acceptable. Do not spend effort preserving backward compatibility or existing stored task data unless the user explicitly asks for it.

When making UI edits for desktop, update both `desktopApp` and `desktopTui` so their behavior stays aligned unless the user explicitly asks for a platform-specific difference.

## Jetpack Compose skill

For Compose UI work, use the shared Compose skill installed at `.agents/skills/compose-expert/`.

Before making Compose architecture, state, layout, performance, navigation, animation, accessibility, or multiplatform UI changes:

- follow `.agents/skills/compose-expert/SKILL.md`
- consult the matching files under `.agents/skills/compose-expert/references/`
- check the source-backed references under `.agents/skills/compose-expert/references/source-code/` when an API detail or behavior is unclear

Keep this as the single source of truth for Compose guidance. The generic/open-standard path is canonical. Claude uses the same skill through `.claude/skills/compose-expert`, which links back to `.agents/skills/compose-expert`.

## Custom-drawn Compose UI (connector lines, custom indicators, etc.)

Before writing or debugging any hand-drawn Compose geometry (tree/connector lines,
custom indicators, anything beyond stock components), consult
`.agents/skills/compose-custom-ui/SKILL.md` (linked at `.claude/skills/compose-custom-ui`).
It documents specific, previously-hit failure modes in this codebase — modifier-order bugs
that silently absorb padding, decoration modifiers that accidentally participate in layout,
and stale `onGloballyPositioned` state — plus the debugging method that resolved them.

## Thumb-reachability rule of thumb

This is a mobile-first, thumb-first UI: everything important should be reachable one-handed, near where a thumb naturally rests while holding the phone. That is why the task tree and its per-row actions (check, skip, add, edit) anchor toward the bottom of the screen instead of the top, and why the main navigation/mode rail runs down the right edge rather than across the top. Low-frequency, low-stakes controls (settings, refresh, top-level chrome) are the ones allowed to sit up top or in corners, since reaching them occasionally is fine.

When adding or repositioning UI elements, default to keeping frequently-used controls and the primary content (the task tree) low on the screen and along the right edge, and push secondary/rarely-used elements away from that zone. Apply this to both `desktopApp` and `desktopTui` per the shared-behavior rule above.

## Build safety

Never ignore compiler warnings. Treat every warning emitted by a build, compile, test, or install command as work to fix before handoff; do not suppress warnings unless the user explicitly approves the suppression and its reason is documented.

Never run a full `./gradlew build` or other whole-project aggregate build/lint task in this repo. It has crashed the machine before from resource pressure.

Never run multiple Gradle tasks in parallel in this repo. Only run one Gradle invocation at a time.

After any resource-related freeze or heavy slowdown, prefer scoped Gradle commands with `--no-daemon` for verification to avoid leaving multiple hot Gradle/Kotlin processes around.

Always scope Gradle invocations to the smallest task set needed, for example:

- `./gradlew :desktopTui:compileKotlin`
- `./gradlew :desktopApp:compileKotlinDesktop`
- `./gradlew :shared:compileKotlinDesktop`
- `./gradlew :androidApp:compileDebugKotlin`

If a broader build is genuinely needed, ask first or have the user run it.

## Native E2E UI checks

Use the real desktop app as the fast UI test host for Android/Desktop behavior checks.

Recommended verification flow:

1. Run targeted compile/tests first:
   - `./gradlew :shared:desktopTest`
   - `./gradlew :desktopApp:compileKotlinDesktop`
   - `./gradlew :androidApp:compileDebugKotlin`
   - `./gradlew :desktopTui:compileKotlin`
2. Run the native desktop visual check:
   - `./scripts/e2e-desktop.sh`
3. Review the generated screenshots in `artifacts/e2e/`:
   - `desktop-main.png`
   - `desktop-editor.png`
   - `desktop-editor-bottom.png`

What this E2E flow does:

- seeds an isolated desktop test database
- launches the real desktop app
- captures screenshots with Linux-native tooling
- verifies the current UI shape visually, including editor tree layout

Use this flow when checking things like:

- bottom-anchored editor behavior
- day root placement and expand/collapse behavior
- leaf-only main screen behavior
- settings/hints visibility
- regressions after shared Android/Desktop UI changes
