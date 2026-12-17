
import requests
from bs4 import BeautifulSoup
import json

API_URL = "https://oldschool.runescape.wiki/api.php"

PARAMS = {
    "action": "parse",
    "page": "Special attacks",
    "prop": "text",
    "format": "json"
}

HEADERS = {
    "User-Agent": "CombatItemStatsRuneLitePlugin/1.0 (personal research)"
}


def main():
    print("Connecting to OSRS Wiki...")

    response = requests.get(
        API_URL,
        params=PARAMS,
        headers=HEADERS,
        timeout=30
    )

    response.raise_for_status()

    result = response.json()
    html = result["parse"]["text"]["*"]

    soup = BeautifulSoup(html, "html.parser")

    tables = soup.find_all("table")

    print(f"\nFound {len(tables)} tables.")

    table_data = []

    for table_number, table in enumerate(tables):
        rows = []

        for row in table.find_all("tr"):
            cells = []

            for cell in row.find_all(["th", "td"]):
                cells.append({
                    "text": cell.get_text(" ", strip=True),
                    "links": [
                        link.get("title") or link.get_text(strip=True)
                        for link in cell.find_all("a")
                    ]
                })

            if cells:
                rows.append(cells)

        if rows:
            table_data.append({
                "table": table_number,
                "rows": rows
            })

    with open(
        "special_attack_tables.json",
        "w",
        encoding="utf-8"
    ) as file:
        json.dump(
            table_data,
            file,
            indent=2,
            ensure_ascii=False
        )

    print("\nSaved special_attack_tables.json")
    print("First few tables:")

    for table in table_data[:5]:
        print(f"\nTABLE {table['table']}")

        for row in table["rows"][:8]:
            print(row)


if __name__ == "__main__":
    main()
