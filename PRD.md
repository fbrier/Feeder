# Feeder News: one copy of every story, none of the noise

> **Release:** next release of fbrier/Feeder · **Kind:** Android app · **Owner:** alaric-brier

## Problem

I read Technology, Science and Health news every day on my Android phone. The same wire story arrives from several sites, so I skim it five times. On some days most of a topic is about one thing I don't care about (a game like GTA, or another outbreak story). Some sites are clickbait, poorly written or paywalled, and they keep turning up. Google News on Android, which I use today, gives me no way to collapse the repeats or keep those sources out for good.

## Evidence

- I skim the same wire stories across several sites every day (my own observation).
- Sometimes about 90% of the Technology articles are about one game, GTA (my own observation).
- Assumption: at least 20% of the articles in my topic feeds are wire duplicates or noise I'd hide. Validate with the counts `scripts/stats.sh` prints in the first week.
- Assumption: Google News publishes RSS feeds per topic and per search that Feeder can subscribe to. Validate in Phase 1 by subscribing to the Technology topic feed.

## Why build it, and why now

Google News decides what I see, and it lets me do almost none of the shaping I want. Feeder already runs on my phone, works offline, keeps read state, sorts by date and has a keyword blocklist. Adding the missing pieces (collapsing wire duplicates, ignoring sources, named filters) is a release, not a new app. I already forked it, so the work can start now.

## Users and the job

- **Primary user:** me, reading news on an Android phone a few times a day.
- **Job:** When I open my news, I want to see each story once, from sources I trust, on the topics I chose, so I can catch up in minutes instead of skimming repeats.
- **Not for:** people who want an algorithmic feed, a cloud account or cross-device sync.

## The bet

- **Hypothesis:** If Feeder collapses wire duplicates and hides the topics and sources I filter out, I'll read my news in Feeder instead of Google News, because the list will be short and new to me.
- **Signal:** the number of days I open at least one article in Feeder, and the share of incoming articles that are collapsed or hidden.
- **Command:** `scripts/stats.sh` prints one line per day for the last 14 days: `date opened collapsed hidden incoming`, then a total line with the share of incoming articles collapsed or hidden. Phase 1 builds this command.
- **Threshold:** articles opened on at least 12 of 14 days, and at least 20% of incoming articles collapsed or hidden.
- **Window:** the 14 days after I install the release on my phone.
- **Wrong if:** I'm back in Google News by the second week, or under 5% of incoming articles are collapsed or hidden (then the noise wasn't really the problem).

## Outcome

- A wire story carried by several of my feeds shows once, with how many other sources carried it.
- One tap on an article ignores its source site for good, and I can undo that from a list.
- Named filter profiles (topics, hidden keywords, a time window such as the last week, hide read) persist, and one of them is the default.
- Articles open without ads.

## Invariants

