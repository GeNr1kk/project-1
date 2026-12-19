"""Check a founded village in a closed Middle-earth test world against saved entities."""
import argparse
from collections import Counter
import gzip
import hashlib
import json
from pathlib import Path
import uuid
import zlib

from check_jobs import read_nbt


def nearby(folder, x, z):
    for cx in range((x - 112) // 16, (x + 112) // 16 + 1):
        for cz in range((z - 112) // 16, (z + 112) // 16 + 1):
            path = folder / f"r.{cx // 32}.{cz // 32}.mca"
            if not path.exists():
                continue
            with path.open("rb") as region:
                region.seek(4 * (cx % 32 + cz % 32 * 32))
                sector = int.from_bytes(region.read(3), "big")
                if not sector:
                    continue
                region.seek(sector * 4096)
                size = int.from_bytes(region.read(4), "big")
                codec = region.read(1)[0]
                data = (folder / f"c.{cx}.{cz}.mcc").read_bytes() if codec & 128 else region.read(size - 1)
            chunk = read_nbt({1: gzip.decompress, 2: zlib.decompress, 3: bytes}[codec & 127](data))
            yield from chunk["Entities"]


def check(world, key):
    tag = read_nbt(gzip.decompress((world / "data/marches_economy.dat").read_bytes()))
    town = json.loads(tag["data"]["ledger"])["towns"][key]
    members = [uuid.UUID(v["id"]) for v in town["visitors"]]
    posts = min(town["guards"], town["civicGuard"])
    if not town["external"] or not members or not 1 <= posts <= 4 or len(set(members)) != len(members):
        raise ValueError("Expected a populated village with unique residents and paid posts")
    prefix = f"mar_watch_{key}_"
    expected = {}
    for i in range(posts):
        name = f"marches:{key}/resident/{prefix}{i}".encode()
        expected[prefix + str(i)] = uuid.UUID(bytes=hashlib.md5(name).digest(), version=3)
    living = Counter()
    found = {}
    for entity in nearby(world / "dimensions/lotr/middle_earth/entities", town["x"], town["z"]):
        ident = uuid.UUID(bytes=entity["UUID"])
        if entity.get("Health", 0) > 0:
            living[ident] += 1
        for mark in entity.get("Tags", []):
            if mark.startswith(prefix):
                if mark in found:
                    raise ValueError(f"Duplicate guard {mark}")
                if entity.get("NoAI", 0):
                    raise ValueError(f"Immobile guard {mark}")
                found[mark] = ident
    missing = [str(person) for person in members + list(expected.values()) if living[person] != 1]
    if missing or found != expected:
        raise ValueError(f"Missing or duplicate near home {missing}, patrol {found}, expected {expected}")
    print(f"PASS {key} living={len(members)} guards={posts} unique mobile posts")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("town")
    args = parser.parse_args()
    check(args.world, args.town)
