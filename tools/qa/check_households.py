"""Validate addresses and daily cargo in a closed LOTR+ test save. No world writes."""
import argparse
from functools import lru_cache
import gzip
import json
from pathlib import Path

from check_jobs import read_nbt, sections, xyz


def check(world, keys, complete, require_homes=False):
    saved = read_nbt(gzip.decompress((world / "data/marches_economy.dat").read_bytes()))
    realm = json.loads(saved["data"]["ledger"])
    if realm["dimension"] != "lotr:middle_earth":
        raise ValueError("Expected Middle-earth")
    day = realm["hour"] // 24

    @lru_cache(maxsize=16)
    def column(x, z):
        return sections(world, x, z)

    def state(p):
        x, y, z = p
        return column(x // 16, z // 16)[y // 16][y % 16 * 256 + z % 16 * 16 + x % 16]

    def clear(place):
        x, y, z = place
        for h in (y, y + 1):
            if state((x, h, z))["Name"] not in ("minecraft:air", "minecraft:cave_air"):
                raise ValueError(f"Obstructed at {place}")

    seen = set()
    for key in keys:
        t = realm["towns"][key]
        if t.get("inn"):
            clear(xyz(t["inn"]))
        if t.get("innDoor"):
            clear(xyz(t["innDoor"]))
        if t["warehouseY"] != -2147483648:
            chest = tuple(t["warehouse" + axis] for axis in "XYZ")
            if state(chest)["Name"] != "minecraft:chest":
                raise ValueError(f"{key} warehouse missing at {chest}")
        homes = beds = guests = delivered = pending = 0
        for v in t["residents"]:
            if v["job"] == "captain" or v.get("employer"):
                continue
            who = key + "/" + v["id"]
            home = v.get("lodging")
            if home:
                rest = xyz(home["rest"])
                if rest in seen:
                    raise ValueError(f"Shared sleeping place at {rest}")
                seen.add(rest)
                clear(xyz(home["entrance"]))
                if home["bed"]:
                    bed = state(rest)
                    if not bed["Name"].endswith("_bed") or bed["Properties"]["part"] != "head":
                        raise ValueError(f"{who} missing bed")
                    beds += 1
                else:
                    clear(rest)
                homes += 1
            elif complete or require_homes:
                raise ValueError(f"{who} homeless")
            guests += v["lastSupperDay"] == day
            delivered += v["lastDeliveryDay"] == day
            if v.get("parcel"):
                if v["parcel"]["amount"] <= 0 or complete:
                    raise ValueError(f"{who} outstanding cargo {v['parcel']}")
                pending += 1
            if complete and v["lastOrderDay"] == day and v["lastDeliveryDay"] != day:
                raise ValueError(f"{who} missing receipt")
        print(f"PASS {key} homes={homes} beds={beds} suppers={guests} delivered={delivered} in_transit={pending}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("towns", nargs="+")
    parser.add_argument("--complete", action="store_true", help="Require lodging and no outstanding parcels")
    parser.add_argument("--require-homes", action="store_true", help="Require lodging even for workers still delivering goods")
    args = parser.parse_args()
    check(args.world, args.towns, args.complete, args.require_homes)
