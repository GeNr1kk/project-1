"""Cross-check a closed Middle-earth save against the native Millénaire registry."""
import argparse
import gzip
import json
import struct
from pathlib import Path
from uuid import UUID
from hashlib import md5

from check_jobs import read_nbt


HOMES = {
    "housing": [(x, 195, 66123) for x in (78001, 78005, 78007)],
    "gate_homes": [(x, 78, 66294) for x in (78267, 78270, 78272)],
    "north_homes": [(78284, 74, 66088)],
    "south_homes": [(x, 78, 66307) for x in (78242, 78240, 78237)],
    "artisan_homes": [(x, 161, 66263) for x in (78149, 78151, 78153)],
}


def courts(city="minas"):
    prefix = {"minas": "mt", "edoras": "ed"}[city]
    path = Path(__file__).resolve().parents[2] / f"src/main/resources/marches/{city}_courts.tsv"
    for row in path.read_text(encoding="utf8").splitlines():
        fields = row.split("\t")
        if len(fields) != 19:
            raise ValueError(f"Invalid survey row {row}")
        name, slot, _, job = fields[:4]
        yield name, f"{prefix}_{name}_{slot}", job, [tuple(map(int, fields[i:i+3])) for i in range(4, 19, 3)]


def key(name):
    return UUID(bytes=md5(name.encode("utf8")).digest(), version=3).bytes


