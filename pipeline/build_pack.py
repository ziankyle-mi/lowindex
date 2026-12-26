#!/usr/bin/env python3
"""Compile cleaned, image-free Wikipedia articles into pack_core.db.

Deterministic extraction only (Zero AI):
  - Wikipedia short description (or deterministic lead first-sentence) -> short_desc
  - Lead paragraphs -> lead_summary
  - Infobox rows -> infobox_json
  - Section headings + first sentence -> outline_json
  - Cleaned full text sections -> full_text_zlib (DEFLATE / zlib level 9)
  - FTS5 index on (title, category, short_desc, lead_summary)

Every Wikipedia request sends the compliant User-Agent header:
  lowindex-builder/1.0 (contact@lowindex.app)
"""

from __future__ import annotations

import argparse
from concurrent.futures import ThreadPoolExecutor, as_completed
import json
import re
import sqlite3
import threading
import time
import zlib
from datetime import datetime, timezone
from pathlib import Path
from typing import Dict, List, Optional, Tuple
from urllib.parse import quote

import requests
from bs4 import BeautifulSoup, Tag

API_URL = "https://en.wikipedia.org/w/api.php"
REST_HTML_URL = "https://en.wikipedia.org/api/rest_v1/page/html/"
USER_AGENT = "lowindex-builder/1.0 (contact@lowindex.app)"
OUT_DIR = Path(__file__).parent / "out"

SKIP_SECTIONS = {
    "see also",
    "references",
    "notes",
    "further reading",
    "external links",
    "bibliography",
    "sources",
    "citations",
    "explanatory notes",
    "gallery",
    "works cited",
    "footnotes",
}

WHITESPACE_RE = re.compile(r"\s+")
CITATION_RE = re.compile(r"\[\s*(?:\d+|[a-z]|citation needed|note \d+)\s*\]", re.I)
EDIT_LINK_RE = re.compile(r"\[\s*edit\s*\]", re.I)
SENTENCE_SPLIT_RE = re.compile(r"(?<=[.!?])\s+(?=[A-Z0-9\"'(])")


def make_session() -> requests.Session:
    session = requests.Session()
    session.headers.update({"User-Agent": USER_AGENT, "Accept": "application/json"})
    return session


PUNCT_SPACE_RE = re.compile(r"\s+([,.;:!?])")
OPEN_PAREN_RE = re.compile(r"([(\[{])\s+")
CLOSE_PAREN_RE = re.compile(r"\s+([)\]}])")
ISO_DUP_DATE_RE = re.compile(r"\s*\(\s*\d{4}-\d{2}-\d{2}\s*\)")


def clean_text(raw: str) -> str:
    text = CITATION_RE.sub("", raw)
    text = EDIT_LINK_RE.sub("", text)
    text = text.replace("\u00a0", " ").replace("\u200b", "")
    text = WHITESPACE_RE.sub(" ", text).strip()
    text = ISO_DUP_DATE_RE.sub("", text)
    text = PUNCT_SPACE_RE.sub(r"\1", text)
    text = OPEN_PAREN_RE.sub(r"\1", text)
    text = CLOSE_PAREN_RE.sub(r"\1", text)
    text = WHITESPACE_RE.sub(" ", text).strip()
    return text


def first_sentence(text: str, max_len: int = 240) -> str:
    cleaned = clean_text(text)
    if not cleaned:
        return ""
    parts = SENTENCE_SPLIT_RE.split(cleaned)
    sentence = parts[0] if parts else cleaned
    if len(sentence) > max_len:
        cut = sentence.rfind(" ", 0, max_len - 1)
        return (sentence[:cut] if cut > 40 else sentence[: max_len - 1]).rstrip(" ,;:") + "…"
    return sentence


def slugify(title: str) -> str:
    return title.strip().replace(" ", "_")


