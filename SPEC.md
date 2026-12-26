# lowindex — Locked Specification & Design System

## 1. Product Goal & Hard Constraints
`lowindex` is a 100% offline-first, text-only Android encyclopedia.

- **Zero AI:** No LLMs, no generative summaries, no cloud inference. Every summary is derived deterministically from Wikipedia lead paragraphs, parsed infoboxes, and section first-sentences.
- **Zero Backend:** No proprietary servers, no accounts, no analytics, no tracking, no paid APIs.
- **Text-Only:** All images, thumbnails, SVGs, audio/video embeds, and media boxes are stripped to keep the offline pack compact (~15–150 MB for full Vital Articles) and avoid image licensing/fair-use risk.
- **Commercial-Ready (CC BY-SA 4.0):**
  - Every article screen ends with: `Source: Wikipedia · Reformatted under CC BY-SA 4.0` + clickable link to the original `wiki_url`.
  - Settings / Saved screen includes a clear non-affiliation notice: content is sourced from Wikipedia under CC BY-SA 4.0; `lowindex` is not affiliated with or endorsed by the Wikimedia Foundation.
  - Every Wikipedia HTTP request sends a compliant `User-Agent` header:
    - Python pipeline: `lowindex-builder/1.0 (contact@lowindex.app)`
    - Android app fallback: `lowindex/1.0 (contact@lowindex.app)`

## 2. Design System — Swiss Editorial Minimalism (Option A: Swiss Ledger)
See [`references/DESIGN_REFERENCE.md`](./references/DESIGN_REFERENCE.md) and [`references/swiss-ledger-mockup.html`](./references/swiss-ledger-mockup.html) for the locked Option A layout and Android HCI rules, and [`references/ANDROID_CONVENTIONS.md`](./references/ANDROID_CONVENTIONS.md) for engineering conventions.
- **Dark Void (default):**
  - Background: `#0B0B0C`
  - Surface (flat hairline container / subtle shift): `#121214`
  - Ink (primary): `#ECEAE3`
  - Ink (secondary): `#9A978E`
  - Hairline divider (1px): `#232325`
  - Accent (vermilion dot/indicator only): `#D93829`
- **Archival Paper:**
  - Background: `#F7F6F2`
  - Surface: `#EFECE5`
  - Ink (primary): `#161614`
  - Ink (secondary): `#5C5A54`
  - Hairline divider (1px): `#DAD6CC`
  - Accent (vermilion dot/indicator only): `#D93829`
- **Rules:**
  - 1px hairline dividers (`1.dp` / `0.5.dp`) for structure.
  - Crisp typographic hierarchy with generous outer margins (`20.dp`–`24.dp`).
  - High WCAG AA contrast on both themes.
  - Optional editorial Serif / Sans body toggle + 4 text scale steps.
- **Strict Bans:**
  - Zero gradients.
  - Zero drop shadows or elevation shadows.
  - Zero glassmorphism or blurs.
  - Zero floating modals.
  - Zero card clutter.

## 3. Logo Specification
- Canvas: Dark Void (`#0B0B0C`) / Archival Paper (`#F7F6F2`) monochrome adaptive variant.
- Mark: Left column of 3 horizontal `#ECEAE3` bars; right column of 2 shorter `#ECEAE3` bars aligned to rows 1–2, and 1 `#D93829` vermilion circle aligned to row 3.

## 4. Database Schema
### `pack_core.db` (read-only core pack in `assets/`, copied to internal storage & versioned via `meta.pack_version`)
- `meta(key TEXT PRIMARY KEY, value TEXT NOT NULL)`
- `articles(id INTEGER PRIMARY KEY AUTOINCREMENT, slug TEXT UNIQUE NOT NULL, title TEXT NOT NULL, short_desc TEXT NOT NULL, category TEXT NOT NULL, wiki_url TEXT NOT NULL, lead_summary TEXT NOT NULL, infobox_json TEXT NOT NULL, outline_json TEXT NOT NULL, full_text_zlib BLOB NOT NULL, word_count INTEGER NOT NULL, updated_at TEXT NOT NULL)`
- `articles_fts` (FTS5 virtual table indexing `title`, `category`, `short_desc`, `lead_summary` with `content='articles', content_rowid='id'`)

### `user_data.db` (persistent local database, never wiped on core pack updates)
- `bookmarks(slug TEXT PRIMARY KEY, title TEXT NOT NULL, category TEXT NOT NULL, saved_at INTEGER NOT NULL)`
- `read_log(id INTEGER PRIMARY KEY AUTOINCREMENT, slug TEXT NOT NULL, title TEXT NOT NULL, category TEXT NOT NULL, read_at INTEGER NOT NULL)`
- `cached_articles(...)` (mirrors `articles` schema for offline Wikipedia fallback saves)

## 5. Android Targets
- Package / Application ID: `com.lowindex`
- `minSdk`: 26 (Android 8.0)
- `targetSdk`: 35 (Android 15)
- Stack: Kotlin + Jetpack Compose + SQLite (FTS5 with automatic fallback if OEM SQLite lacks FTS5) + `HttpURLConnection` for optional online fallback.
