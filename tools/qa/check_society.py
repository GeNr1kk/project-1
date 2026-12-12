"""Check family, regional and relationship invariants in a closed LOTR+ save."""
import argparse
import gzip
import json
from pathlib import Path
from check_jobs import read_nbt


def check(world, required):
    tag = read_nbt(gzip.decompress((world / "data/marches_economy.dat").read_bytes()))
    towns = json.loads(tag["data"]["ledger"])["towns"]
    for entry in required:
        key, culture = entry.split("=", 1)
        if towns[key]["culture"] != culture:
            raise ValueError(f"{key} expected {culture}")
    people = {}
    families = set()
    for town in towns.values():
        for v in town["visitors" if town["external"] else "residents"]:
            if not v["trait"] or not v["familyId"] or not 0 <= v["outfit"] < 8:
                raise ValueError(f"Incomplete identity {v['id']}")
            if v["id"] in people:
                raise ValueError(f"Duplicate resident {v['id']}")
            people[v["id"]] = v
            families.add(v["familyId"])
    for key, person in people.items():
        for other, value in person["bonds"].items():
            if abs(value) > 100 or key == other:
                raise ValueError(f"Invalid relationship {key} {other}")
            if other in people and people[other]["bonds"].get(key) != value:
                raise ValueError(f"One-sided relationship {key} {other}")
    print(f"PASS towns={len(towns)} people={len(people)} households={len(families)}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("required", nargs="*", help="settlement=culture")
    args = parser.parse_args()
    check(args.world, args.required)
