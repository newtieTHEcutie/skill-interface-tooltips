#!/usr/bin/env python3
"""Convert the OSRS Wiki table scrape into normalized, name-keyed records.

Input:  special_attack_tables.json (output from scrape_special_attacks.py)
Output: special_attacks_by_name.json

This stage intentionally does NOT invent item IDs. Item-ID mapping is a
separate step so each mapping can be verified before the RuneLite plugin uses it.
"""

import json
import re
import sys
from pathlib import Path

INPUT = Path(sys.argv[1]) if len(sys.argv) > 1 else Path("special_attack_tables.json")
OUTPUT = Path(sys.argv[2]) if len(sys.argv) > 2 else Path("special_attacks_by_name.json")

FIELD_LABELS = {
    "Name": "specialAttack",
    "Energy used": "energyCost",
    "Description": "description",
    "Tooltip": "tooltip",
    "Defence roll": "defenceRoll",
    "Attack roll modifier": "attackRollModifier",
    "Damage roll modifier": "damageRollModifier",
    "Other": "other",
    "Quest": "quest",
    "Level": "levels",
}


def clean_text(value):
    return re.sub(r"\s+", " ", value or "").strip()


def extract_weapon_names(first_row):
    """Use linked page titles from the weapon-header row; preserve order."""
    names = []
    for cell in first_row:
        for link in cell.get("links", []):
            name = clean_text(link)
            if name and name not in names:
                names.append(name)

    # Some headers have no page links; fall back to visible header text.
    if not names:
        for cell in first_row:
            text = clean_text(cell.get("text", ""))
            if text and text.lower() not in {"animation", "information", "info"}:
                names.append(text)
    return names


def extract_fields(rows):
    fields = {}
    for row in rows[1:]:
        if not row:
            continue

        label = ""
        value_cells = []
        # Standard rows: [label, value]. Multi-column tables can be
        # [image/label, label, value, ...].
        for index, cell in enumerate(row):
            candidate = clean_text(cell.get("text", ""))
            if candidate in FIELD_LABELS:
                label = candidate
                value_cells = row[index + 1:]
                break

        if not label:
            continue

        values = [clean_text(c.get("text", "")) for c in value_cells]
        values = [v for v in values if v]
        if not values:
            continue

        key = FIELD_LABELS[label]
        if key == "levels":
            fields.setdefault(key, []).extend(values)
        elif len(values) == 1:
            fields[key] = values[0]
        else:
            fields[key] = values

    return fields


def main():
    if not INPUT.exists():
        raise SystemExit(f"Input file not found: {INPUT}")

    raw = json.loads(INPUT.read_text(encoding="utf-8"))
    records = []
    skipped = []

    for table in raw:
        rows = table.get("rows", [])
        if len(rows) < 2:
            continue

        weapons = extract_weapon_names(rows[0])
        fields = extract_fields(rows)

        # Exclude change-log/mechanics tables and other non-weapon tables.
        if not weapons or "specialAttack" not in fields or "energyCost" not in fields:
            skipped.append(table.get("table"))
            continue

        records.append({
            "sourceTable": table.get("table"),
            "weaponNames": weapons,
            **fields,
        })

    result = {
        "source": "OSRS Wiki — Special attacks",
        "sourceUrl": "https://oldschool.runescape.wiki/w/Special",
        "note": "Names are extracted from linked weapon-page titles. Item IDs are intentionally not guessed; map and verify them in a separate step.",
        "recordCount": len(records),
        "records": records,
    }

    OUTPUT.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    print(f"Parsed {len(records)} special-attack records from {len(raw)} scraped tables.")
    print(f"Skipped tables without weapon + attack + energy fields: {skipped}")
    print(f"Saved: {OUTPUT.resolve()}")
    print("\nSample records:")
    for record in records:
        if any("Dragon dagger" == n for n in record["weaponNames"]) or any("Burning claws" == n for n in record["weaponNames"]):
            print(json.dumps(record, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
