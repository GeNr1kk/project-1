"""Compare a closed city tour against the pre-upgrade ledger and an optional first save."""
from pathlib import Path
import argparse
import gzip
import json
from collections import Counter
from check_city_population import RESOURCES, atlas, packed, pos

CITIES = ("minas_tirith", "khazad_dum", "erebor", "dale_city")


def read(source):
    if source.is_dir():
        source = source/"data/marches_economy.dat"
    tag = atlas.read_nbt(gzip.decompress(source.read_bytes()))
    return json.loads(tag["data"]["ledger"])["towns"]


def assignments(town):
    return {p["id"]: (p["job"], p.get("familyId"), p.get("workplace"), p.get("lodging"))
            for p in town["residents"] if p["id"].startswith("settled_")}


def audit(world, baseline, first):
    towns, old = read(world), read(baseline)
    prior = read(first) if first else None
    issues = []
    for city in CITIES:
        before, after = assignments(old[city]), assignments(towns[city])
        if prior:
            for key, record in assignments(prior[city]).items():
                if after.get(key) != record:
                    issues.append((city, key, "assignment changed since first save"))
        added = [after[key] for key in after.keys()-before.keys()]
        # Check immediately after the tour, before simulating marriage or employment.
        families = {p[1] for p in added if p[1]}
        if not added or len(families) != len(added):
            issues.append((city, "missing settlers or shared arrival family"))
        for job, family, work, home in added:
            if not work or not home or not home.get("bed"):
                issues.append((city, family, "incomplete assignment"))
        print(city, len(added), "arrivals", len(families), "families", Counter(v[0] for v in added))
    # A furnace may identify a workshop. Never consume it to place furniture.
    for line in (RESOURCES/"quarters.tsv").read_text().splitlines():
        city, key, style, door, _, *parts = line.split()
        if city not in CITIES or packed(pos(key)) in old[city].get("interiors", []):
            continue
        if packed(pos(key)) not in towns[city].get("interiors", []):
            issues.append((city, key, "plan missing"))
        for item in parts:
            if item.endswith("/head"):
                head = pos(item.split("=")[0])
                if sum((x-y)**2 for x,y in zip(pos(door),head)) > 121:
                    issues.append((city, key, "bed beyond settlement range"))
        if any(item.startswith(key+"=") for item in parts):
            issues.append((city, key, "anchor overwritten"))
    if issues:
        raise SystemExit(str(issues[:10]))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("baseline", type=Path)
    parser.add_argument("--first", type=Path, help="Ledger saved before reloading the world")
    args = parser.parse_args()
    audit(args.world, args.baseline, args.first)
