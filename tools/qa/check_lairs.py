"""Verify the legends' textures, underground reserves, clearing and closed test worlds."""
import argparse
import gzip
import hashlib
import json
import re
import struct
import uuid
from pathlib import Path

from check_watch import nearby, read_nbt
from check_static_map import sections


NATURAL = {"minecraft:" + name for name in (
    "stone deepslate diorite granite andesite dirt gravel coal_ore iron_ore gold_ore "
    "redstone_ore copper_ore lapis_ore diamond_ore emerald_ore tuff"
).split()}


def verify_textures():
    root = Path("src/main/resources/assets/marches/textures/entity/legends")
    materials = "iron feather gold bronze bone crystal brocade stone crimson oak moss amber lava shell fur chitin"
    motifs = "bell raven lily bridge furnace diamond horse nautilus root"
    paths = [root / "tiles" / f"{name}.png" for name in (materials + " " + motifs).split()]
    for prefix in "keeper herald widow bridge forge beast mare moth reef tree".split():
        group = list((root / "tiles").glob(prefix + "_*.png"))
        if len(group) != 8:
            raise ValueError(f"Expected 8 surface textures for {prefix}, got {len(group)}")
        paths.extend(group)
    renderer = Path("src/main/java/ru/middleearth/marches/SpiritMesh.java").read_text(encoding="utf-8")
    registered = set(re.findall(r"[A-Z_]+", renderer.split("enum Tile {")[1].split(";")[0]))
    registered.discard("WING")
    if registered != {p.stem.upper() for p in paths}:
        raise ValueError("Renderer and texture directory disagree")
    used = set(re.findall(r"\b[A-Z_]+\b", renderer.split("void grid(")[1]))
    if registered - used:
        raise ValueError(f"Unreferenced materials: {registered - used}")
    paths.append(root / "moonwing.png")
    hashes = set()
    for path in paths:
        data = path.read_bytes()
        if data[:8] != b"\x89PNG\r\n\x1a\n" or struct.unpack_from(">II", data, 16) != (128, 128):
            raise ValueError(f"Expected a 128x128 PNG at {path}")
        if path.name == "moonwing.png" and data[25] != 6:
            raise ValueError("Wing membrane must be RGBA")
        hashes.add(hashlib.sha256(data).digest())
    if len(hashes) != len(paths):
        raise ValueError("Duplicate legend textures")
    print("PASS", len(paths), "distinct 128x128 textures")


