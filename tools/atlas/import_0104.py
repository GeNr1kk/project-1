"""Restore the team's frozen 0.10.4 atlas into a clean checkout. Python 3.11+."""
import argparse
from hashlib import file_digest, sha256
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile
from shutil import copyfileobj

JAR = "middle-earth-marches-0.10.4.jar"
PROFILE_SHA = "6873f4706901f200a09cfd0ac6fea4d883b5a6d1af96756b129a9680bd82c260"
JAR_SHA = "b478786b192bd8370d65b0c1fb3b38ea0e60de9292bac88fbe89a46340bdd47d"
MANIFEST_SHA = "cfd20da3a8814abf1f1589eb3d6a77b74a876b871c2a6f2920aad0db17effefd"
PREFIX = "marches/atlas/"


def digest(path):
    with path.open("rb") as stream:
        return file_digest(stream, "sha256").hexdigest()


def check(condition, message):
    if not condition:
        raise SystemExit(message)


def verify(folder):
    data = (folder / "manifest.tsv").read_bytes()
    check(sha256(data).hexdigest() == MANIFEST_SHA, "Unknown atlas manifest")
    seed, *rows = data.decode().splitlines()
    check(seed == "seed=817933" and len(rows) == 784, "Wrong atlas version")
    for row in rows:
        name, expected = row.split("\t")
        check(digest(folder / name) == expected, f"Invalid atlas file: {name}")
    check((folder / "coverage.json").is_file(), "Missing coverage.json")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, nargs="?", help="Original 0.10.4 profile ZIP or JAR")
    args = parser.parse_args()
    build = Path(__file__).resolve().parents[2] / "build"
    target = build / "atlas"
    if args.source is None:
        verify(target / PREFIX)
    else:
        check(not target.exists(), "build/atlas already exists. Run without arguments to verify it.")
        source = args.source.resolve(strict=True)
        checksum = digest(source)
        check(checksum in (PROFILE_SHA, JAR_SHA), "Expected the exact 0.10.4 release ZIP or JAR")
        build.mkdir(exist_ok=True)
        with TemporaryDirectory(dir=build) as tmp:
            jar = source
            if checksum == PROFILE_SHA:
                jar = Path(tmp) / JAR
                with ZipFile(source) as z, z.open("overrides/mods/" + JAR) as src, jar.open("xb") as dst:
                    copyfileobj(src, dst, 1024 * 1024)
                check(digest(jar) == JAR_SHA, "Invalid nested JAR")
            stage = Path(tmp) / "atlas"
            with ZipFile(jar) as z:
                for name in z.namelist():
                    if name.startswith(PREFIX):
                        z.extract(name, stage)
            verify(stage / PREFIX)
            check(not target.exists(), "Atlas appeared during import")
            stage.rename(target)
    print("OK: 784 atlas files verified, seed 817933")


if __name__ == "__main__":
    main()
