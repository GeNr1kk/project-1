"""Compare every architectural block and its orientation across the Minas Tirith blueprint."""
import argparse
import re
import struct
import sys
import zlib
from collections import Counter, defaultdict
from functools import lru_cache
from pathlib import Path
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from atlas.minas import construction
from check_static_map import read_nbt


def chunk(region, x, z):
    slot = 4 * (x % 32 + 32 * (z % 32))
    offset = int.from_bytes(region[slot:slot+3], "big") * 4096
    if not offset or region[offset+4] != 2:
        raise ValueError(f"Missing or unsupported chunk at {x}, {z}")
    length = int.from_bytes(region[offset:offset+4], "big")
    return region[offset+5:offset+4+length]


def sections(record):
    return {s["Y"]: s["block_states"] for s in read_nbt(zlib.decompress(record))["sections"] if "block_states" in s}


@lru_cache(None)
def architectural(name):
    return construction(name) or name in {"minecraft:dirt_path", "minecraft:cobblestone", "minecraft:gravel"}


def values(section):
    if section is None:
        return [None] * 4096
    palette = []
    for state in section["palette"]:
        name = state["Name"]
        properties = dict(state.get("Properties", {}))
        if "door" in name:
            properties.pop("open", None)
            properties.pop("powered", None)
        if name == "minecraft:furnace":
            properties.pop("lit", None)
        palette.append((name, tuple(sorted(properties.items()))) if architectural(name) else None)
    if len(palette) == 1:
        return palette * 4096
    bits = max(4, (len(palette)-1).bit_length())
    count = 64 // bits
    words = struct.unpack(f">{len(section['data'])//8}Q", section["data"])
    return [palette[(words[i//count] >> ((i%count)*bits)) & ((1<<bits)-1)] for i in range(4096)]


def compare(before, after, lotr):
    groups = defaultdict(list)
    with ZipFile(lotr) as mod:
        for name in mod.namelist():
            match = re.fullmatch(r"data/lotr/city/minas_tirith/(-?\d+)_(-?\d+)\.bin", name)
            if match:
                x, z = 4847 + int(match[1]), 4136 + int(match[2])
                groups[x//32, z//32].append((x,z))
    changed, underground_gravel, checked = Counter(), 0, 0
    with ZipFile(before) as baseline:
        root, = [n[:-len("level.dat")] for n in baseline.namelist() if n.endswith("/level.dat")]
        for (rx,rz), points in groups.items():
            file = f"dimensions/lotr/middle_earth/region/r.{rx}.{rz}.mca"
            old, new = baseline.read(root+file), (after/file).read_bytes()
            for x,z in points:
                checked += 1
                a,b = chunk(old,x,z),chunk(new,x,z)
                if a == b:
                    continue
                first,second = sections(a),sections(b)
                for y in first.keys() | second.keys():
                    if first.get(y) == second.get(y):
                        continue
                    for u,v in zip(values(first.get(y)),values(second.get(y))):
                        if u == v:
                            continue
                        # The LOTR city blueprint begins at Y=64. Below it, distinguish
                        # changes to natural gravel from changes to buildings or roads.
                        if y < 4 and {u,v} == {("minecraft:gravel", ()), None}:
                            underground_gravel += 1
                        else:
                            changed[u,v] += 1
    print(f"chunks={checked} changed architectural blocks={sum(changed.values())} {dict(changed)}")
    print(f"natural gravel changes below blueprint Y=64: {underground_gravel}")
    if checked != 4012 or changed:
        raise SystemExit(1)


if __name__ == "__main__":
    args = argparse.ArgumentParser(description=__doc__)
    for name in ("before", "after", "lotr"):
        args.add_argument(name, type=Path)
    compare(**vars(args.parse_args()))
