"""Check Moria waypoints and walkable corridors in a saved LOTR+ world, read-only."""
import argparse
from functools import lru_cache
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_static_map import sections


def check(world, halls=False):
    @lru_cache(maxsize=12)
    def column(cx, cz):
        return sections(world, cx, cz)

    def name(x, y, z):
        states = column(x // 16, z // 16)[y // 16]
        return states[(y % 16) * 256 + (z % 16) * 16 + x % 16]["Name"]

    def check_air(x, y, z):
        for height in (y, y + 1):
            if name(x, height, z) != "minecraft:air":
                raise ValueError(f"Obstruction at {x}, {height}, {z}")

    for y in (88, 63, 38, 15):
        check_air(43520, y, 18048)
        if name(43520, y - 1, 18048) != "lotr:dwarven_bricks":
            raise ValueError(f"Missing central Moria floor at Y={y}")
    print("PASS central Moria at Y=88, 63, 38, 15")

    if halls:
        for i in range(12):
            x = 43520 - 13 + 2 * (i % 6) + (5 if i % 6 >= 3 else 0)
            z = 18048 + (-9 if i < 6 else 6)
            side = 1 if i < 6 else -1
            for dz in (0, side):
                if name(x, 63, z + dz) != "minecraft:blue_bed":
                    raise ValueError(f"Missing bunk {i}")
            check_air(x, 63, z + 2 * side)
        for x in (43507, 43511, 43519, 43523):
            if name(x, 15, 18040) != "minecraft:deepslate_iron_ore":
                raise ValueError(f"Missing mine at {x}")
            if name(x, 38, 18040) != "minecraft:blast_furnace":
                raise ValueError(f"Missing forge at {x}")
        for x in (43507, 43511):
            if name(x, 15, 18054) != "minecraft:stonecutter" or name(x, 88, 18054) != "minecraft:smoker":
                raise ValueError(f"Missing stonecutter or kitchen at {x}")
        for x in (43507, 43511, 43515):
            if name(x, 88, 18040) != "minecraft:chest":
                raise ValueError(f"Missing depot at {x}")
        print("PASS 12 bunks, 12 stations and 3 depots")
    for key, gate, offset, hall, direction in [
        ("west_gate", (41536, 117, 18368), 2, (41702, 18380), (0, 1)),
        ("dimrill_dale", (47040, 81, 17216), -2, (46518, 17728), (-1, 0)),
    ]:
        x, y, z = gate
        for i in (0, offset):
            check_air(x + i, y, z)
            if name(x + i, y - 1, z) in ("minecraft:air", "minecraft:lava", "minecraft:water"):
                raise ValueError(f"Unsafe gate at {x+i}, {y}, {z}")
        dx, dz = direction
        for along in range(-2, 18):
            for across in range(-2, 3):
                x = hall[0] + along * dx + across * dz
                z = hall[1] + along * dz - across * dx
                check_air(x, 88, z)
                if name(x, 87, z) not in ("lotr:dwarven_bricks", "lotr:dwarven_carved_bricks"):
                    raise ValueError(f"Unexpected floor at {x}, 87, {z}")
        print(f"PASS {key} gate, guide and 100 corridor positions")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    parser.add_argument("--halls", action="store_true", help="require intact central settlement after first visit")
    args = parser.parse_args()
    check(args.world, args.halls)