def infer_category(title: str, lead: str, fallback: str = "General") -> str:
    if fallback and fallback != "General":
        return fallback
    blob = f"{title} {lead}".lower()
    rules = [
        ("Science", ("physics", "physicist", "relativity", "quantum", "gravity", "black hole", "solar system", "planet", "chemistry", "chemical element", "atom")),
        ("Mathematics", ("theorem", "mathematics", "mathematician", "algebra", "calculus", "prime number")),
        ("Biology", ("species", "dna", "natural selection", "biological evolution", "vaccine", "antibiotic", "photosynthesis", "biology", "organism", "genetics")),
        ("Technology", ("computer", "internet", "software", "operating system", "steam engine", "semiconductor", "algorithm", "information theory", "printing press")),
        ("Geography", ("mountain", "ocean", "river", "continent", "country", "tectonic", "climate change")),
        ("History", ("world war", "empire", "century", "revolution", "renaissance", "ancient greece", "medieval", "treaty")),
        ("Philosophy", ("philosophy", "stoicism", "ethics", "metaphysics", "epistemology")),
        ("Arts", ("typography", "minimalism", "painting", "music", "architecture", "literature", "sculpture", "novel", "board game")),
        ("People", ("born", "polymath", "inventor", "scientist", "artist")),
    ]
    for category, keywords in rules:
        if any(re.search(rf"\b{re.escape(k)}\b", blob) for k in keywords):
            return category
    return "General"


def strip_noise(soup: BeautifulSoup) -> None:
    selectors = [
        "script",
        "style",
        "noscript",
        "figure",
        "img",
        "svg",
        "audio",
        "video",
        "picture",
        "sup.reference",
        "sup.noprint",
        "sup.Inline-Template",
        "span.mw-editsection",
        "div.reflist",
        "ol.references",
        "div.navbox",
        "div.navbox-styles",
        "table.navbox",
        "table.vertical-navbox",
        "table.sidebar",
        "table.metadata",
        "table.ambox",
        "table.mbox-small",
        "div.hatnote",
        "div.shortdescription",
        "div.toc",
        "div.mw-references-wrap",
        "div.thumb",
        "div.gallery",
        "div.sistersitebox",
        "div.portal",
        "div.noprint",
        "span.Z3988",
        ".mw-empty-elt",
        ".reference",
    ]
    for sel in selectors:
        for el in soup.select(sel):
            el.decompose()


def extract_short_desc(soup: BeautifulSoup) -> str:
    el = soup.select_one("div.shortdescription")
    if not el:
        return ""
    desc = clean_text(el.get_text(" ", strip=True))
    if not desc or desc.lower() in ("none", "n/a"):
        return ""
    if len(desc) > 160:
        cut = desc.rfind(" ", 0, 159)
        desc = (desc[:cut] if cut > 40 else desc[:159]).rstrip(" ,;:") + "…"
    return desc


def extract_infobox(soup: BeautifulSoup) -> List[Dict[str, str]]:
    rows: List[Dict[str, str]] = []
    infobox = soup.select_one("table.infobox")
    if not infobox:
        return rows

    for tr in infobox.select("tr"):
        th = tr.find("th", recursive=False)
        td = tr.find("td", recursive=False)
        if not th or not td:
            continue
        label = clean_text(th.get_text(" ", strip=True))
        value = clean_text(td.get_text(" ", strip=True))
        if not label or not value:
            continue
        if len(label) > 48 or len(value) > 220:
            continue
        if label.lower() in ("signature", "website", "preceded by", "succeeded by", "monarch", "vice president", "deputy"):
            continue
        if any(r["label"].lower() == label.lower() for r in rows):
            continue
        rows.append({"label": label, "value": value})
        if len(rows) >= 10:
            break

    infobox.decompose()
    return rows


