"""Restore original rock beneath clipped Minas Tirith construction and blend its western approach."""
import json
import math
import struct
import zlib
from collections import defaultdict
from pathlib import Path
from zipfile import ZipFile

from minas import sections


def write_foundations(world, jar, fixes, output):
    anchors = {tuple(map(int, row.split()[:3])) for row in fixes.read_text().splitlines()}
    columns = defaultdict(dict)
    for ax, _, az in anchors:
        for x in range(ax-48, ax+49):
            for z in range(az-48, az+49):
                distance = math.hypot(x-ax, z-az)
                if distance >= 48:
                    continue
                chunk = columns[x//16,z//16]
                chunk[x,z] = min(distance, chunk.get((x,z), distance))
    rocks = {"minecraft:"+name for name in ("stone","dirt","grass_block","gravel","sand","sandstone",
             "snow_block","coal_ore","iron_ore","gold_ore","redstone_ore","lapis_ore","emerald_ore","diamond_ore")}
    rocks.add("lotr:gondor_rock")
    empty = {"minecraft:air", "minecraft:cave_air", "minecraft:water", "minecraft:short_grass", "minecraft:snow"}
    prefix = "data/lotr/city/minas_tirith/"
    total = 0
    with ZipFile(jar) as mod, output.open("w", encoding="ascii") as spans:
        palette = json.loads(mod.read(prefix + "palette.json"))
        material = [state["Name"] if state["Name"] in rocks else None for state in palette]
        for (cx,cz), points in sorted(columns.items()):
            saved = sections(world, cx, cz)
            source_x = max(cx, 4847)
            blueprint = zlib.decompress(mod.read(prefix + f"{source_x-4847}_{cz-4136}.bin"))
            ids = [n for (n,) in struct.iter_unpack(">H", blueprint)]
            for (x,z), distance in points.items():
                slot = z%16*16+x%16
                src_slot = z%16*16+max(x,77552)%16
                source = [material[ids[i]] for i in range(src_slot,65536,256)]
                top = max((64+i for i, name in enumerate(source) if name), default=63)
                if top < 64:
                    continue
                current = [saved[y//16][y%16*256+slot]["Name"] for y in range(64,320)]
                ground = max((64+i for i, name in enumerate(current) if name in rocks), default=63)
                t = min(1.0, max(0.0, (distance-4)/44))
                weight = 1-t*t*(3-2*t)
                ceiling = min(top, round(ground + weight * max(0, top-ground)))
                first, previous = 64, None
                for y in range(64,ceiling+2):
                    name = source[y-64] if y <= ceiling and (y > ground or distance <= 4) and current[y-64] in empty else None
                    if name == previous:
                        continue
                    if previous:
                        print(x,first,z,y-1,previous,file=spans)
                        total += y-first
                    first,previous = y,name
    print(f"{total} blueprint foundation blocks to restore")


if __name__ == "__main__":
    import sys
    write_foundations(*(Path(arg) for arg in sys.argv[1:]))
