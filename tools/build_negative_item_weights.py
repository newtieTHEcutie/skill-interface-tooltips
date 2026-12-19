
import json
import urllib.request
from pathlib import Path

SOURCE_URL = "https://static.runelite.net/item/stats.ids.min.json"

PROJECT_ROOT = Path(__file__).resolve().parent.parent

OUTPUT_FILE = (
    PROJECT_ROOT
    / "src"
    / "main"
    / "resources"
    / "com"
    / "skillinterfacetooltips"
    / "negative_item_weights.json"
)


def main():
    print("Downloading RuneLite item statistics...")

    with urllib.request.urlopen(SOURCE_URL) as response:
        item_stats = json.load(response)

    negative_weights = {
        item_id: stats["weight"]
        for item_id, stats in item_stats.items()
        if stats.get("weight", 0) < 0
    }

    OUTPUT_FILE.parent.mkdir(parents=True, exist_ok=True)

    with OUTPUT_FILE.open("w", encoding="utf-8") as file:
        json.dump(negative_weights, file, indent=2)

    print(f"Found {len(negative_weights)} negative-weight items.")
    print(f"Saved database to: {OUTPUT_FILE}")


if __name__ == "__main__":
    main()