def parse_article_html(html: str, title: str, fallback_category: str = "General") -> Optional[Dict]:
    soup = BeautifulSoup(html, "html.parser")
    root = soup.select_one("div.mw-parser-output") or soup.body or soup

    short_desc = extract_short_desc(root)
    strip_noise(root)
    infobox = extract_infobox(root)

    lead_paragraphs: List[str] = []
    sections: List[Dict[str, object]] = []
    current_heading: Optional[str] = None
    current_level: int = 2
    current_paras: List[str] = []
    skip_current = False

    def flush_section() -> None:
        nonlocal current_heading, current_paras
        if current_heading and current_paras and not skip_current:
            body = "\n\n".join(current_paras)
            sections.append(
                {
                    "heading": current_heading,
                    "body": body,
                    "level": current_level,
                }
            )
        current_paras = []

    def walk(container: Tag) -> None:
        nonlocal current_heading, current_level, skip_current
        for child in container.children:
            if not isinstance(child, Tag):
                continue

            # Parsoid REST HTML nests content inside <section> tags
            if child.name == "section":
                walk(child)
                continue

            # MediaWiki wraps h2/h3 in <div class="mw-heading mw-heading2">
            heading_tag: Optional[Tag] = None
            if child.name in ("h2", "h3"):
                heading_tag = child
            elif child.name == "div" and "mw-heading" in (child.get("class") or []):
                heading_tag = child.find(["h2", "h3"])

            if heading_tag is not None:
                flush_section()
                heading_text = clean_text(heading_tag.get_text(" ", strip=True))
                if heading_text.lower() in SKIP_SECTIONS:
                    skip_current = True
                    current_heading = None
                else:
                    skip_current = False
                    current_heading = heading_text
                    current_level = 2 if heading_tag.name == "h2" else 3
                continue

            if skip_current:
                continue

            if child.name == "p":
                txt = clean_text(child.get_text(" ", strip=True))
                if len(txt) < 30:
                    continue
                if current_heading is None:
                    lead_paragraphs.append(txt)
                else:
                    current_paras.append(txt)
            elif child.name in ("ul", "ol") and current_heading is not None:
                bullets = []
                for li in child.find_all("li", recursive=False):
                    b = clean_text(li.get_text(" ", strip=True))
                    if b and len(b) < 260:
                        bullets.append(f"• {b}")
                    if len(bullets) >= 12:
                        break
                if bullets:
                    current_paras.append("\n".join(bullets))

    walk(root)
    flush_section()

    if not lead_paragraphs:
        return None

    lead_summary = "\n\n".join(lead_paragraphs[:2])
    if not short_desc:
        short_desc = first_sentence(lead_paragraphs[0], max_len=140)
    outline = []
    for sec in sections:
        if sec["level"] == 2:
            outline.append(
                {
                    "heading": sec["heading"],
                    "first_sentence": first_sentence(str(sec["body"])),
                    "level": 2,
                }
            )
            if len(outline) >= 16:
                break

    full_sections = [{"heading": "Overview", "body": "\n\n".join(lead_paragraphs), "level": 2}] + sections
    word_count = sum(len(str(s["body"]).split()) for s in full_sections)
    compressed_body = zlib.compress(
        json.dumps(full_sections, ensure_ascii=False, separators=(",", ":")).encode("utf-8"),
        level=9,
    )

    slug = slugify(title)
    wiki_url = f"https://en.wikipedia.org/wiki/{slug}"
    category = infer_category(title, lead_summary, fallback_category)

    return {
        "slug": slug,
        "title": title,
        "short_desc": short_desc,
        "category": category,
        "wiki_url": wiki_url,
        "lead_summary": lead_summary,
        "infobox_json": json.dumps(infobox, ensure_ascii=False, separators=(",", ":")),
        "outline_json": json.dumps(outline, ensure_ascii=False, separators=(",", ":")),
        "full_text_zlib": compressed_body,
        "word_count": word_count,
        "updated_at": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
    }


