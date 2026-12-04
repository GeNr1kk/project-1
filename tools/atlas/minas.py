"""Compare construction materials throughout the original LOTR DL Minas Tirith blueprint."""
import argparse
import json
import re
import struct
import sys
import zlib
from collections import Counter
from pathlib import Path
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_static_map import sections


def construction(name):
    markers = ("brick", "slab", "stairs", "planks", "fence", "bars", "glass", "door", "wool",
               "terracotta", "bookshelf", "carpet", "torch", "chest", "bed", "lamp", "pressure_plate")
    fixtures = {"minecraft:anvil", "minecraft:cauldron", "minecraft:crafting_table",
                "minecraft:enchanting_table", "minecraft:flower_pot", "minecraft:furnace",
                "minecraft:hopper", "minecraft:jukebox", "minecraft:ladder", "minecraft:rail",
                "lotr:gondor_smooth_stone"}
    return any(marker in name for marker in markers) or name in fixtures


def audit(world, archive, fixes, report):
    checked = chunks = 0
    missing = Counter()
    prefix = "data/lotr/city/minas_tirith/"
    with ZipFile(archive) as mod, fixes.open("w", encoding="ascii") as output:
        palette = json.loads(mod.read(prefix + "palette.json"))
        materials = {i: state for i, state in enumerate(palette) if construction(state["Name"])}
        for file in mod.namelist():
            match = re.fullmatch(prefix + r"(-?\d+)_(-?\d+)\.bin", file)
            if not match:
                continue
            cx, cz = 4847 + int(match[1]), 4136 + int(match[2])
            saved = sections(world, cx, cz)
            data = zlib.decompress(mod.read(file))
            if len(data) != 131072:
                raise ValueError(f"Invalid Minas Tirith blueprint chunk {cx}, {cz}")
            for index, (entry,) in enumerate(struct.iter_unpack(">H", data)):
                state = materials.get(entry)
                if state is None:
                    continue
                y = 64 + index // 256
                checked += 1
                if saved[y // 16][index % 4096]["Name"] == state["Name"]:
                    continue
                missing[state["Name"]] += 1
                block = state["Name"]
                properties = state.get("Properties")
                if properties:
                    block += "[" + ",".join(f"{k}={v}" for k, v in properties.items()) + "]"
                print(cx*16 + index%16, y, cz*16 + index%256//16, block, file=output)
            chunks += 1
    if chunks != 4012 or not checked:
        raise ValueError("Incomplete Minas Tirith blueprint")
    result = {"chunks": chunks, "construction_blocks": checked, "different_materials": dict(missing)}
    report.write_text(json.dumps(result, indent=2))
    print(f"{chunks} blueprint chunks, {checked} construction blocks, {sum(missing.values())} differences")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("world", "archive", "fixes", "report"):
        parser.add_argument(name, type=Path)
    audit(**vars(parser.parse_args()))
