#!/usr/bin/env python3
"""Build an item-ID keyed OSRS special-attack database.

Reads special_attacks_by_name.json and resolves exact weapon names against the
OSRS Wiki's structured infobox_item bucket. It deliberately does not fuzzy-match
names: ambiguous or missing matches are written to an audit report, not silently
assigned to the wrong item.

Usage:
  py -m pip install requests
  py build_special_attacks_by_id.py
  py build_special_attacks_by_id.py special_attacks_by_name.json special_attacks_by_item_id.json
"""

import json
import re
import sys
import time
from pathlib import Path
from typing import Any

import requests

INPUT = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("special_attacks_by_name.json")
OUTPUT = Path(sys.argv[2]) if len(sys.argv) > 2 else Path("special_attacks_by_item_id.json")
REPORT = OUTPUT.with_name("special_attack_id_matching_report.json")
API_URL = "https://oldschool.runescape.wiki/api.php"
USER_AGENT = "CombatItemStatsRuneLitePlugin/1.0 (local special attack database builder)"

# Confirmed from the user's RuneLite hover logs in this project.
# Keep these as exact-name mappings; all other names are resolved from the Wiki.
VERIFIED_IDS = {
    "Dragon dagger": [1215],
    "Burning claws": [29577],
}


def norm(value: str) -> str:
    return re.sub(r"\s+", " ", value or "").strip().casefold()


def walk_for_item_rows(value: Any):
    """Find dictionaries containing an item ID and item name in varied API shapes."""
    if isinstance(value, dict):
        lowered = {str(k).casefold(): v for k, v in value.items()}
        id_value = next((lowered[k] for k in ("item_id", "id") if k in lowered), None)
        name_value = next((lowered[k] for k in ("item_name", "name") if k in lowered), None)
        if id_value is not None and name_value is not None:
            ids = id_value if isinstance(id_value, list) else [id_value]
            names = name_value if isinstance(name_value, list) else [name_value]
            for item_id, item_name in zip(ids, names):
                yield {"id": item_id, "name": item_name}
        for child in value.values():
            yield from walk_for_item_rows(child)
    elif isinstance(value, list):
        for child in value:
            yield from walk_for_item_rows(child)


def wiki_bucket_lookup(session: requests.Session, weapon_name: str):
    # The Wiki's bucket endpoint exposes structured infobox_item data.
    # Escape apostrophes for the bucket expression.
    escaped = weapon_name.replace("\\", "\\\\").replace("'", "\\'")
    query = (
        "bucket('infobox_item')"
        ".select('item_id','item_name')"
        f".where('item_name','{escaped}')"
        ".run()"
    )
    response = session.get(
        API_URL,
        params={"action": "bucket", "format": "json", "query": query},
        timeout=30,
    )
    response.raise_for_status()
    payload = response.json()

    matches = {}
    for row in walk_for_item_rows(payload):
        try:
            item_id = int(row["id"])
        except (TypeError, ValueError):
            continue
        item_name = str(row["name"] or "").strip()
        if item_name and norm(item_name) == norm(weapon_name):
            matches[item_id] = item_name
    return [{"id": item_id, "name": name} for item_id, name in sorted(matches.items())]