def fetch_article(session: requests.Session, title: str) -> Tuple[Optional[str], Optional[str]]:
    # Primary: Wikimedia CDN-cached Parsoid REST HTML (fast & gentle on Wikipedia)
    slug = quote(title.strip().replace(" ", "_"), safe="")
    rest_url = f"{REST_HTML_URL}{slug}"
    for attempt in range(3):
        resp = session.get(rest_url, headers={"Accept": "text/html; charset=utf-8"}, timeout=20, allow_redirects=True)
        if resp.status_code == 200 and resp.text:
            m = re.search(r"<title>(.*?)</title>", resp.text, re.I | re.S)
            canonical = clean_text(m.group(1)) if m else title
            return (canonical or title), resp.text
        if resp.status_code in (429, 502, 503, 504):
            time.sleep(1.5 * (attempt + 1))
            continue
        break

    # Fallback: MediaWiki action=parse API
    params = {
        "action": "parse",
        "page": title,
        "prop": "text|displaytitle",
        "format": "json",
        "formatversion": "2",
        "redirects": "1",
        "disableeditsection": "1",
        "disabletoc": "1",
    }
    for attempt in range(3):
        resp = session.get(API_URL, params=params, timeout=25)
        if resp.status_code in (429, 502, 503, 504):
            time.sleep(1.5 * (attempt + 1))
            continue
        resp.raise_for_status()
        data = resp.json()
        if "error" in data:
            return None, None
        parsed = data.get("parse", {})
        html = parsed.get("text")
        canonical = parsed.get("title", title)
        return canonical, html
    return None, None


def init_db(db_path: Path) -> sqlite3.Connection:
    if db_path.exists():
        db_path.unlink()
    conn = sqlite3.connect(str(db_path))
    cur = conn.cursor()
    cur.executescript(
        """
        PRAGMA journal_mode = DELETE;
        PRAGMA page_size = 4096;

        CREATE TABLE meta (
            key TEXT PRIMARY KEY,
            value TEXT NOT NULL
        );

        CREATE TABLE articles (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            slug TEXT UNIQUE NOT NULL,
            title TEXT NOT NULL,
            short_desc TEXT NOT NULL,
            category TEXT NOT NULL,
            wiki_url TEXT NOT NULL,
            lead_summary TEXT NOT NULL,
            infobox_json TEXT NOT NULL,
            outline_json TEXT NOT NULL,
            full_text_zlib BLOB NOT NULL,
            word_count INTEGER NOT NULL,
            updated_at TEXT NOT NULL
        );

        CREATE INDEX idx_articles_category ON articles(category);
        CREATE INDEX idx_articles_title ON articles(title);

        CREATE VIRTUAL TABLE articles_fts USING fts5(
            title,
            category,
            short_desc,
            lead_summary,
            content='articles',
            content_rowid='id',
            tokenize='unicode61 remove_diacritics 2'
        );

        CREATE TRIGGER articles_ai AFTER INSERT ON articles BEGIN
            INSERT INTO articles_fts(rowid, title, category, short_desc, lead_summary)
            VALUES (new.id, new.title, new.category, new.short_desc, new.lead_summary);
        END;
        """
    )
    conn.commit()
    return conn


def load_titles(titles_path: Path, custom_path: Path) -> List[Dict[str, str]]:
    if titles_path.exists():
        return json.loads(titles_path.read_text(encoding="utf-8"))
    items: List[Dict[str, str]] = []
    if custom_path.exists():
        for line in custom_path.read_text(encoding="utf-8").splitlines():
            clean = line.strip()
            if not clean or clean.startswith("#"):
                continue
            if "|" in clean:
                title, category = [p.strip() for p in clean.split("|", 1)]
                items.append({"title": title, "category": category or "General"})
            else:
                items.append({"title": clean, "category": "General"})
    return items


