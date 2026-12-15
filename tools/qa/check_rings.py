"""Audit 0.14 walking routes from a closed single-player save, without writing chunks."""
import argparse
from collections import deque
import gzip
import json
from pathlib import Path
import re

from check_jobs import read_nbt
from check_static_map import sections

FLOORS = {"waystone", "kingstone", "blackstone_road", "dirt_path_block", "grass_block", "dirt", "dirt_path", "stone", "gravel", "cobblestone",
          "coarse_dirt", "andesite", "stone_bricks", "podzol", "sand", "snow_block"}
AIR = {"air", "short_grass", "snow", "tall_grass"}


def tiles(world, x, z, low, high):
    for cx in range(x // 16 - 4, x // 16 + 4):
        for cz in range(z // 16 - 4, z // 16 + 4):
            try:
                chunk = sections(world, cx, cz)
            except (FileNotFoundError, ValueError):
                continue
            for dz in range(16):
                for dx in range(16):
                    def block(y):
                        if y // 16 not in chunk:
                            return "air"
                        state = chunk[y // 16][(y % 16) * 256 + dz * 16 + dx]
                        return state["Name"].split(":")[-1]
                    for y in range(low - 1, high):
                        if block(y) in FLOORS and all(block(y + d) in AIR for d in (1, 2, 3)):
                            yield cx * 16 + dx - x, y + 1, cz * 16 + dz - z


def walk(grid, points):
    def close(p, q):
        return abs(p[1] - q[1]) <= 4 and (p[0] - q[0])**2 + (p[2] - q[2])**2 <= 36

    queue = deque((p, 1, 0) for p in grid if close(p, points[0]))
    seen = {(p, 1) for p, _, _ in queue}
    while queue:
        p, stage, steps = queue.popleft()
        if close(p, points[stage]):
            stage += 1
            if stage == len(points):
                return steps
        x, y, z = p
        for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            for dy in (0, -1, 1):
                q = x + dx, y + dy, z + dz
                if q in grid and (q, stage) not in seen:
                    seen.add((q, stage))
                    queue.append((q, stage, steps + 1))
    raise ValueError(f"No continuous route through {points}")


def check(world):
    tag = read_nbt(gzip.decompress((world / "data/marches_economy.dat").read_bytes()))
    data = json.loads(tag["data"]["ledger"])
    source = Path(__file__).resolve().parents[2] / "src/main/java/ru/middleearth/marches/Rings.java"
    table = source.read_text(encoding="utf-8").split("SITES={")[1].split("};")[0]
    sites = [tuple(map(int, xyz)) for xyz in re.findall(r"\{(-?\d+),(\d+),(-?\d+)\}", table)]
    if len(sites) != 15:
        raise ValueError("Expected five markers in each of three routes")
    for i, key in enumerate(("bree", "halls", "ford")):
        town = data["towns"][key]
        points = sites[i*5:i*5+5]
        heights = [p[1] for p in points]
        grid = set(tiles(world, town["x"], town["z"], min(heights)-10, max(heights)+10))
        length = walk(grid, points)
        print("PASS", key, "steps through all five search areas", length)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    check(parser.parse_args().world)
