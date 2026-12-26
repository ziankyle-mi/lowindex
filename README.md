# lowindex

Offline-first, text-only Android encyclopedia. Reads real Wikipedia articles locally from a compressed SQLite FTS5 database — zero AI, zero backend, zero accounts, zero images.

## What it does

- **1,012 Vital Articles bundled offline:** `pack_core.db` (`21.46 MB`) ships inside `assets/` with FTS5 full-text search, short descriptions, 1px-ruled infoboxes, collapsible section outlines, and zlib-compressed full text.
- **Dual SQLite architecture:** `pack_core.db` stays read-only so pack updates never touch `user_data.db` (bookmarks, reading history, and articles you cache later).
- **Grow-as-you-search fallback:** If a niche topic isn't in `pack_core.db`, fetch it once directly from Wikipedia's public API, clean it locally in Kotlin, and keep it offline in `user_data.db`. Fails cleanly in Airplane Mode.
- **Swiss Ledger UI:** Dark Void (`#0B0B0C`) and Archival Paper (`#F7F6F2`) themes, 1px hairline rules, `Inter` + `JetBrains Mono` + optional Serif reading body, 4 reading scales, native hardware haptics, and zero cards/shadows/gradients.
- **CC BY-SA 4.0 compliant:** Every article ends with attribution and a link to the original Wikipedia page; Settings carries the Wikimedia Foundation non-affiliation notice.

## Repository layout

- `SPEC.md` — Locked product rules, palette tokens, and dual-DB schema.
- `pipeline/` — Python pack compiler (`fetch_titles.py`, `build_pack.py`, `custom_topics.txt`).
- `android/` — Kotlin + Jetpack Compose Android app (`minSdk 26`, `targetSdk 35`).

## Build the Android app

```bash
cd android
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

For an R8-minified release APK (`~23 MB` including the 1,012-article database):

```bash
cd android
./gradlew :app:assembleRelease
```

## Rebuild `pack_core.db`

```bash
cd pipeline
python3 -m venv .venv && source .venv/bin/activate
pip install -r requirements.txt

# Quick 20-topic test build
python build_pack.py --test

# Full Vital Articles Level 3 (~1,000 topics) or Level 4 (~10,000 topics)
python fetch_titles.py --level 3
python build_pack.py --version 1.0.1 --workers 6
cp out/pack_core.db ../android/app/src/main/assets/pack_core.db
```

Bumping `--version` automatically refreshes `pack_core.db` on installed devices without touching `user_data.db`.

## License & Attribution

Encyclopedia articles are sourced from Wikipedia and reformatted under [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). `lowindex` is not affiliated with or endorsed by the Wikimedia Foundation.
