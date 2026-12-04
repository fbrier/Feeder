# Architecture

Feeder's own `AGENTS.md` is the authority on the existing structure (layers, packages, DI, navigation, logging). This file records the commands the factory uses and what this release adds.

## Stack
- Kotlin, Jetpack Compose, Room (SQLite), Kodein DI, WorkManager, Gradle with the wrapper. JVM unit tests under `app/src/test`, instrumented tests under `app/src/androidTest`.
- Kept as is: it's the existing codebase. No new frameworks.
- Builds need JDK 17 or newer (CI uses 25) and the Android SDK (`ANDROID_HOME`).

## How it runs
- Install: nothing separate. Gradle downloads dependencies on the first build.
- Develop and start: `./gradlew installFdroidDebug` installs the debug build (`com.nononsenseapps.feeder.debug`) on the connected phone or emulator.
- Health: no server. The app is up when it opens on the device.
- Test everything: `./gradlew ktlintCheck testFdroidDebug compileFdroidDebugAndroidTestKotlin`. CI runs these same tasks on every pull request (`.github/workflows/ci_build.yml`), and also runs the instrumented tests on the `pixel2api30` Gradle-managed emulator (`./gradlew pixel2api30FdroidDebugAndroidTest`, the `instrumented-test` check).
- The bet's command: `scripts/stats.sh`

## Shape
- UI (Compose) -> ViewModels -> `Repository` -> Stores -> Room database `rssDatabase` and network clients, as in Feeder's `AGENTS.md`.
- Feed sync (`model/RssLocalSync.kt`) parses each feed and writes feed items. It already skips a repeated link within one feed (`duplicateStoryExists`).
- The existing blocklist hides items whose title, summary or link matches a glob pattern, and sets `block_time` on them.

## This release adds
- **Wire-story grouping (Phase 1):** after items are written during sync, a pure Kotlin function normalizes each headline (lowercase, no punctuation, trailing " - Source name" removed; a trailing tail counts as a source name only when the item's own snippet names it right after the headline, as Google News items do, and not when the snippet merely repeats the title with its dash, so a place or product at the end of a publisher's headline stays part of it) and links an item to an earlier item from a different feed with the same normalized headline published within 48 hours. A Google News item's description is Google's coverage list: links to the item's own article and to related ones. Sync stores the article ids it lists on the item (`coverage_article_ids`, compared without the query string), and two Google News items are also the same story when each lists the other's article and their headlines, without the source, stop words and possessive 's, share at least two words. That match counts within one feed too, and only direct matches link: two items that both list a third are not grouped through it. The lowest id is the primary. Feed items gain a nullable reference to their group's primary item (`primary_item_id`, set to null if the primary is deleted). The all-feeds and tag lists hide a duplicate whose primary they also show, and show the primary with a count of its duplicates, an accent-coloured "+N sources" badge by the feed name in every list style ("+N" in Super compact). Search hides a duplicate whose primary also matches the search, so a story found only through one copy still shows. Single-feed and saved lists show every copy, and the nav drawer's counts follow the same rule. The "Show each wire story once" setting (on by default) undoes grouping: turning it off ungroups every story and stops linking. Marking the primary read marks its duplicates read, whether one item or many are marked (mark above/below, mark all, read marks from sync), and a copy grouped under a story already read is saved as read. Nothing is deleted.
- **Daily counters (Phase 1):** a small table, `daily_counts`, of per-day counts (opened, collapsed, hidden, incoming) keyed by the phone's local date, updated by the Repository. Incoming is the items a sync created. Hidden and collapsed are those of them that the same sync blocklisted or grouped under a primary, counted once in `RssLocalSync` after block-marking and linking. Items hidden or grouped later (a new blocklist pattern, the 7-day grouping lookback) aren't counted, so collapsed + hidden never exceeds incoming. Opened is each time the user opens an article (`Repository.markAsOpened`): in a custom tab or the browser from the list or a notification, or in the reader. The reader counts once per reader screen however it was reached (list, notification, widget), in `ArticleViewModel`, so rotating or coming back to it isn't another open. Marking read from the menu or by swiping isn't an open.
- **`scripts/stats.sh` (Phase 1):** copies the debug build's database (with its WAL file) from the phone with `adb exec-out run-as com.nononsenseapps.feeder.debug`, into a temporary folder, and queries the counters with `sqlite3` (both ship with the Android SDK's platform-tools). It prints `date opened collapsed hidden incoming` for the last 14 days in the computer's time zone (zeros for days with no row) and a total line with the share of incoming articles collapsed or hidden and the number of days with an open.
- **Ignored sources (Phase 2):** a table, `ignored_sites`, of ignored site hosts, and each feed item's site (`source_host`): a lowercase host without "www.", taken from the publisher a Google News item names in `<source url="...">`, otherwise from its link. gofeed drops `<source>`, so `FeedParser` reads it with a second jsoup pass over feeds that contain one. A Google News item without one has no site, so it can't be ignored. Ignoring a site is one more reason an item is blocklisted: the blocklist's one "is blocked" rule (`BlocklistDao.IS_BLOCKED`) also matches items from ignored sites and sets `block_time`, so every list, count, search, the nav drawer, notifications and widgets hide them, and later syncs hide the site's new items as they arrive, counting each as `hidden` once. Hiding them when the site is ignored isn't counted, like items a new blocklist pattern hides. "Ignore politico.com" is in the list item's menu and the reader's menu, with a snackbar to undo it. Undoing removes the site and re-applies the rule to its items, so an item a blocklist pattern also matches stays hidden. When a wire story's primary is hidden (ignored or blocklisted), its lowest-id visible copy becomes the primary and the others, the old primary included, point at it, so the story shows once with only its visible copies counted; when every copy is hidden, the story is gone. Nothing is deleted.
- **Filter profiles (Phase 3):** a table of named profiles (topics as feed tags, hidden keywords, time window in days, hide read, sort order, an is-default flag). The feed list query takes the active profile's filters.
- **Ad stripping (Phase 4):** a pass over the article HTML before it's rendered that removes ad elements, ad iframes and sponsored boxes by a bundled list of selectors. No network access.

## Data
- Feeds have feed items. A feed item may point at its group's primary item. Daily counters, ignored sources and profiles stand alone. Feed tags are the topics.
- Every schema change bumps the Room version (45 as of Google News coverage lists) and adds a migration and a migration test.

## Boundaries
- No secrets or API keys: the optional OpenAI feature stays opt-in and untouched.
- Network only for fetching feeds and articles. If a feed is down, the others still sync.
- The repository is a fork: pull requests target `fbrier/Feeder` `master`, never `spacecowboy/Feeder`.

## Decisions deferred
- Fuzzy headline matching beyond exact normalized headlines. The Google News coverage-list rule is settled (issue 13): mutual listing plus two shared headline words, no chaining.
