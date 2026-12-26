# lowindex

offline-first, text-only android encyclopedia. reads real wikipedia articles locally from a compressed sqlite fts5 database — zero ai, zero backend, zero accounts, zero images.

![lowindex preview](docs/preview.png)

download signed apk: [v1.0.0 release](https://github.com/ziankyle-mi/lowindex/releases/tag/v1.0.0)

## what it does

- bundles 1,012 wikipedia vital articles (level 3 + custom topics) in a single `21.5 MB` read-only sqlite fts5 pack (`pack_core.db`)
- keeps user data separate in `user_data.db` (bookmarks, reading history, and cached niche articles) so core pack updates never wipe your saves
- falls back to wikipedia's public api on demand when a niche topic isn't in `pack_core.db`, cleans the html locally in kotlin, and saves it offline permanently (fails gracefully in airplane mode)
- opens in brief view by default — title, short description, 1px-ruled infobox, lead summary, and collapsible section outlines — and decompresses full zlib text on demand with an inline section jump menu
- uses a quiet swiss ledger interface (`#0b0b0c` dark void and `#f7f6f2` archival paper) with bundled `inter` + `jetbrains mono` + optional serif reading body, 4 reading scales, native hardware haptics, 48dp touch targets, and zero cards, shadows, or gradients
- includes cc by-sa 4.0 attribution and original wikipedia links on every article plus the wikimedia non-affiliation notice in settings

## stack

kotlin · jetpack compose · sqlite fts5 · zlib · python (`beautifulsoup4`, `requests`)

## build

```bash
cd android

# unit tests + lint + debug apk
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug

# minified release apk (~23 MB including the 1,012-article database)
# set LOWINDEX_KEYSTORE_PATH, LOWINDEX_KEYSTORE_PASS, LOWINDEX_KEY_ALIAS, LOWINDEX_KEY_PASS to sign
./gradlew :app:assembleRelease
```

## rebuild `pack_core.db`

```bash
cd pipeline
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt

# quick 20-topic test build
python build_pack.py --test

# full vital articles level 3 (~1,000 topics) or level 4 (~10,000 topics)
python fetch_titles.py --level 3
python build_pack.py --version 1.0.1 --workers 6
cp out/pack_core.db ../android/app/src/main/assets/pack_core.db
```

## license

app source code is [mit licensed](LICENSE). bundled encyclopedia articles are sourced from wikipedia under [cc by-sa 4.0](https://creativecommons.org/licenses/by-sa/4.0/). `lowindex` is not affiliated with or endorsed by the wikimedia foundation.
