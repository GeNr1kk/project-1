"""Audit saved LOTR+ work sites against the actual blocks in a closed test world."""
import argparse
from functools import lru_cache
import gzip
import json
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_static_map import read_nbt, sections


def xyz(place):
    return tuple(place[axis] for axis in "xyz")


def check(world, towns, require_orders):
    tag = read_nbt(gzip.decompress((world / "data/marches_economy.dat").read_bytes()))
    realm = json.loads(tag["data"]["ledger"])
    if realm["dimension"] != "lotr:middle_earth":
        raise ValueError("Expected a Middle-earth save")
    day = realm["hour"] // 24

    @lru_cache(maxsize=12)
    def chunk(x, z):
        return sections(world, x, z)

    def block(x, y, z):
        states = chunk(x // 16, z // 16)[y // 16]
        return states[(y % 16) * 256 + (z % 16) * 16 + x % 16]["Name"]

    air = {"minecraft:air", "minecraft:cave_air", "minecraft:void_air"}
    occupied = set()
    for key in towns:
        town = realm["towns"][key]
        count = done = fixtures = 0
        for worker in town["residents"]:
            if worker["employer"] or worker["job"] in ("captain", "child"):
                continue
            if key == "minas_tirith" and worker["job"] == "miller":
                continue  # Separate oven and batch ledger.
            who = f"{key}/{worker['id']}"
            if not worker.get("workplace"):
                raise ValueError(f"{who} missing work site")
            at = x, y, z = xyz(worker["workplace"])
            if at in occupied:
                raise ValueError(f"{who} duplicate site {at}")
            occupied.add(at)
            if block(x, y, z) not in air or block(x, y + 1, z) not in air:
                raise ValueError(f"{who} blocked at {at}")
            if block(x, y - 1, z) in air | {"minecraft:water", "minecraft:lava"}:
                raise ValueError(f"{who} unsupported at {at}")
            if worker.get("fixture"):
                station = xyz(worker["fixture"])
                if sum(abs(a - b) for a, b in zip(station, at)) != 1 or block(*station) != worker["fixtureBlock"]:
                    raise ValueError(f"{who} invalid fixture {station}")
                fixtures += 1
            if worker["lastOrderDay"] == day:
                done += 1
            elif require_orders:
                raise ValueError(f"{who} missing order for day {day}")
            count += 1
        if not count:
            raise ValueError(f"{key} no workers")
        print(f"PASS {key} sites={count} adjacent fixtures={fixtures} orders today={done}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("towns", nargs="+")
    parser.add_argument("--require-orders", action="store_true")
    args = parser.parse_args()
    check(args.world, args.towns, args.require_orders)
