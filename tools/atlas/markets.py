"""Find level public work areas on the baked atlas, without loading any game chunks."""
import argparse
import json
import sys
from collections import deque
from functools import lru_cache
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_static_map import sections

SNAPSHOT = Path("build/atlas/marches/atlas")
RESOURCE = Path("src/main/resources/marches")
SPECIAL = {"west_gate", "dimrill_dale", "minas_tirith", "helms_deep"}
FLOORS = {"stone", "andesite", "granite", "diorite", "dirt", "dirt_path", "dirt_path_block",
          "grass_block", "gravel", "coarse_dirt", "cobblestone", "sand", "sandstone", "bricks",
          "blue_rock", "mordor_rock", "packed_ice", "snow_block", "red_sand", "terracotta", "packed_mud", "podzol", "blackstone"}


@lru_cache(maxsize=8)
def read(x, z):
    try:
        return sections(SNAPSHOT, x, z, atlas=True)
    except (FileNotFoundError, ValueError):
        return {}


def cells(x, z, radius):
    result = {}
    for i in range(-radius, radius+1):
        for j in range(-radius, radius+1):
            cx, cz = x+i, z+j
            chunk = read(cx//16, cz//16)
            base = cz % 16 * 16 + cx % 16
            air = 0
            for y in range(312, 43, -1):
                if y//16 not in chunk:
                    continue
                name = chunk[y//16][base + y % 16 * 256]["Name"].split(":")[1]
                if name == "air":
                    air += 1
                    continue
                if air >= 2 and (name in FLOORS or name.endswith(("_bricks", "_planks", "_sandstone"))):
                    result[i, y+1, j] = name
                air = 0
    return result


def survey(x, z, radius=9):
    floor = cells(x, z, radius)
    def rank(pos):
        i, y, j = pos
        return (i*i+j*j + (0 if "path" in floor[pos] or "brick" in floor[pos] else 8), -y, i, j)
    for root in sorted(floor, key=rank)[:500]:
        seen = {root}
        queue = deque([root])
        points = [root]
        while queue:
            i, y, j = queue.popleft()
            if all((i-a)**2+(j-b)**2 >= 9 for a, _, b in points):
                points.append((i, y, j))
                if len(points) == 5:
                    return [(x+a, h, z+b) for a, h, b in points]
            for u, v in ((1,0), (0,1), (-1,0), (0,-1)):
                for dy in ([0] if radius == 9 else [0, 1, -1]):
                    pos = (i+u, y+dy, j+v)
                    if pos in floor and pos not in seen:
                        seen.add(pos)
                        queue.append(pos)
                        break
    return None


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Compare the packaged survey without rewriting it")
    args = parser.parse_args()
    if not (SNAPSHOT/"manifest.tsv").is_file():
        raise SystemExit("Build the static atlas before running this survey")
    markers = json.loads(Path("tools/atlas/waypoints.json").read_text())
    result = ["# id market(x y z) farm/mining masonry mill/kitchen smithy"]
    missing = []
    for row in (RESOURCE/"atlas.tsv").read_text(encoding="utf8").splitlines():
        if not row or row.startswith("#"):
            continue
        culture, kind, *towns = row.split()
        if kind in {"RUIN", "VILLAGE"}:
            continue
        for town in towns:
            if town in SPECIAL or town not in markers:
                continue
            sites = survey(*markers[town]) or survey(*markers[town], radius=18)
            if sites:
                result.append(town + " " + " ".join(str(n) for p in sites for n in p))
            else:
                missing.append(town)
    print("Anchored", len(result)-1, "on-site survey required", missing)
    if missing or len(result) == 1:
        raise SystemExit("Incomplete survey")
    output = RESOURCE/"markets.tsv"
    if args.check:
        if output.read_text(encoding="utf8").splitlines() != result:
            raise SystemExit("Market coordinates differ from the baked atlas")
    else:
        output.write_text(chr(10).join(result)+chr(10), encoding="utf8")
