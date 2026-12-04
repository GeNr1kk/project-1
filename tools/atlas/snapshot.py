"""Plan, validate and freeze a dedicated-server Middle-earth bake (Minecraft 1.21.1)."""
import argparse
import gzip
import hashlib
import json
import os
import re
import struct
import sys
import zlib
from collections import defaultdict
from pathlib import Path
from zipfile import ZipFile

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_static_map import read_nbt


def plan(archive, coords, atlas, out):
    sites = defaultdict(set)
    with ZipFile(archive) as mod:
        for name in mod.namelist():
            match = re.fullmatch(r"data/lotr/city/minas_tirith/(-?\d+)_(-?\d+)\.bin", name)
            if match:
                sites["minas_tirith"].add((4847 + int(match[1]), 4136 + int(match[2])))
        # Preserve the transition from the western blueprint ridge into the surrounding foothills.
        sites["minas_tirith"].update((x,z) for x in range(4844,4847) for z in range(4132,4140))
        for name, bounds in json.loads(mod.read("data/lotr/genst/cities.json")).items():
            raw = mod.read(f"data/lotr/genst/{name}.bin")
            _, size, count = struct.unpack_from("<3i", raw, 4)
            for i in range(count):
                sites[name].add(struct.unpack_from("<ii", raw, 16 + size + 20*i))
            # Streets, open squares and natural terrain between disjoint authored pieces are also part of the save.
            sites[name].update((cx,cz) for cx in range(bounds["minChunkX"],bounds["maxChunkX"]+1)
                               for cz in range(bounds["minChunkZ"],bounds["maxChunkZ"]+1))
    markers = json.loads(coords.read_text(encoding="utf-8"))
    sizes = {"CITY": 74, "FORT": 45, "PORT": 58, "HALL": 40, "GATE": 23, "NATIVE": 96}
    for line in atlas.read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        _, kind, *names = line.split()
        if kind not in sizes:
            continue
        r = sizes[kind]
        for name in names:
            x, z = markers[name]
            sites[name].update((cx, cz) for cx in range((x-r)//16, (x+r)//16+1)
                               for cz in range((z-r)//16, (z+r)//16+1))
    out.mkdir(parents=True, exist_ok=True)
    (out / "city-plan.json").write_text(json.dumps({k: sorted(v) for k, v in sites.items()}, separators=(",", ":")))
    def order(p):
        x, z = p
        return x//32, z//32, x%32//8, z%32//8, z, x
    chunks = sorted(set.union(*sites.values()), key=order)
    (out / "city-work.txt").write_text("\n".join(f"{x} {z}" for x, z in chunks))


def chunk_record(region, folder, header, x, z, required):
    i = 4*(x%32 + z%32*32)
    offset = int.from_bytes(header[i:i+3], "big")*4096
    if not offset:
        if required:
            raise ValueError(f"Missing {folder}: {x} {z}")
        return None
    region.seek(offset)
    length = int.from_bytes(region.read(4), "big")
    codec = region.read(1)[0]
    if codec & 128:
        data = (folder / f"c.{x}.{z}.mcc").read_bytes()
    else:
        if length > header[i+3]*4096-4 or length < 2:
            raise ValueError(f"Invalid Anvil sector length at {x} {z}")
        data = region.read(length-1)
    return codec & 127, data


def validate(record, kind, x, z):
    codec, data = record
    raw = {1: gzip.decompress, 2: zlib.decompress, 3: bytes}[codec](data)
    tag = read_nbt(raw)
    if kind == "region":
        if (tag.get("Status"), tag["xPos"], tag["zPos"]) != ("minecraft:full", x, z):
            raise ValueError(f"Incomplete or displaced chunk {x}, {z}: {tag.get('Status')}")
        sections = [section for section in tag["sections"] if "block_states" in section]
        if not sections or not tag.get("Heightmaps"):
            raise ValueError(f"Missing terrain in {x}, {z}")
        for key in ("WORLD_SURFACE", "MOTION_BLOCKING"):
            heights = tag["Heightmaps"].get(key, b"")
            if len(heights) != 344:
                raise ValueError(f"Incomplete Middle-earth {key} heightmap in {x}, {z}")
        for section in sections:
            states = section["block_states"]
            count = len(states["palette"])
            if not count or count > 4096:
                raise ValueError(f"Invalid palette in {x}, {z}")
            if count > 1:
                values = 64 // max(4, (count-1).bit_length())
                if len(states["data"]) != 8*((4096+values-1)//values):
                    raise ValueError(f"Incomplete voxel array in {x}, {z} section {section['Y']}")
    elif kind == "entities":
        if tag.get("Position") != struct.pack(">ii", x, z) or not isinstance(tag.get("Entities"), list):
            raise ValueError(f"Displaced or invalid entity data in {x}, {z}")
    elif kind == "poi":
        for section in tag["Sections"].values():
            for entry in section["Records"]:
                px, _, pz = struct.unpack(">iii", entry["pos"])
                if (px // 16, pz // 16) != (x, z):
                    raise ValueError(f"Displaced point of interest in {x}, {z}")
    return tag,raw


def freeze(world, plan_path, output):
    if output.exists():
        raise ValueError(f"Choose a fresh output folder: {output}")
    output.mkdir(parents=True)
    sites = json.loads(plan_path.read_text())
    regions = defaultdict(set)
    for chunks in sites.values():
        for x, z in chunks:
            regions[x//32, z//32].add((x,z))
    dimension = world / "dimensions/lotr/middle_earth"
    manifest = []
    digests = {}
    building_chunks = set()
    markers = ("brick", "stairs", "planks", "glass_pane", "door", "lantern", "bars", "slab")
    for (rx, rz), chunks in sorted(regions.items()):
        for kind in ("region", "entities", "poi"):
            folder = dimension / kind
            name = f"r.{rx}.{rz}.mca"
            source = folder / name
            if not source.exists() and kind != "region":
                continue
            out = output / kind / name
            out.parent.mkdir(exist_ok=True)
            with source.open("rb") as src, out.open("wb+") as dst:
                header = src.read(8192)
                offsets = bytearray(8192)
                dst.write(offsets)
                for x, z in sorted(chunks):
                    record = chunk_record(src, folder, header, x, z, kind=="region")
                    if record is None:
                        continue
                    tag,raw = validate(record, kind, x, z)
                    if kind == "region":
                        digests[x,z] = hashlib.sha256(raw).digest()
                        names = (state["Name"] for section in tag["sections"] for state in section.get("block_states", {}).get("palette", []))
                        if any(any(marker in name for marker in markers) for name in names):
                            building_chunks.add((x,z))
                    codec, data = record
                    size = (len(data)+5+4095)//4096
                    slot = 4*(x%32+32*(z%32))
                    if size >= 256:
                        external = out.parent / f"c.{x}.{z}.mcc"
                        external.write_bytes(data)
                        manifest.append((f"{kind}/{external.name}",hashlib.sha256(data).hexdigest()))
                        codec |= 128
                        data, size = b"",1
                    offsets[slot:slot+4] = (dst.tell()//4096).to_bytes(3,"big")+bytes([size])
                    dst.write(struct.pack(">IB",1+len(data),codec)+data)
                    dst.write(bytes(size*4096-5-len(data)))
                dst.seek(0)
                dst.write(offsets)
            if out.stat().st_size == 8192:
                out.unlink()
            else:
                with out.open("rb") as f:
                    checksum = hashlib.file_digest(f, "sha256").hexdigest()
                manifest.append((f"{kind}/{name}",checksum))
    report = {k: {"full_chunks":len(v), "chunks_with_architecture":sum(tuple(p) in building_chunks for p in v), "sha256":hashlib.sha256(b"".join(digests[tuple(p)] for p in sorted(v))).hexdigest()}
              for k,v in sites.items()}
    (output/"coverage.json").write_text(json.dumps({"seed":817933,"unique_chunks":len(digests),"sites":report},indent=2))
    (output/"manifest.tsv").write_text("seed=817933\n"+"".join(f"{name}\t{sha}\n" for name,sha in sorted(manifest)),encoding="ascii")
    print(f"{len(digests)} FULL chunks verified, {len(sites)} sites, {len(manifest)} files")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="op",required=True)
    for command, fields in [("plan",["archive","coords","atlas","out"]),("freeze",["world","plan_path","output"])]:
        cmd=sub.add_parser(command)
        for field in fields:
            cmd.add_argument(field,type=Path)
    args=vars(parser.parse_args())
    op=args.pop("op")
    (plan if op=="plan" else freeze)(**args)
