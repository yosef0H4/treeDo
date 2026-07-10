This app is currently under development.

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
