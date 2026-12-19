"""Read-only check for the 0.18 companies in a local profile."""
from pathlib import Path
import hashlib
import json
import sys
from zipfile import ZipFile


def check(profile, candidate=None):
    mods = profile / "mods"
    packs = profile / "resourcepacks"
    jars = sorted(mods.glob("*.jar"))
    if any("probe" in jar.name.lower() for jar in jars):
        raise RuntimeError("Test probe in player profile")
    if candidate is None:
        [marches] = [*mods.glob("middle-earth-marches-*.jar"), *mods.glob("LOTR-Middle-earth-Marches-*.jar")]
    else:
        marches = candidate
    modules = [marches]
    artwork = atlas = marches
    lang = "marches"
    if marches.name.startswith("LOTR-Middle-earth-Marches-"):
        import tomllib
        versions = {}
        for jar in marches.parent.glob("*.jar"):
            if not jar.name.startswith("LOTR-"):continue
            with ZipFile(jar) as z:
                descriptor = tomllib.loads(z.read("META-INF/neoforge.mods.toml").decode())
                entry = descriptor["mods"][0]
                mid = entry["modId"]
                if not mid.startswith("marches"):
                    continue
                assert mid not in versions, mid
                versions[mid] = (entry["version"], jar)
                if mid=="marches":
                    deps = descriptor["dependencies"]["marches"]
        version, core = versions["marches"]
        assert core == marches
        for dep in deps:
            if dep["modId"].startswith("marches_"):
                current, jar = versions[dep["modId"]]
                assert current == version and dep["versionRange"] == f"[{version}]"
                modules.append(jar)
        assert {jar for _,jar in versions.values()} == set(modules)
        artwork = versions["marches_art"][1]
        atlas = versions["marches_atlas"][1]
        lang = "marches_art"
    [lotr] = [jar for jar in jars if jar.name.startswith("lotr-")]
    [millenaire] = mods.glob("millenaire-*.jar")
    pack = packs / "LOTR-Plus-Soft32.zip"
    for path in [*modules, lotr, millenaire, pack]:
        with path.open("rb") as stream:
            print(path.name, hashlib.file_digest(stream, "sha256").hexdigest())
    with ZipFile(pack) as art, ZipFile(marches) as mod, ZipFile(lotr) as base, ZipFile(artwork) as assets, ZipFile(atlas) as regions:
        assert art.testzip() is None
        assert len([x for x in regions.namelist() if x.endswith(".mca")]) == 784
        assert not any("GateProbe" in x for x in mod.namelist())
        languages = [json.loads(assets.read(f"assets/{lang}/lang/{code}.json"))
                     for code in ["en_us", "ru_ru"]]
        prefix = "data/marches/neoforge/biome_modifier/"
        textures = set()
        for key in ("olog_breaker", "morgul_stalker", "isengard_warg",
                    "white_hand_rider", "white_hand_vanguard", "rhun_axeman"):
            assert all(lang["entity.marches." + key] for lang in languages)
            png = assets.read("assets/marches/textures/entity/" + key + ".png")
            assert png.startswith(bytes.fromhex("89504e470d0a1a0a"))
            assert int.from_bytes(png[16:20], "big") == (128 if key == "isengard_warg" else 64)
            assert int.from_bytes(png[20:24], "big") == 64
            textures.add(png)
            assert json.loads(mod.read(f"data/marches/loot_table/entities/{key}.json"))["pools"]
            if key == "white_hand_rider":
                assert prefix + key + ".json" not in mod.namelist()
                continue
            rule = json.loads(mod.read(prefix + key + ".json"))
            spawn, = rule["spawners"]
            assert spawn["type"] == "marches:" + key and spawn["maxCount"] == 1
            assert rule["biomes"]
            for biome in rule["biomes"]:
                name = biome.removeprefix("lotr:")
                assert f"data/lotr/worldgen/biome/{name}.json" in base.namelist()
        assert len(textures) == 6
        for old in ("ash_weaver", "slag_mite", "cinder_heart"):
            assert prefix + old + ".json" not in mod.namelist()
    print("PASS companies, loot, biomes, locales, resources, map count")


if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Enable Python assertions")
    check(Path(sys.argv[1]), Path(sys.argv[2]) if len(sys.argv) == 3 else None)
