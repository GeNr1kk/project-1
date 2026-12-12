"""Check Moria waypoints and walkable corridors in a saved LOTR+ world, read-only."""
import argparse
from functools import lru_cache
from pathlib import Path
import sys

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_static_map import sections


def check(world):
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
    check(parser.parse_args().world)