def check(world):
    def read(path):
        return read_nbt(gzip.decompress((world / path).read_bytes()))["data"]

    towns = json.loads(read("data/marches_economy.dat")["ledger"])["towns"]
    saved = read("dimensions/lotr/middle_earth/data/millenaire_villages.dat")["villages"]
    villages = {v["id"]: v for v in saved}
    if len(villages) != len(saved):
        raise ValueError("Duplicate village ID")
    survey = Path(__file__).resolve().parents[2] / "src/main/resources/marches/markets.tsv"
    markets = {row.split()[0] for row in survey.read_text().splitlines() if row and not row.startswith("#")}
    if len(markets) != 87 or markets - towns.keys():
        raise ValueError(f"Incomplete market survey {markets - towns.keys()}")
    addresses = {}
    owners = {}
    repaired = {}
    for line in survey.with_name("repairs.tsv").read_text().splitlines():
        name,anchor,access,beds,*_ = line.split()
        x,y,z = map(int,anchor.split(","))
        key64 = ((x & 0x3ffffff)<<38) | ((z & 0x3ffffff)<<12) | (y & 4095)
        if key64 >= 1<<63:
            key64 -= 1<<64
        if key64 in towns[name].get("restored", []):
            repaired[name,(x,y,z)] = [tuple(map(int,p.split(","))) for p in beds.split(";") if p != "-"]
    for line in survey.with_name("quarters.tsv").read_text().splitlines():
        name,anchor,_,_,_,*parts = line.split()
        heads = [tuple(map(int,item.split("=")[0].split(","))) for item in parts if item.endswith("/head")]
        if not heads:
            continue
        x,y,z = map(int,anchor.split(","))
        key64 = ((x & 0x3ffffff)<<38) | ((z & 0x3ffffff)<<12) | (y & 4095)
        if key64 >= 1<<63:
            key64 -= 1<<64
        if key64 in towns[name].get("interiors", []):
            repaired[name,(x,y,z)] = heads
    from check_repairs import packed, pos as xyz
    for line in survey.with_name("apartments.tsv").read_text().splitlines():
        suite,craft,head,*_ = line.split()
        if craft != "-" and packed(xyz(suite)) in towns["minas_tirith"].get("apartments",[]):
            repaired["minas_tirith",xyz(suite)].append(xyz(head))
    for line in survey.with_name("citadel.tsv").read_text().splitlines():
        suite,role,head,*_ = line.split()
        if role=="FAMILY" and packed(xyz(suite)) in towns["minas_tirith"].get("citadel",[]):
            repaired["minas_tirith",xyz(suite)].append(xyz(head))
    for row in survey.with_name("residences.tsv").read_text().splitlines():
        if row.startswith("#") or not row:
            continue
        name, *coords = row.split(" !")[0].split()
        points = list(zip(*[iter(map(int, coords))]*3, strict=True))
        if name not in towns:
            raise ValueError(f"Unknown town {name}")
        street = "dwelling_" + "_".join(map(str, points[0]))
        plots = addresses.setdefault(name, {})
        if street in plots:
            raise ValueError(f"Duplicate address {name} {street}")
        plots[street] = points[0]
        for bed in repaired.get((name,points[0]),points[2:]):
            if bed in owners:
                raise ValueError(f"Duplicated bed {bed}")
            owners[bed] = (name, street)
    total = buildings = residents = registered = housed = 0
    for name, t in towns.items():
        if t["external"]:
            continue
        prefix = "marches:" + name + "/"
        v = villages[key(prefix + "city")]
        if v["culture"] != "marches:" + t["culture"]:
            raise ValueError(f"{name} culture")
        minas = name == "minas_tirith"
        hall = "council" if minas else "market"
        expected = {hall}
        if name in markets:
            if not t.get("meeting"):
                raise ValueError(f"{name} missing surveyed market")
            if any(p.get("workplace") and not p["employer"] and p["workplace"] not in t["completedSites"].values()
                   for p in t["residents"]):
                expected.add("workshop")
        if minas:
            for court, _, _, _ in courts():
                expected.update((court, court + "_home"))
            expected.update(["gate", "housing", "bakery", "customs", "smithy", "kitchens", "archive",
                             "hearth", "citadel", "gate_homes", "north_homes", "south_homes", "artisan_homes"])
        elif t.get("meeting"):
            point = struct.pack(">iii", *(t["meeting"][k] for k in "xyz"))
            if v["center"] != point:
                raise ValueError(f"{name} market position")
        if name == "hobbiton":
            expected.update(("wheat_croft", "leaf_garden", "green_tap"))
        if name == "bree":
            expected.update(("brewery", "east_road_inn"))
        if name == "dale_city":
            expected.update(("wheat_field", "grain_mill", "grain_depot"))
        if name == "erebor":
            expected.update(("ore_yard", "mountain_forge", "tool_depot"))
        if name == "khazad_dum":
            expected.update(("north_hall", "south_hall", "iron_mine", "stone_mine", "west_forge",
                             "east_forge", "kitchen", "ore_depot", "timber_depot", "food_depot"))
        piers = {"long_lake": ("fishery", "smokehouse", "lake_quay"),
                 "thranduil_halls": ("wine_cellar", "waybread", "forest_quay")}.get(name, ())
        expected.update(piers)
        guards = 0
        if name == "helms_deep":
            guards = min(16, max(0, t["guards"]))
            expected.update(("west_barracks", "east_barracks", "grain_store", "quartermaster", "watch"))
        if name == "edoras":
            for court, _, _, _ in courts("edoras"):
                expected.update((court, court + "_home"))
            expected.update(("west", "market_kitchen", "lower", "hill", "east", "outer", "upper"))
        if t.get("inn"):
            expected.add("inn")
        if t["warehouseY"] != -2147483648:
            expected.add("warehouse")
        expected.update(k.lower() for k in t["completedSites"])
        plots = addresses.get(name, {})
        for bed in t.get("villageBeds", []):
            pos = tuple(bed[k] for k in "xyz")
            street = "dwelling_" + "_".join(map(str, pos))
            plots[street] = pos
            owners[pos] = (name, street)
        expected.update(plots)
        rooms = {b["id"]: b for b in v["buildings"]}
        if len(rooms) != len(v["buildings"]):
            raise ValueError(f"{name} duplicate building")
        if sum("/dwelling_" in b["plan"] for b in rooms.values()) != len(plots):
            raise ValueError(f"{name} address count")
        for kind in expected:
            room = rooms[key(prefix + "building/" + kind)]
            if kind in plots:
                if room["origin"] != struct.pack(">iii", *plots[kind]):
                    raise ValueError(f"{name} misplaced {kind}")
                registered += 1
            if room["plan"] != prefix + kind or room["status"] != "COMPLETE" or room["upgrades_allowed"]:
                raise ValueError(f"{name} {kind}")
        people = {p["uuid"]: p for p in v["villagers"]}
        if len(people) != len(t["residents"]) + guards + len(piers) or len(people) != len(v["villagers"]):
            raise ValueError(f"{name} population")
        for i, pier in enumerate(piers):
            worker = people[key(prefix + f"resident/mar_local_wharf_{name}_{i}")]
            if worker["home"] != key(prefix + "building/" + pier):
                raise ValueError(f"{name} river worker {i}")
        for i in range(guards):
            guard = people[key(prefix + "resident/mar_local_horn_" + str(i))]
            barracks = ("west_barracks", "east_barracks")[i % 2]
            if guard["home"] != key(prefix + "building/" + barracks):
                raise ValueError(f"{name} guard {i} barracks")
        for person in t["residents"]:
            record = people[key(prefix + "resident/mar_local_" + person["id"])]
            home = hall
            if person["homeX"] and "house" in expected:
                home = "house"
            elif minas or person.get("lodging"):
                home = "housing"
            if not person["homeX"] and (person.get("lodging") or {}).get("bed"):
                pos = tuple(person["lodging"]["rest"][k] for k in "xyz")
                if pos in owners and owners[pos][0] == name:
                    home = owners[pos][1]
            if minas and (person.get("lodging") or {}).get("bed"):
                rest = person["lodging"]["rest"]
                pos = tuple(rest[k] for k in "xyz")
                home = next((k for k, beds in HOMES.items() if pos in beds and k != "artisan_homes"), home)
            if (minas and person["id"].startswith("mt_court_")) or (
                    name == "edoras" and person["id"].startswith("ed_court_")):
                home = person["id"][3:].rsplit("_", 1)[0] + "_home"
            if name == "khazad_dum" and person["id"].startswith("kd_"):
                home = "north_hall" if person["home"] < 6 else "south_hall"
            if home.startswith("dwelling_"):
                housed += 1
            if record["home"] not in rooms or rooms[record["home"]]["plan"] != prefix + home:
                raise ValueError(f"{name} home of {person['id']}")
        total += 1
        buildings += len(rooms)
        residents += len(people)
    if not total:
        raise ValueError("Empty registry")
    print(f"PASS {registered} addresses, {len(owners)} bed heads, {housed} residents linked to individual dwellings")
    print(f"PASS {total} settlements, {buildings} buildings, {residents} residents")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world", type=Path)
    check(parser.parse_args().world)