- Everything stays on the phone. No account, no backend, no cloud service; the only network use is fetching feeds and articles.
- Nothing is deleted to filter it. Collapsed, hidden and ignored articles can be brought back by undoing the rule.
- Every database schema change ships with a migration and a migration test (Feeder's hard rule).
- The F-Droid and Play flavors stay the same apart from what already differs.
- Works with no API keys set.

## Acceptance

- [ ] Subscribed to three feeds that carry the same AP story, the list shows that story once with "+2 sources".
- [ ] Tapping "Ignore this source" on an article from a site hides every article from that site, and removing the site from the ignored list brings them back.
- [ ] With the "Science, last 7 days, hide read" profile as the default, opening the app shows only unread Science articles from the past 7 days, newest first.
- [ ] An article from a site with ads opens in the reader with no ad blocks.
- [ ] `scripts/stats.sh` prints the last 14 days of counts.

## Phases

Phases go to the factory one at a time, each sliced into a few work items. Each phase leaves the app working.

### Phase 1: one copy of each wire story

- **Proves:** cross-source wire duplicates can be recognized reliably, and the bet's numbers can be read.
- **Outcome:** after a sync, a story carried by several feeds shows once in the list with a "+N sources" marker; reading it marks its duplicates read.
- **Acceptance:**
  - [ ] Given two feeds whose items have the same headline apart from case, punctuation and a trailing " - Source name", published within 48 hours of each other, the list shows one item with "+1 source", and it still does after the app restarts.
  - [ ] Opening that item marks its duplicates read too.
  - [ ] Headlines of different stories are never grouped. A unit test covers at least 10 real headline pairs, both same-story and different-story.
  - [ ] `scripts/stats.sh` exists and prints `date opened collapsed hidden incoming` for the last 14 days from the connected phone, even if every number is zero.
  - [ ] `./gradlew ktlintCheck testFdroidDebug compileFdroidDebugAndroidTestKotlin` runs every check, and CI runs it on every pull request.
- **Before Phase 2 is filed:** Phase 1 is merged, CI is green, and the debug build installed on the phone shows at least one "+N sources" story from real feeds.

### Phase 2: ignore a source with one tap

- **Proves:** a bad site can be removed from my news in one action, and the removal can be undone.
- **Outcome:** an article's menu has "Ignore this source"; every article from that site disappears, including Google News items that only point at that site; Settings lists ignored sites, and removing one restores its articles.
- **Acceptance:**
  - [ ] "Ignore this source" on an article hides every current and future article from that site, across all feeds.
  - [ ] For a Google News item, the ignored site is the publisher the item names, not news.google.com.
  - [ ] Removing a site from the ignored list in Settings brings its articles back.
  - [ ] Ignored articles count as `hidden` in `scripts/stats.sh`.
- **Before Phase 3 is filed:** Phase 2 is merged and ignoring a real site on the phone removes its articles from the list.

### Phase 3: named filter profiles

- **Proves:** I can switch between saved views of my news without re-entering filters.
- **Outcome:** I can create, name, edit and delete profiles. Each has topics (feed tags), hidden keywords, a time window (for example the last 7 days), hide read on or off, and newest or oldest first. One profile is the default, the app opens on it, and the profiles survive a restart.
- **Acceptance:**
  - [ ] A profile with topics Technology and Science and hidden keyword "GTA" shows only those topics' articles and no article whose title or summary mentions GTA.
  - [ ] A profile with a 7-day window shows no article older than 7 days.
  - [ ] Marking a profile as the default makes the app open on it after a restart.
  - [ ] Articles a profile hides count as `hidden` in `scripts/stats.sh`.
- **Before Phase 4 is filed:** Phase 3 is merged and two profiles on the phone show different lists.

### Phase 4: articles without ads

- **Proves:** reading an article in Feeder is cleaner than on the site.
- **Outcome:** articles open in the reader with ad blocks, ad iframes and sponsored-content boxes removed.
- **Acceptance:**
  - [ ] Three saved article pages with known ad blocks render in the reader with none of those blocks, and the article text is intact (unit test on the saved pages).
  - [ ] Stripping ads makes no network request of its own.
- **Before release:** Phase 4 is merged and the release acceptance lines above all pass on the phone.

## Non-goals

- Scraping Google News or using a private Google API: only the RSS feeds it publishes.
- AI or cloud-based dedup or ranking. Grouping runs on the phone, from the articles' own text.
- Syncing profiles, ignored sources or dedup across devices.
- Contributing these changes back to spacecowboy/Feeder in this release.
- Making the Play flavor differ from the F-Droid flavor.
- An iOS, web or desktop version.

## Open questions

- [ ] Confirm: a story counts as a duplicate when its headline matches after removing case, punctuation and the trailing " - Source name", within 48 hours. Settle by looking at the Phase 1 test pairs and a week of real groups.
- [ ] Confirm: ignored sources apply in every profile (a bad site is bad everywhere), not per profile.
- [ ] Confirm: the release is used as the F-Droid debug build on my phone, so `scripts/stats.sh` can read the app's data over `adb`. If you want a release build instead, the stats need an export the app writes.
- [x] Does Feeder already read the publisher that Google News names in each item? No: its feed parser (gofeed) drops the `<source>` element. Phase 2 reads it with a second pass over the feed (jsoup) and stores each item's site.
- [x] Should the instrumented migration tests also run in CI on an emulator? Yes: the `instrumented-test` CI job runs the whole androidTest suite on the `pixel2api30` managed emulator on every pull request, in about 4 to 6 minutes.