def main():
    if not INPUT.exists():
        raise SystemExit(f"Input file not found: {INPUT.resolve()}")

    source = json.loads(INPUT.read_text(encoding="utf-8"))
    records = source.get("records", [])
    session = requests.Session()
    session.headers.update({"User-Agent": USER_AGENT})

    by_id = {}
    report = {
        "source": "OSRS Wiki — Special attacks and infobox_item data",
        "matchingPolicy": "Exact normalized item-name matches only; no fuzzy assignments.",
        "verifiedManualMappings": VERIFIED_IDS,
        "matchedNames": [],
        "unmatchedNames": [],
        "ambiguousNames": [],
        "errors": [],
    }

    # Build a unique name -> special-attack record map. If a name appears more
    # than once with conflicting attacks, report it rather than choosing one.
    name_to_records = {}
    for record in records:
        for name in record.get("weaponNames", []):
            name_to_records.setdefault(name, []).append(record)

    for weapon_name, linked_records in name_to_records.items():
        # Some parsed Wiki cells contain lists (for example, multiple description
        # fragments). JSON serialization makes the signature hashable while
        # preserving the full nested value for conflict detection.
        unique_signatures = {
            json.dumps(
                [r.get("specialAttack"), r.get("energyCost"), r.get("description"), r.get("tooltip")],
                sort_keys=True,
                ensure_ascii=False,
            )
            for r in linked_records
        }
        if len(unique_signatures) > 1:
            report["ambiguousNames"].append({"name": weapon_name, "sourceTables": [r.get("sourceTable") for r in linked_records]})
            continue

        attack = linked_records[0]
        matches = []
        if weapon_name in VERIFIED_IDS:
            matches = [{"id": i, "name": weapon_name} for i in VERIFIED_IDS[weapon_name]]
        else:
            try:
                matches = wiki_bucket_lookup(session, weapon_name)
                time.sleep(0.15)  # polite request pacing
            except Exception as exc:
                report["errors"].append({"name": weapon_name, "error": str(exc)})
                continue

        if not matches:
            report["unmatchedNames"].append(weapon_name)
            continue

        report["matchedNames"].append({"name": weapon_name, "itemIds": [m["id"] for m in matches]})
        for match in matches:
            item_id = str(match["id"])
            entry = {
                "itemId": int(item_id),
                "weapon": match["name"],
                "specialAttack": attack.get("specialAttack"),
                "energyCost": attack.get("energyCost"),
                "energyCostPercent": int(re.search(r"\d+", str(attack.get("energyCost", ""))).group())
                    if re.search(r"\d+", str(attack.get("energyCost", ""))) else None,
                "description": attack.get("description"),
                "tooltip": attack.get("tooltip"),
                "sourceTable": attack.get("sourceTable"),
                "sourcePage": "https://oldschool.runescape.wiki/w/Special_attacks",
                "license": "CC BY-NC-SA 3.0",
                "matchMethod": "verified-project-log" if weapon_name in VERIFIED_IDS else "exact-wiki-item-name",
            }
            # Do not overwrite a conflicting ID silently.
            existing = by_id.get(item_id)
            if existing and (existing["specialAttack"], existing["energyCost"]) != (entry["specialAttack"], entry["energyCost"]):
                report["ambiguousNames"].append({"name": weapon_name, "itemId": int(item_id), "reason": "ID collision with conflicting attack data"})
                by_id.pop(item_id, None)
            elif item_id not in by_id:
                by_id[item_id] = entry

    output_data = {
        "source": "OSRS Wiki — Special attacks",
        "sourceUrl": "https://oldschool.runescape.wiki/w/Special_attacks",
        "license": "CC BY-NC-SA 3.0",
        "attribution": "Content from the Old School RuneScape Wiki (operated by Weird Gloop), licensed under CC BY-NC-SA 3.0. See the source page linked above.",
        "matchingPolicy": "Only exact item-name matches and explicitly verified project mappings are included.",
        "recordCount": len(by_id),
        "items": dict(sorted(by_id.items(), key=lambda pair: int(pair[0]))),
    }

    OUTPUT.write_text(json.dumps(output_data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    REPORT.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    print(f"Created {OUTPUT.resolve()} with {len(by_id)} item-ID records.")
    print(f"Created audit report: {REPORT.resolve()}")
    print(f"Matched weapon names: {len(report['matchedNames'])}")
    print(f"Unmatched weapon names: {len(report['unmatchedNames'])}")
    print(f"Ambiguous names/IDs: {len(report['ambiguousNames'])}")
    print(f"Lookup errors: {len(report['errors'])}")
    print("\nVerified starter mappings:")
    for item_id in ("1215", "29577"):
        if item_id in output_data["items"]:
            entry = output_data["items"][item_id]
            print(f"  {item_id}: {entry['weapon']} — {entry['specialAttack']} ({entry['energyCost']})")


if __name__ == "__main__":
    main()
