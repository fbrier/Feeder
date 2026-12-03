# Engineering

Feeder's own `AGENTS.md` rules all still apply. These are the conventions every change in this release follows on top of them.

- **One command checks everything:** `./gradlew ktlintCheck lintFdroidDebug testFdroidDebug compileFdroidDebugAndroidTestKotlin` (what CI runs on a pull request). Every change keeps it green. Run `./gradlew ktlintFormat` before committing. CI also runs the instrumented tests (`app/src/androidTest`, including the migration tests) on the `pixel2api30` Gradle-managed emulator on every pull request, as the `instrumented-test` check. Locally that is `./gradlew pixel2api30FdroidDebugAndroidTest`, which needs KVM.
- **Tests:** every behavior change comes with a JVM unit test under `app/src/test` that fails without it. Grouping, source-host extraction, profile filtering and ad stripping are pure functions with table-driven tests on real headlines, URLs and saved HTML.
- **Migrations:** every schema change adds `MIGRATION_N_N+1` in `AppDatabase.kt` and a migration test in `app/src/androidTest/.../db/room/`. No exceptions.
- **Hide, never delete:** filters, grouping and ignored sources change what lists show. They never delete feed items. Every rule can be undone.
- **No false groups:** when the grouping rule is unsure, it doesn't group. Tests include different-story headline pairs that look alike.
- **Offline:** no new network calls. Ad stripping and grouping run on data already on the phone.
- **Dependencies:** add one only when it removes real work. Say why in the pull request. No new DI framework: use Kodein.
- **Logging:** use `logDebug` with a `FEEDER_` `LOG_TAG`, as Feeder's `AGENTS.md` says.
- **Failures are never silent:** a failed save shows an error and keeps what I entered.
- **UI:** every new screen and control works at a 360 dp-wide phone screen, in light and dark themes, with content descriptions on icon buttons.
- **Commits:** Conventional Commits in the past tense (`feat: added wire-story grouping`).
- **Pull requests:** target `fbrier/Feeder` `master`. Never open one against `spacecowboy/Feeder`.
- **Small changes:** one outcome per pull request.
