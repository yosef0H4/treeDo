# CLAUDE.md

## Build safety

Never run a full `./gradlew build` (or other whole-project build/lint aggregate task) in this repo — it has crashed the user's laptop before, likely from resource exhaustion (JVM heap, CPU, or memory pressure combined with `org.gradle.jvmargs=-Xmx4g`).

Instead, scope Gradle invocations to the specific module/task needed, e.g.:
- `./gradlew :desktopTui:compileKotlin`
- `./gradlew :desktopApp:compileKotlinDesktop`
- `./gradlew :shared:compileKotlinDesktop`

If a broader build is genuinely necessary, ask the user first and let them run it themselves, or run it in the background and monitor rather than blocking.
