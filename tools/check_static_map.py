"""Compare saved city chunks from two Minecraft 1.21.1 worlds against installed LOTR DL."""
import argparse
import gzip
import io
import json
import struct
import zlib
from pathlib import Path
from zipfile import ZipFile


def read_nbt(data):
    stream = io.BytesIO(data)

    def number(fmt):
        return struct.unpack(">" + fmt, stream.read(struct.calcsize(">" + fmt)))[0]

    def string():
        return stream.read(number("H")).decode("utf-8", errors="replace")

    def value(tag):
        if 1 <= tag <= 6:
            return number(("b", "h", "i", "q", "f", "d")[tag - 1])
        if tag == 8:
            return string()
        if tag == 9:
            child = number("B")
            return [value(child) for _ in range(number("i"))]
        if tag == 10:
            fields = {}
            while child := number("B"):
                name = string()
                fields[name] = value(child)
            return fields
        if tag in (7, 11, 12):
            return stream.read(number("i") * {7: 1, 11: 4, 12: 8}[tag])
        raise ValueError(f"Unknown NBT tag {tag}")

    root = number("B")
    string()
    return value(root)


def sections(world, cx, cz, *, atlas=False):
    folder = world / ("region" if atlas else "dimensions/lotr/middle_earth/region")
    with (folder / f"r.{cx // 32}.{cz // 32}.mca").open("rb") as region:
        region.seek(4 * (cx % 32 + cz % 32 * 32))
        sector = int.from_bytes(region.read(3), "big")
        if not sector:
            raise ValueError(f"Explore chunk {cx}, {cz} in {world} first")
        region.seek(sector * 4096)
        size = int.from_bytes(region.read(4), "big")
        codec = region.read(1)[0]
        data = (folder / f"c.{cx}.{cz}.mcc").read_bytes() if codec & 128 else region.read(size - 1)
    nbt = read_nbt({1: gzip.decompress, 2: zlib.decompress, 3: bytes}[codec & 127](data))
    if nbt["Status"] != "minecraft:full":
        raise ValueError(f"Incomplete chunk {cx}, {cz}: {nbt['Status']}")
    result = {}
    for section in nbt["sections"]:
        states = section.get("block_states")
        if not states:
            continue
        palette = states["palette"]
        if len(palette) == 1:
            result[section["Y"]] = [palette[0]] * 4096
        else:
            bits = max(4, (len(palette) - 1).bit_length())
            entries = 64 // bits
            words = [w for (w,) in struct.iter_unpack(">Q", states["data"])]
            result[section["Y"]] = [palette[(words[i // entries] >> (i % entries * bits)) & ((1 << bits) - 1)]
                                    for i in range(4096)]
    return result


def check_worlds(first, second, archive, cities_only=False):
    points = [(78016, 66240), (78032, 66240), (40904, 49160)]
    if not cities_only:
        points.append((1344, 64))  # The growing village of Bywater is outside the city snapshot.
    verified = 0
    with ZipFile(archive) as mod:
        prefix = "data/lotr/city/minas_tirith/"
        palette = json.loads(mod.read(prefix + "palette.json"))
        for x, z in points:
            cx, cz = x // 16, z // 16
            saved = sections(first, cx, cz)
            if saved != sections(second, cx, cz):
                raise ValueError(f"Block states differ at chunk {cx}, {cz}")
            if x in (78016, 78032):
                raw = zlib.decompress(mod.read(prefix + f"{cx - 4847}_{cz - 4136}.bin"))
                for i, (index,) in enumerate(struct.iter_unpack(">H", raw)):
                    expected = palette[index]["Name"]
                    if expected == "minecraft:air":
                        continue
                    y = 64 + i // 256
                    actual = saved[y // 16][(y % 16) * 256 + i % 256]["Name"]
                    if actual != expected:
                        raise ValueError(f"{cx},{cz} at voxel {i}: expected {expected}, got {actual}")
                    verified += 1
    print(f"Identical saved block states in {len(points)} chunks; {verified} native Minas Tirith blocks verified.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("first_world", type=Path)
    parser.add_argument("second_world", type=Path)
    parser.add_argument("lotr_jar", type=Path)
    parser.add_argument("--cities-only", action="store_true")
    args = parser.parse_args()
    check_worlds(args.first_world, args.second_world, args.lotr_jar, args.cities_only)
