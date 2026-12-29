#!/usr/bin/env python3
"""Refresh the antivirus list from RuStore developer pages.

The catalog is grouped by developer. Every developer entry may have a
``rustore_id``; when present, the script fetches all apps of that developer
from https://www.rustore.ru/catalog/developer/<id> and merges them into the
existing apps (so manually added packages are kept). Entries without a
``rustore_id`` are left untouched.

Usage:
    python3 tools/fetch_rustore.py
    python3 tools/fetch_rustore.py --output app/src/main/assets/blacklist_apps.json
"""

from __future__ import annotations

import argparse
import datetime as dt
import json
import sys
import time
import urllib.request
from pathlib import Path

BASE_URL = "https://www.rustore.ru/catalog/developer/"
DEFAULT_OUTPUT = Path(__file__).resolve().parents[1] / "app/src/main/assets/blacklist_apps.json"
CATEGORY_ORDER = {"max": 0, "red": 1, "yellow": 2, "green": 3}

DEFAULT_DEVELOPERS = [
    {"developer": "МАХ", "rustore_id": "xashx42f", "category": "max"},
    {"developer": "VK", "rustore_id": "df91b73f", "category": "red"},
    {"developer": "Яндекс", "rustore_id": "c184ae7c", "category": "red"},
    {"developer": "Авито", "rustore_id": "589be38f", "category": "red"},
    {"developer": "Ozon", "rustore_id": "d91661ae", "category": "red"},
    {"developer": "Wildberries", "rustore_id": "7a17e879", "category": "red"},
    {"developer": "Билайн", "rustore_id": "0e6451b5", "category": "red"},
    {"developer": "МТС", "rustore_id": "94c9fae3", "category": "red"},
    {"developer": "МегаФон", "rustore_id": "25bd713d", "category": "red"},
    {"developer": "t2 (Tele2)", "rustore_id": "3022b99c", "category": "red"},
    {"developer": "Yota", "rustore_id": "30001e4c", "category": "red"},
    {"developer": "Ростелеком", "rustore_id": "9ef76af6", "category": "red"},
    {"developer": "Сбербанк", "rustore_id": "a65961e0", "category": "yellow"},
    {"developer": "Т-Банк", "rustore_id": "fc3ecc0d", "category": "yellow"},
    {"developer": "Альфа-Банк", "rustore_id": "a1243e95", "category": "yellow"},
    {"developer": "ВТБ", "rustore_id": "80e24324", "category": "yellow"},
    {"developer": "Райффайзен Банк", "rustore_id": "6272dadf", "category": "yellow"},
    {"developer": "Ак Барс Банк", "rustore_id": "558a9e1e", "category": "yellow"},
    {"developer": "МТС Деньги / МТС Банк", "rustore_id": "qaaoz2oy", "category": "yellow"},
    {"developer": "ОТП Банк", "rustore_id": "f1dcd1cf", "category": "yellow"},
    {"developer": "МКБ", "rustore_id": "09b9fe29", "category": "yellow"},
    {"developer": "МЭШ", "rustore_id": "7da78d43", "category": "yellow"},
    {"developer": "mos.ru / Мой ID", "rustore_id": "2fc01da6", "category": "yellow"},
    {"developer": "Московский транспорт / Метро Москвы", "rustore_id": "8c1fc8f1", "category": "yellow"},
    {"developer": "RUTUBE", "rustore_id": "f384b98f", "category": "green"},
    {"developer": "Иви", "rustore_id": "25cb8eb5", "category": "green"},
    {"developer": "ВкусВилл", "rustore_id": "55a9d1b1", "category": "green"},
    {"developer": "ЛЭТУАЛЬ", "rustore_id": "6a0a0c47", "category": "green"},
    {"developer": "X5 (Пятёрочка, Чижик и др.)", "rustore_id": "9607cd14", "category": "green"},
    {"developer": "Минцифры", "rustore_id": "b46d9f81", "category": "red"},
    {"developer": "ДНС", "rustore_id": "5e533ced", "category": "green"},
]


def fetch_html(url: str) -> str:
    request = urllib.request.Request(
        url,
        headers={"User-Agent": "Mozilla/5.0 (Linux; Android 10) RustoreListFetcher/1.0"},
    )
    for attempt in range(3):
        try:
            with urllib.request.urlopen(request, timeout=30) as response:
                return response.read().decode("utf-8", "replace")
        except Exception:
            if attempt == 2:
                raise
            time.sleep(1.5 * (attempt + 1))
    raise RuntimeError("unreachable")


