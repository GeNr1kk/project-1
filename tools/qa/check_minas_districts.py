"""Check the saved city buildings against blocks in an explored copy of Minas Tirith."""
import argparse
import gzip
import json
import struct
from functools import lru_cache
from pathlib import Path

from check_jobs import read_nbt, sections
from check_settlements import key, check

STORES = {
    "customs": (78270, 69, 66282), "smithy": (78286, 69, 66088),
    "kitchens": (78258, 69, 66309), "archive": (78181, 113, 66273),
    "hearth": (78148, 154, 66263), "bakery": (78002, 189, 66129),
    "citadel": (77757, 250, 66249),
}
HOMES = {
    "gate_homes": [(x, 78, 66294) for x in (78267, 78270, 78272)],
    "north_homes": [(78284, 74, 66088)],
    "south_homes": [(78259, 79, z) for z in (66306, 66308, 66310)],
    "artisan_homes": [(x, 161, 66263) for x in (78149, 78151, 78153)],
}


def audit(world):
    check(world)

    def read(path):
        return read_nbt(gzip.decompress((world / path).read_bytes()))["data"]

    @lru_cache(maxsize=16)
    def chunk(x, z):
        return sections(world, x, z)

    def block(x, y, z):
        return chunk(x // 16, z // 16)[y // 16][y % 16 * 256 + z % 16 * 16 + x % 16]

    saved = read("dimensions/lotr/middle_earth/data/millenaire_villages.dat")["villages"]
    city = next(v for v in saved if v["id"] == key("marches:minas_tirith/city"))
    rooms = {b["plan"].split("/")[-1]: struct.unpack(">iii", b["origin"]) for b in city["buildings"]}
    for name, pos in STORES.items():
        chest = block(*pos)
        origin = (78004, 189, 66128) if name == "bakery" else pos
        if rooms[name] != origin or chest["Name"] != "minecraft:chest" or chest["Properties"]["type"] != "single":
            raise ValueError(f"{name} storage at {pos}")
    for pos in [(78285, 69, 66088), (78258, 69, 66310), (78004, 189, 66129)]:
        if block(*pos)["Name"] != "minecraft:furnace":
            raise ValueError(f"Missing furnace at {pos}")
    for name, beds in HOMES.items():
        if rooms[name] != beds[0]:
            raise ValueError(f"{name} origin")
        for pos in beds:
            state = block(*pos)
            if not state["Name"].endswith("_bed") or state["Properties"]["part"] != "head":
                raise ValueError(f"{name} bed at {pos}")
    town = json.loads(read("data/marches_economy.dat")["ledger"])["towns"]["minas_tirith"]
    for field in ("districtOrders", "districtTotals"):
        if not set(town[field]) <= STORES.keys() - {"bakery"} or any(n < 0 for n in town[field].values()):
            raise ValueError(field)
    print(f"PASS {len(rooms)} city buildings, 7 stores, 3 furnaces, 10 beds, totals {town['districtTotals']}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    audit(parser.parse_args().world)
