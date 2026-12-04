"""Install a verified, player-free release world as a separate single-player save."""
import argparse
import gzip
import shutil
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZIP_DEFLATED, ZipFile

from snapshot import read_nbt
from verify_install import verify


def install(source, snapshot, saves, archive):
    title = "Средиземье — города"
    final = saves / title
    if final.exists() or archive.exists():
        raise FileExistsError("The release save or archive already exists")
    verify(snapshot, source)
    with TemporaryDirectory(dir=saves) as temporary:
        world = Path(temporary) / title
        shutil.copytree(source, world, ignore=shutil.ignore_patterns("session.lock", "playerdata", "stats", "advancements"))
        for level in world.glob("level.dat*"):
            if level.name not in ("level.dat", "level.dat_old"):
                continue
            raw = gzip.decompress(level.read_bytes())
            old = read_nbt(raw)["Data"]["LevelName"].encode()
            def field(name):
                return b"\x08\x00\x09LevelName" + len(name).to_bytes(2, "big") + name
            if raw.count(field(old)) != 1:
                raise ValueError("Ambiguous level name")
            updated = raw.replace(field(old), field(title.encode()))
            if read_nbt(updated)["Data"]["LevelName"] != title:
                raise ValueError("Renaming the level failed")
            level.write_bytes(gzip.compress(updated, mtime=0))
        verify(snapshot, world)
        with ZipFile(archive, "x", ZIP_DEFLATED, compresslevel=1) as output:
            for file in sorted(world.rglob("*")):
                if file.is_file():
                    output.write(file, file.relative_to(world.parent))
        with ZipFile(archive) as output:
            if output.testzip() or f"{title}/level.dat" not in output.namelist():
                raise ValueError("Save archive integrity check failed")
        world.rename(final)
    print(final)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for arg in ("source", "snapshot", "saves", "archive"):
        parser.add_argument(arg, type=Path)
    args = parser.parse_args()
    install(**vars(args))
