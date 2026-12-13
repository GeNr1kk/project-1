"""Check the saved city buildings against blocks in an explored copy of Minas Tirith."""
import argparse
import gzip
import json
import struct
import zlib
from functools import lru_cache
from pathlib import Path

from check_jobs import read_nbt, sections
from check_settlements import HOMES, key, check, courts

STORES = {
    "customs": (78270, 69, 66282), "smithy": (78286, 69, 66088),
    "kitchens": (78258, 69, 66309), "archive": (78181, 113, 66273),
    "hearth": (78148, 154, 66263), "bakery": (78002, 189, 66129),
    "citadel": (77757, 250, 66249),
}


def check_copies(world, town):
    """Check legacy resident UUIDs in the region files spanning city quarters."""
    expected = {key("marches:minas_tirith/resident/mar_local_" + v["id"]): v["id"] for v in town["residents"]}
    seen = set()
    folder = world / "dimensions/lotr/middle_earth/entities"
    for path in folder.glob("r.15[123].12[89].mca"):
        raw = path.read_bytes()
        for i in range(1024):
            offset = int.from_bytes(raw[4*i:4*i+3], "big") * 4096
            if not offset:
                continue
            size = int.from_bytes(raw[offset:offset+4], "big")
            codec = raw[offset+4]
            if codec & 128:
                rx, rz = map(int, path.stem.split(".")[1:])
                compressed = (folder / f"c.{rx*32+i%32}.{rz*32+i//32}.mcc").read_bytes()
            else:
                compressed = raw[offset+5:offset+4+size]
            data = {1: gzip.decompress, 2: zlib.decompress, 3: bytes}[codec & 127](compressed)
            if b"mar_local_" not in data:
                continue
            for entity in read_nbt(data)["Entities"]:
                uid = entity.get("UUID")
                if uid in expected:
                    if uid in seen:
                        raise ValueError(f"Duplicate saved resident {expected[uid]}")
                    seen.add(uid)
    print(f"Saved actor snapshots remaining: {len(seen)}")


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
    check_copies(world, town)
    artisans = {v["id"]: v for v in town["residents"]}
    furnaces, stations, workers = set(), set(), set()
    for court, actor, job, (oven, work, bed, door, counter) in courts():
        if actor in workers or work in stations or oven in furnaces:
            raise ValueError(f"Duplicate work site in {court}")
        workers.add(actor)
        stations.add(work)
        furnaces.add(oven)
        if actor.endswith("_0") and (rooms[court] != work or rooms[court+"_home"] != bed):
            raise ValueError(f"{court} origin")
        if block(*oven)["Name"] != "minecraft:furnace":
            raise ValueError(f"{court} missing furnace")
        for x, y, z in (work, door, counter):
            if any(block(x, y+i, z)["Name"] != "minecraft:air" for i in (0, 1)):
                raise ValueError(f"{court} blocked at {x} {y} {z}")
        if actor in artisans:
            v = artisans[actor]
            if v["job"] != job or tuple(v["lodging"]["rest"][k] for k in "xyz") != bed:
                raise ValueError(f"{actor} assignment")
    print(f"PASS {len(workers)} surveyed stations, {len(workers & artisans.keys())} local artisans")
    occupied = set()
    for person in town["residents"]:
        lodging = person.get("lodging")
        if not lodging or not lodging["bed"]:
            continue
        pos = tuple(lodging["rest"][k] for k in "xyz")
        x, y, z = pos
        if pos in occupied or not block(*pos)["Name"].endswith("_bed") or block(x, y+1, z)["Name"] != "minecraft:air":
            raise ValueError(f"Invalid bed at {pos}")
        occupied.add(pos)
    routes = {"smithy": ("TOOLS", {"customs", "citadel"}), "kitchens": ("BREAD", {"hearth", "archive"})}
    for dest, trip in town["dispatches"].items():
        good, destinations = routes[trip["source"]]
        if dest not in destinations or good != trip["good"] or trip["arrival"] < 0:
            raise ValueError(f"Invalid shipment to {dest}")
    for dest, count in town["districtReceipts"].items():
        if count < 0 or count % 4 or not any(dest in names for _, names in routes.values()):
            raise ValueError(f"Invalid receipt for {dest}")
    print(f"PASS {len(rooms)} city buildings, 7 stores, {3+len(furnaces)} furnaces, {len(occupied)} beds assigned, receipts {town['districtReceipts']}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    audit(parser.parse_args().world)