def verify_atlas():
    seen = set()
    path = Path("src/main/resources/marches/lairs.tsv")
    for row in path.read_text(encoding="utf-8").splitlines():
        key, x, y, z, expected = row.split()
        x, y, z = int(x), int(y), int(z)
        digest = hashlib.sha256()
        for cx in (x // 16 - 1, x // 16):
            for cz in (z // 16 - 1, z // 16):
                coords = cx, y // 16, cz
                if coords in seen:
                    raise ValueError(f"Overlapping reservation {key}")
                seen.add(coords)
                chunk = sections(Path("build/atlas/marches/atlas"), cx, cz, atlas=True)
                cells = [v["Name"] for v in chunk[y // 16]]
                if len(cells) != 4096 or not set(cells) <= NATURAL:
                    raise ValueError(f"Non-natural blocks in {key}")
                for block in cells:
                    digest.update((block + "\n").encode())
        if digest.hexdigest() != expected:
            raise ValueError(f"Changed strata at {key}")
        print("PASS", key, x, y, z)
    if len(seen) != 40:
        raise ValueError("Expected 40 sections")
    # The eighth encounter uses the clearing, never the underground reserve.
    chunks = {}
    for x in range(78393, 78406):
        for z in range(-12850, -12841):
            key = x // 16, z // 16
            if key not in chunks:
                chunks[key] = sections(Path("build/atlas/marches/atlas"), *key, atlas=True)
            for sy, cells in chunks[key].items():
                for dy in range(max(0, 76 - sy * 16), 16):
                    if cells[dy * 256 + z % 16 * 16 + x % 16]["Name"] != "minecraft:air":
                        raise ValueError(f"Obstructed sky at {x} {sy * 16 + dy} {z}")
    print("PASS night_weaver 117 open columns")


def verify_world(world):
    tag = read_nbt(gzip.decompress((world / "data/marches_economy.dat").read_bytes()))
    ledger = json.loads(tag["data"]["ledger"])
    sites = [line.split() for line in Path("src/main/resources/marches/lairs.tsv").read_text().splitlines()]
    for key, players in ledger.get("guardians", {}).items():
        slot = int(key)
        if slot not in range(10) or not players or len(set(players)) != len(players):
            raise ValueError(f"Invalid contributors for {slot}")
        if slot == 0:
            if ledger["bell"]["state"] == "SILENT":
                for player in players:
                    if not ledger["citizens"][player]["bell"]["witnessed"]:
                        raise ValueError("Missing Bell Keeper credit")
        else:
            record = ledger["moon"] if slot == 7 else ledger["sanctums"][sites[slot][0]]
            if not set(record.get("paid", [])) <= set(players):
                raise ValueError(f"Non-participant paid for {slot}")
        print("PASS contributors", slot + 1, len(players))
    keys = [site[0] for site in sites]
    for hero, citizen in ledger.get("citizens", {}).items():
        journal = citizen.get("legends", {})
        steps = journal.get("steps", {})
        readers = journal.get("readers", [])
        kept = journal.get("kept", {})
        if not steps and not readers and not kept:
            continue
        if any(key not in keys or step not in (1, 2, 3) for key, step in steps.items()):
            raise ValueError("Invalid investigation")
        if len(set(readers)) != len(readers) or set(kept.values()) - {"ROAD", "ARCHIVE"}:
            raise ValueError("Invalid or repeated archive choice")
        for key in set(readers) | set(kept):
            if steps.get(key) != 3:
                raise ValueError("Missing evidence for " + key)
            n = keys.index(key)
            if n == 0:
                if key in readers or not citizen["bell"]["paid"] or ledger["bell"]["state"] != "SILENT":
                    raise ValueError("Invalid Bell Keeper ending")
                continue
            record = ledger["moon"] if n == 7 else ledger["sanctums"][key]
            credited = ledger.get("guardians", {}).get(str(n))
            if not record.get("fallen") or (key in readers) == (hero in record.get("paid", [])):
                raise ValueError("Missing or overlapping rewards for " + key)
            if key in readers and (not credited or hero in credited):
                raise ValueError("Contributor also received late credit")
        print("PASS journal", len(steps), "investigations,", len(readers), "late,", len(kept), "kept")
    known = {row[0] for n, row in enumerate(sites) if n not in (0, 7)}
    sanctums = ledger.get("sanctums", {})
    if not set(sanctums) <= known:
        raise ValueError("Unknown sanctuary")
    for key, x, y, z, _ in sites:
        if key not in sanctums:
            continue
        record = sanctums[key]
        step = record.get("stage", 0)
        fallen = record.get("fallen", False)
        paid = record.get("paid", [])
        if (step not in range(4) or (step and not record.get("built")) or
                (fallen and step != 3) or (paid and not fallen) or len(paid) != len(set(paid))):
            raise ValueError("Invalid ritual: " + key)
        identity = uuid.UUID(bytes=hashlib.md5(("marches:guardian:" + key).encode()).digest(), version=3)
        active = sum(1 for m in nearby(world / "dimensions/lotr/middle_earth/entities", int(x), int(z))
                     if m.get("UUID") == identity.bytes and m.get("Health", 0) > 0)
        if active != int(step == 3 and not fallen):
            raise ValueError("Unexpected guardian count: " + key)
        print("PASS ritual", key, step, fallen, len(paid), active)
    state = ledger["bell"]["state"]
    moon = ledger.get("moon", {})
    stage = moon.get("stage", 0)
    fallen = moon.get("fallen", False)
    paid = moon.get("paid", [])
    if stage not in range(4) or (fallen and stage != 3) or (paid and not fallen) or len(set(paid)) != len(paid):
        raise ValueError("Inconsistent moon ritual")
    weaver = uuid.UUID(bytes=hashlib.md5(b"marches:night_weaver").digest(), version=3)
    live = sum(1 for m in nearby(world / "dimensions/lotr/middle_earth/entities", 78399, -12846)
               if m.get("UUID") == weaver.bytes and m.get("Health", 0) > 0)
    if live != int(stage == 3 and not fallen):
        raise ValueError("Unexpected weaver count")
    print("PASS moon", stage, fallen, len(paid), live)
    actors = [m for m in nearby(world / "dimensions/lotr/middle_earth/entities", 24496, -528)
              if "marches_bellkeeper" in m.get("Tags", [])]
    expected = uuid.UUID(bytes=hashlib.md5(b"marches:amon_sul:bellkeeper").digest(), version=3)
    if state not in ("SEALED", "AWAKE", "SILENT", "OCCUPIED"):
        raise ValueError(state)
    if len(actors) != int(state in ("SEALED", "AWAKE")):
        raise ValueError(f"Unexpected count for {state}: {len(actors)}")
    for actor in actors:
        if uuid.UUID(bytes=actor["UUID"]) != expected or actor["Health"] <= 0:
            raise ValueError("Keeper identity or health mismatch")
    print("PASS", world, state, len(actors))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path, nargs="*")
    verify_textures()
    verify_atlas()
    for folder in parser.parse_args().world:
        verify_world(folder)
