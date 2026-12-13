"""Validate an explored, closed save after the Edoras household migration."""
import argparse
from functools import lru_cache
import gzip
import json
from pathlib import Path
import struct

from check_jobs import read_nbt, sections
from check_settlements import check, courts, key


def audit(world):
    check(world)

    def read(name):
        return read_nbt(gzip.decompress((world / name).read_bytes()))["data"]

    @lru_cache(maxsize=12)
    def chunk(x, z):
        return sections(world, x, z)

    def block(x, y, z):
        return chunk(x // 16, z // 16)[y // 16][256 * (y % 16) + 16 * (z % 16) + x % 16]

    saved = read("dimensions/lotr/middle_earth/data/millenaire_villages.dat")["villages"]
    city = next(v for v in saved if v["id"] == key("marches:edoras/city"))
    rooms = {b["plan"].split("/")[-1]: struct.unpack(">iii", b["origin"]) for b in city["buildings"]}
    town = json.loads(read("data/marches_economy.dat")["ledger"])["towns"]["edoras"]
    if town["culture"] != "rohan" or not town["fixedCity"] or not town["courtsSettled"]:
        raise ValueError("Expected populated static Rohan city")
    people = {v["id"]: v for v in town["residents"]}
    used = set()
    families = set()
    for court, actor, job, (fixture, work, bed, door, counter) in courts("edoras"):
        if actor.endswith("_0") and (rooms[court] != work or rooms[court + "_home"] != bed):
            raise ValueError(f"{court} building origin")
        expected = "minecraft:furnace" if job == "cook" else "minecraft:crafting_table"
        if block(*fixture)["Name"] != expected:
            raise ValueError(f"{actor} missing {expected}")
        for point in (work, fixture, bed, door):
            if point in used:
                raise ValueError(f"{actor} duplicate point {point}")
            used.add(point)
        for x, y, z in (work, door, counter):
            if any(block(x, y+i, z)["Name"] != "minecraft:air" for i in (0, 1)):
                raise ValueError(f"{actor} blocked at {x} {y} {z}")
        state = block(*bed)
        if not state["Name"].endswith("_bed") or state["Properties"]["part"] != "head":
            raise ValueError(f"{actor} missing bed")
        v = people[actor]
        if v["familyId"] != "edoras/" + court or v["job"] != job:
            raise ValueError(f"{actor} family or job")
        families.add(v["familyId"])
        for place, pos in [(v["lodging"]["rest"], bed), (v["lodging"]["entrance"], door),
                           (v["workplace"], work), (v["fixture"], fixture)]:
            if tuple(place[k] for k in "xyz") != pos:
                raise ValueError(f"{actor} expected {pos}")
    print(f"PASS Edoras: {len(rooms)} buildings, {len(people)} residents, {len(families)} artisan families")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    audit(parser.parse_args().world)
