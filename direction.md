# Direction

Feeder News is my fork of Feeder, the offline Android feed reader, shaped into a personal news reader. It shows each story once, from sources I trust, on topics I chose.

## It is
- An Android RSS/Atom/JSONFeed reader that runs entirely on the phone, built on Feeder.
- A reader for news feeds, including the RSS feeds Google News publishes per topic and per search.
- Collapsing of cross-source wire duplicates, one-tap ignoring of source sites, and named filter profiles with a default.
- A reader view without ads.

## It is not
- A Google News scraper or a client for a private Google API: RSS feeds only.
- An AI or cloud-ranked feed. Grouping and filtering run on the phone, from the articles' own text.
- A sync service: profiles, ignored sources and dedup stay on this device.
- An upstream contribution to spacecowboy/Feeder in this release, and never a reason to open a pull request there.
- A different app per flavor: F-Droid and Play stay the same apart from what already differs.
- An iOS, web or desktop app.

## Principles
- Hide, never delete: every filter can be undone and brings its articles back.
- A missed duplicate beats a wrong grouping: two different stories must never collapse into one.
- Offline first: nothing new depends on the network apart from fetching feeds and articles.

## Current release
See `PRD.md`.
