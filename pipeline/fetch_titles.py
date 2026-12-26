#!/usr/bin/env python3
"""Fetch Wikipedia Vital Articles (Level 3 / 4) and merge custom_topics.txt.

Outputs pipeline/out/titles.json with deduplicated {"title": ..., "category": ...} entries.
All HTTP requests send the compliant lowindex-builder User-Agent header.
"""

from __future__ import annotations

import argparse
import json
import re
import time
from pathlib import Path
from typing import Dict, List

import requests
from bs4 import BeautifulSoup

API_URL = "https://en.wikipedia.org/w/api.php"
USER_AGENT = "lowindex-builder/1.0 (contact@lowindex.app)"

VITAL_L3_PAGE = "Wikipedia:Vital_articles/Level/3"
VITAL_L4_CATEGORIES = [
    "People",
    "History",
    "Geography",
    "Arts",
    "Philosophy_and_religion",
    "Everyday_life",
    "Society_and_social_sciences",
    "Biology_and_health_sciences",
    "Physical_sciences",
    "Technology",
    "Mathematics",
]

CATEGORY_NORMALIZE = {
    "people": "People",
    "history": "History",
    "geography": "Geography",
    "arts": "Arts",
    "philosophy": "Philosophy",
    "religion": "Philosophy",
    "everyday": "Society",
    "society": "Society",
    "biology": "Biology",
    "health": "Biology",
    "physical": "Science",
    "science": "Science",
    "technology": "Technology",
    "mathematics": "Mathematics",
    "math": "Mathematics",
}

OUT_DIR = Path(__file__).parent / "out"
CUSTOM_TOPICS_FILE = Path(__file__).parent / "custom_topics.txt"


def make_session() -> requests.Session:
    session = requests.Session()
    session.headers.update({"User-Agent": USER_AGENT, "Accept": "application/json"})
    return session


def normalize_category(raw: str) -> str:
    low = raw.lower()
    for key, mapped in CATEGORY_NORMALIZE.items():
        if key in low:
            return mapped
    return "General"


def is_valid_title(title: str) -> bool:
    t = title.strip()
    if not t or len(t) > 120:
        return False
    bad_prefixes = (
        "Wikipedia:",
        "Wikipedia talk:",
        "File:",
        "Template:",
        "Template talk:",
        "Category:",
        "Category talk:",
        "Help:",
        "Portal:",
        "Special:",
        "Talk:",
        "User:",
        "Module:",
        "Draft:",
    )
    if t.startswith(bad_prefixes) or " talk:" in t.lower():
        return False
    bad_exact = {
        "vital articles",
        "featured article",
        "former featured article",
        "good article",
        "former good article",
        "a-class article",
        "b-class article",
        "c-class article",
        "start-class article",
        "stub-class article",
        "list-class article",
        "wikipedia",
        "main page",
    }
    if t.lower() in bad_exact or t.lower().startswith("list of "):
        return False
    return True


def fetch_page_html(session: requests.Session, page_title: str) -> str:
    params = {
        "action": "parse",
        "page": page_title,
        "prop": "text",
        "format": "json",
        "formatversion": "2",
        "redirects": "1",
    }
    resp = session.get(API_URL, params=params, timeout=25)
    resp.raise_for_status()
    data = resp.json()
    return data.get("parse", {}).get("text", "")


def extract_vital_links(html: str, default_category: str = "General") -> List[Dict[str, str]]:
    soup = BeautifulSoup(html, "html.parser")
    entries: List[Dict[str, str]] = []
    current_cat = default_category

    for node in soup.find_all(["h2", "h3", "a"]):
        if node.name in ("h2", "h3"):
            heading_text = node.get_text(" ", strip=True)
            heading_text = re.sub(r"\[edit\]", "", heading_text, flags=re.I).strip()
            if heading_text and heading_text.lower() not in ("contents", "see also", "references"):
                mapped = normalize_category(heading_text)
                if mapped != "General":
                    current_cat = mapped
            continue

        href = node.get("href", "")
        title = node.get("title", "").strip()
        if not href.startswith("/wiki/") or "#" in href:
            continue
        if not is_valid_title(title):
            continue
        entries.append({"title": title, "category": current_cat})

    return entries


def read_custom_topics(path: Path) -> List[Dict[str, str]]:
    if not path.exists():
        return []
    out: List[Dict[str, str]] = []
    for line in path.read_text(encoding="utf-8").splitlines():
        clean = line.strip()
        if not clean or clean.startswith("#"):
            continue
        if "|" in clean:
            title, category = [p.strip() for p in clean.split("|", 1)]
            out.append({"title": title, "category": normalize_category(category)})
        else:
            out.append({"title": clean, "category": "General"})
    return out


def deduplicate(entries: List[Dict[str, str]]) -> List[Dict[str, str]]:
    seen: Dict[str, Dict[str, str]] = {}
    for item in entries:
        key = item["title"].strip().lower()
        if key not in seen:
            seen[key] = item
        elif seen[key]["category"] == "General" and item["category"] != "General":
            seen[key]["category"] = item["category"]
    return list(seen.values())


def main() -> None:
    parser = argparse.ArgumentParser(description="Fetch Vital Articles titles for lowindex.")
    parser.add_argument("--level", choices=["3", "4"], default="3", help="Vital Articles level (default: 3)")
    parser.add_argument("--custom-only", action="store_true", help="Only output custom_topics.txt")
    parser.add_argument("--delay", type=float, default=0.35, help="Delay between Wikipedia API calls (seconds)")
    args = parser.parse_args()

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    collected: List[Dict[str, str]] = []

    custom = read_custom_topics(CUSTOM_TOPICS_FILE)
    collected.extend(custom)
    print(f"Loaded {len(custom)} custom topics.")

    if not args.custom_only:
        session = make_session()
        if args.level == "3":
            print(f"Fetching {VITAL_L3_PAGE} ...")
            html = fetch_page_html(session, VITAL_L3_PAGE)
            l3 = extract_vital_links(html)
            collected.extend(l3)
            print(f"Extracted {len(l3)} links from Vital Articles Level 3.")
        else:
            for sub in VITAL_L4_CATEGORIES:
                page = f"Wikipedia:Vital_articles/Level/4/{sub}"
                print(f"Fetching {page} ...")
                html = fetch_page_html(session, page)
                items = extract_vital_links(html, default_category=normalize_category(sub))
                collected.extend(items)
                print(f"  -> {len(items)} links")
                time.sleep(args.delay)

    deduped = deduplicate(collected)
    out_file = OUT_DIR / "titles.json"
    out_file.write_text(json.dumps(deduped, indent=2, ensure_ascii=False), encoding="utf-8")
    print(f"Saved {len(deduped)} unique titles to {out_file}")


if __name__ == "__main__":
    main()
