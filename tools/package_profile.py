"""Create a local CurseForge import profile. Third-party mod files resolve by project/file ID."""
import json
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZIP_STORED, ZipFile

root = Path(__file__).resolve().parents[1]
version = "0.10.0-pilot.15"
jar = root / "build" / "libs" / f"middle-earth-marches-{version}.jar"
manifest = {
    "manifestType": "minecraftModpack",
    "manifestVersion": 1,
    "name": "Тракты Средиземья",
    "version": version,
    "author": "Marches",
    "minecraft": {
        "version": "1.21.1",
        "modLoaders": [{"id": "neoforge-21.1.250", "primary": True}],
    },
    "files": [
        {"projectID": 1769233, "fileID": 9474260, "required": True},
        {"projectID": 270871, "fileID": 9632242, "required": True},
    ],
    "overrides": "overrides",
}
with ZipFile(jar) as mod:
    if "marches/atlas/manifest.tsv" not in mod.namelist():
        raise ValueError("The city snapshot is missing. Run tools/atlas/bake.ps1 before packaging the profile.")
    assert "META-INF/neoforge.mods.toml" in mod.namelist()
    assert "ru/middleearth/marches/Marches.class" in mod.namelist()
    assert not any(p.startswith(("qa/", "org/millenaire/", "lotr/")) for p in mod.namelist())
out = jar.with_name(f"Marches-CurseForge-{version}.zip")
with ZipFile(out, "w", ZIP_DEFLATED) as profile:
    profile.writestr("manifest.json", json.dumps(manifest, ensure_ascii=False, indent=2))
    profile.write(jar, f"overrides/mods/{jar.name}", compress_type=ZIP_STORED)
with ZipFile(out) as profile:
    assert profile.testzip() is None
    with profile.open(f"overrides/mods/{jar.name}") as embedded, jar.open("rb") as source:
        while chunk := source.read(1024 * 1024):
            if embedded.read(len(chunk)) != chunk:
                raise ValueError("Embedded JAR differs from the build output")
        if embedded.read(1):
            raise ValueError("Embedded JAR contains trailing data")
print(out.name)