def main() -> None:
    parser = argparse.ArgumentParser(description="Build pack_core.db for lowindex.")
    parser.add_argument("--titles", type=Path, default=OUT_DIR / "titles.json")
    parser.add_argument("--custom", type=Path, default=Path(__file__).parent / "custom_topics.txt")
    parser.add_argument("--out", type=Path, default=OUT_DIR / "pack_core.db")
    parser.add_argument("--test", action="store_true", help="Quick test build of 20 topics")
    parser.add_argument("--limit", type=int, default=0, help="Max articles to fetch (0 = all)")
    parser.add_argument("--workers", type=int, default=4, help="Concurrent Wikipedia fetch workers (default: 4)")
    parser.add_argument("--delay", type=float, default=0.1, help="Per-worker polite delay between requests (seconds)")
    parser.add_argument("--version", type=str, default="1.0.0", help="Pack version stored in meta")
    args = parser.parse_args()

    entries = load_titles(args.titles, args.custom)
    limit = 20 if args.test and args.limit == 0 else args.limit
    if limit > 0:
        entries = entries[:limit]
    if not entries:
        raise SystemExit("No titles found. Run fetch_titles.py or populate custom_topics.txt.")

    args.out.parent.mkdir(parents=True, exist_ok=True)
    conn = init_db(args.out)

    inserted = 0
    failed = 0
    seen_slugs = set()
    tls = threading.local()

    def worker(entry: Dict[str, str]) -> Tuple[str, Optional[Dict], Optional[str]]:
        title = entry["title"]
        fallback_cat = entry.get("category", "General")
        sess = getattr(tls, "session", None)
        if sess is None:
            sess = make_session()
            tls.session = sess
        try:
            canonical, html = fetch_article(sess, title)
            if args.delay > 0:
                time.sleep(args.delay)
            if not canonical or not html:
                return title, None, "missing"
            article = parse_article_html(html, canonical, fallback_cat)
            if not article:
                return title, None, "empty"
            return title, article, None
        except Exception as exc:
            return title, None, str(exc)

    workers = max(1, min(args.workers, 8))
    total = len(entries)
    print(f"Building {total} topics with {workers} worker(s)...")

    with ThreadPoolExecutor(max_workers=workers) as pool:
        futures = [pool.submit(worker, entry) for entry in entries]
        for idx, fut in enumerate(as_completed(futures), start=1):
            title, article, err = fut.result()
            if err or not article:
                failed += 1
                if total <= 50 or failed <= 15:
                    print(f"[{idx}/{total}] SKIP {title}: {err}")
                continue
            if article["slug"] in seen_slugs:
                continue
            seen_slugs.add(article["slug"])
            conn.execute(
                """
                INSERT OR REPLACE INTO articles
                (slug, title, short_desc, category, wiki_url, lead_summary, infobox_json, outline_json, full_text_zlib, word_count, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    article["slug"],
                    article["title"],
                    article["short_desc"],
                    article["category"],
                    article["wiki_url"],
                    article["lead_summary"],
                    article["infobox_json"],
                    article["outline_json"],
                    article["full_text_zlib"],
                    article["word_count"],
                    article["updated_at"],
                ),
            )
            inserted += 1
            if inserted % 50 == 0 or total <= 40:
                conn.commit()
                print(f"[{idx}/{total}] OK {inserted} compiled (latest: {article['title']}, {article['category']})", flush=True)

    meta_rows = [
        ("pack_version", args.version),
        ("built_at", datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")),
        ("article_count", str(inserted)),
        ("source", "Wikipedia"),
        ("license", "CC BY-SA 4.0"),
    ]
    conn.executemany("INSERT OR REPLACE INTO meta(key, value) VALUES (?, ?)", meta_rows)
    conn.execute("INSERT INTO articles_fts(articles_fts) VALUES('optimize')")
    conn.commit()
    conn.execute("VACUUM")
    conn.close()

    size_mb = args.out.stat().st_size / (1024.0 * 1024.0)
    print(f"\nBuilt {args.out}: {inserted} articles ({failed} skipped), {size_mb:.2f} MB")


if __name__ == "__main__":
    main()
