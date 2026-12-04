"""Check an installed, unopened city snapshot against its release manifest."""
import argparse
import hashlib
from pathlib import Path


def verify(snapshot, world):
    root = world / "dimensions/lotr/middle_earth"
    lines = (snapshot / "manifest.tsv").read_text().splitlines()
    if lines.pop(0) != "seed=817933" or not lines:
        raise ValueError("Missing canonical atlas manifest")
    for line in lines:
        name, expected = line.split("\t")
        with (root / name).open("rb") as file:
            actual = hashlib.file_digest(file, "sha256").hexdigest()
        if actual != expected:
            raise ValueError(f"Snapshot hash mismatch: {world.name}/{name}")
    print(f"{world.name}: {len(lines)} verified Anvil files")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("snapshot", type=Path)
    parser.add_argument("world", type=Path)
    args = parser.parse_args()
    verify(args.snapshot, args.world)
