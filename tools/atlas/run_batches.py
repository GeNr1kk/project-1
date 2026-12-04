"""Resume a city bake from Anvil records and restart the server between bounded batches."""
import argparse
import gzip
import subprocess
import zlib
from collections import defaultdict
from pathlib import Path

from snapshot import chunk_record


def missing(folder, coords):
    regions = defaultdict(list)
    for x, z in coords:
        regions[x // 32, z // 32].append((x, z))
    remaining = []
    for (rx, rz), points in regions.items():
        file = folder / f"r.{rx}.{rz}.mca"
        if not file.exists():
            remaining.extend(points)
            continue
        with file.open("rb") as src:
            header = src.read(8192)
            for x, z in points:
                record = chunk_record(src, folder, header, x, z, False)
                if record:
                    codec, data = record
                    raw = {1: gzip.decompress, 2: zlib.decompress, 3: bytes}[codec](data)
                    if b"\x08\x00\x06Status\x00\x0eminecraft:full" in raw:
                        continue
                remaining.append((x, z))
    return remaining


def run(server, world, plan, java, args, size):
    coords = [tuple(map(int, row.split())) for row in plan.read_text().splitlines()]
    folder = server / world / "dimensions/lotr/middle_earth/region"
    todo = missing(folder, coords)
    print(f"{len(coords)-len(todo)}/{len(coords)} already on disk", flush=True)
    start = 0
    while start < len(todo):
        batch = todo[start:start+size]
        (server / "city-work.txt").write_text("\n".join(f"{x} {z}" for x,z in batch))
        log = server / f"atlas-resume-{start}.log"
        with log.open("wb") as output:
            result = subprocess.run([java, "-Xms512M", "-Xmx6G", "-XX:ActiveProcessorCount=6",
                                     "-XX:+ExitOnOutOfMemoryError", "@"+args, "--world", world, "nogui"],
                                    cwd=server, input=b"bakeall\n", stdout=output, stderr=subprocess.STDOUT)
        messages = log.read_text(errors="replace")
        if result.returncode or "CITY_BAKE_FINISHED" not in messages:
            if size > 64 and ("OutOfMemoryError" in messages or "os::commit_memory" in messages):
                size //= 2
                print(f"Retrying batch in groups of {size}", flush=True)
                continue
            raise RuntimeError(f"Server stopped before completing batch. See {log}")
        incomplete = missing(folder, batch)
        if incomplete:
            raise RuntimeError(f"Missing {len(incomplete)} saved chunks after shutdown, first {incomplete[0]}")
        start += len(batch)
        print(f"{len(coords)-len(todo)+start}/{len(coords)} saved", flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("server", "world", "plan", "java", "args"):
        parser.add_argument(name)
    parser.add_argument("--size", type=int, default=2048)
    options = parser.parse_args()
    if options.size < 1:
        parser.error("size must be positive")
    run(Path(options.server), options.world, Path(options.plan), options.java, options.args, options.size)