def extract_apps_response(html: str) -> dict | None:
    text = html.replace('\\"', '"').replace("\\\\", "\\")
    marker = '"appsResponse":'
    start = text.find(marker)
    if start < 0:
        return None
    try:
        data, _ = json.JSONDecoder().raw_decode(text[start + len(marker):])
    except json.JSONDecodeError:
        return None
    return data if isinstance(data, dict) else None


def fetch_developer_apps(developer_id: str) -> list[dict]:
    apps: list[dict] = []
    page = 1
    while True:
        url = BASE_URL + developer_id + ("" if page == 1 else f"/page-{page}")
        data = extract_apps_response(fetch_html(url))
        if not data:
            break
        for item in data.get("content", []):
            package = str(item.get("packageName", "")).strip()
            if not package:
                continue
            name = str(item.get("appName", "")).strip() or package
            apps.append({"package": package, "name": name})
        total_pages = int(data.get("totalPages", 1) or 1)
        if page >= total_pages:
            break
        page += 1
    return apps


def merge_apps(existing: list[dict], fetched: list[dict]) -> list[dict]:
    by_package: dict[str, dict] = {}
    for app in existing:
        if not isinstance(app, dict):
            continue
        package = str(app.get("package", "")).strip()
        if package:
            by_package[package] = {
                "package": package,
                "name": str(app.get("name", "")).strip() or package,
            }
    for app in fetched:
        by_package[app["package"]] = app
    return sorted(by_package.values(), key=lambda app: (app["name"].casefold(), app["package"]))


def load_catalog(path: Path) -> dict:
    if path.is_file():
        try:
            data = json.loads(path.read_text(encoding="utf-8"))
        except json.JSONDecodeError:
            data = None
        if isinstance(data, dict) and isinstance(data.get("developers"), list):
            return data
    return {
        "version": 2,
        "updated": dt.date.today().isoformat(),
        "developers": [dict(developer, apps=[]) for developer in DEFAULT_DEVELOPERS],
    }


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT, help="catalog JSON path")
    args = parser.parse_args()

    catalog = load_catalog(args.output)
    developers: list[dict] = []
    warnings = 0
    for raw in catalog.get("developers", []):
        if not isinstance(raw, dict):
            continue
        developer = dict(raw)
        category = str(developer.get("category", "")).strip().lower()
        if category not in CATEGORY_ORDER:
            print(f"warning: {developer.get('developer')}: unknown category {category!r}", file=sys.stderr)
            warnings += 1
            continue
        developer["category"] = category
        existing = developer.get("apps", [])
        if not isinstance(existing, list):
            existing = []
        rustore_id = str(developer.get("rustore_id") or "").strip()
        if rustore_id:
            try:
                fetched = fetch_developer_apps(rustore_id)
                if fetched:
                    developer["apps"] = merge_apps(existing, fetched)
                    print(f"{developer.get('developer')}: {len(fetched)} apps from RuStore, {len(developer['apps'])} total")
                else:
                    developer["apps"] = merge_apps(existing, [])
                    print(f"warning: {developer.get('developer')}: no apps returned", file=sys.stderr)
                    warnings += 1
            except Exception as error:  # noqa: BLE001 - a single failing page should not drop the list
                developer["apps"] = merge_apps(existing, [])
                print(f"warning: {developer.get('developer')}: {error}", file=sys.stderr)
                warnings += 1
        else:
            developer["apps"] = merge_apps(existing, [])
        developers.append(developer)

    developers.sort(key=lambda developer: CATEGORY_ORDER.get(developer.get("category", ""), 99))
    catalog["version"] = 2
    catalog["updated"] = dt.date.today().isoformat()
    catalog["developers"] = developers
    catalog.pop("categories", None)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(catalog, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    counts = {key: 0 for key in CATEGORY_ORDER}
    packages: set[str] = set()
    for developer in developers:
        for app in developer["apps"]:
            package = app["package"]
            if package not in packages:
                packages.add(package)
                counts[developer["category"]] += 1
    print("saved", args.output)
    print("unique packages:", len(packages), counts)
    return 1 if warnings else 0


if __name__ == "__main__":
    raise SystemExit(main())
