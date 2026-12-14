"""Validate city expansion in a closed QA world. Use --baseline with the prior save."""
import argparse
import gzip
import json
from collections import Counter
from pathlib import Path

from check_repairs import atlas, packed, pos

RESOURCES = Path(__file__).resolve().parents[2] / "src/main/resources/marches"
JOBS = {"smithing_table": "smith", "smoker": "cook", "stonecutter": "builder"}


def ledger(world):
    data = gzip.decompress((world/"data/marches_economy.dat").read_bytes())
    return json.loads(atlas.read_nbt(data)["data"]["ledger"])["towns"]


def point(p):
    return tuple(p[k] for k in "xyz")


def audit(world, baseline=None):
    towns = ledger(world)
    old = ledger(baseline) if baseline else {}
    atlas.root = world/"dimensions/lotr/middle_earth/region"
    issues = []
    plans = Counter()
    filled = Counter()
    people = {}
    existing = {c:{v["id"] for v in t["residents"]} for c,t in old.items()}
    for city, town in towns.items():
        people[city] = {}
        for person in town["residents"]:
            if person["id"] in people[city]:
                issues.append((city,person["id"],"duplicate"))
            people[city][person["id"]] = person
    houses = {}
    for row in (RESOURCES/"residences.tsv").read_text().splitlines():
        if not row or row.startswith("#"):
            continue
        city,*coords = row.split(" !")[0].split()
        key,_,*beds = zip(*[iter(map(int,coords))]*3,strict=True)
        houses[city,key] = beds
    for row in (RESOURCES/"repairs.tsv").read_text().splitlines():
        city,key,_,beds,*_ = row.split()
        if packed(pos(key)) in towns[city].get("restored",[]):
            houses[city,pos(key)] = [pos(b) for b in beds.split(";") if b!="-"]
    for row in (RESOURCES/"quarters.tsv").read_text().splitlines():
        city,key,style,access,_,*parts = row.split()
        if not style.startswith("city_"):
            continue
        plans[city] += 1
        if packed(pos(key)) not in towns[city].get("interiors",[]):
            issues.append((city,key,"not furnished"))
            continue
        expected = style.removeprefix("city_")
        station = next(pos(p.split("=")[0]) for p in parts if p.endswith("="+expected))
        beds = houses[city,pos(key)] + [pos(b.split("=")[0]) for b in parts if b.endswith("/head")]
        residents = [v for v in people[city].values() if v.get("lodging")
                     and point(v["lodging"]["rest"]) in beds]
        if residents:
            filled[city] += 1
        prior = existing.get(city,set())
        for person in residents:
            if not baseline or person["id"] in prior or not person["id"].startswith("settled_"):
                continue
            work = point(person["workplace"])
            if (person["job"]!=JOBS[expected] or
                    sum(abs(a-b) for a,b in zip(station,work))!=1):
                issues.append((city,key,person["id"],"job",work))
    for city,n in plans.most_common():
        limit = 40+min(240 if city=="minas_tirith" else 120,n)
        if city=="minas_tirith":
            limit += sum(row.split()[1]!="-" for row in (RESOURCES/"apartments.tsv").read_text().splitlines())
        previous = old.get(city,{}).get("residents",[])
        if len(people[city])>max(limit,len(previous)):
            issues.append((city,"population above cap"))
        for v in previous:
            if v["id"] not in people[city]:
                issues.append((city,v["id"],"missing resident"))
        print(city,n,"plans",filled[city],"occupied",len(people[city]),"/",limit,"residents")
    print(sum(plans.values()),"plans",sum(filled.values()),"occupied",len(issues),"issues",issues[:10])
    if not plans or issues:
        raise SystemExit(1)


if __name__=="__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("world",type=Path)
    parser.add_argument("--baseline",type=Path)
    args = parser.parse_args()
    audit(args.world,args.baseline)
