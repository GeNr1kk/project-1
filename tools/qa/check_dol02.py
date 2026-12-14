"""Check the DOL-02 survey against a closed, visited integration world."""
import gzip
import json
import sys
from pathlib import Path
from check_repairs import atlas, pos, packed

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "src/main/resources/marches"
JOBS = {"smoker":"cook", "smithing_table":"smith", "stonecutter":"builder"}


def xyz(p):
    return tuple(p[k] for k in "xyz")


def audit(world):
    atlas.root = world / "dimensions/lotr/middle_earth/region"
    data = atlas.read_nbt(gzip.decompress((world / "data/marches_economy.dat").read_bytes()))
    town = json.loads(data["data"]["ledger"])["towns"]["dol_amroth"]
    homes = {}
    for row in (DATA / "residences.tsv").read_text().splitlines():
        if row.startswith("dol_amroth "):
            coords = list(map(int,row.split(" !")[0].split()[1:]))
            key, _, *beds = zip(*[iter(coords)]*3,strict=True)
            homes[key] = beds
    for row in (DATA / "repairs.tsv").read_text().splitlines():
        if row.startswith("dol_amroth "):
            _,key,_,beds,*_ = row.split()
            if packed(pos(key)) in town["restored"]:
                homes[pos(key)] = [pos(b) for b in beds.split(";") if b!="-"]
    issues = []
    occupants = set()
    doors = set()
    steps = set()
    count = 0
    for line in (ROOT / "tools/atlas/dol02.tsv").read_text().splitlines():
        if line.startswith("#"):
            continue
        key,_,path,items = line.split("\t")
        anchor = pos(key)
        count += 1
        if packed(anchor) not in town.get("interiors",[]):
            issues.append((key,"not applied"))
        for item in items.split():
            delta,name = item.split("=")
            x,y,z = (a+b for a,b in zip(anchor,pos(delta)))
            if atlas.block(x,y,z)!=name.split("/")[0]:
                issues.append((key,"fixture",item,atlas.block(x,y,z)))
            if name in JOBS:
                station,job = (x,y,z),JOBS[name]
        for p in map(pos,path.split()):
            x,y,z = p
            floor = atlas.block(x,y-1,z)
            if floor.endswith("_stairs"):
                steps.add((x,y-1,z))
            if floor in atlas.air|{"water","lava"}:
                issues.append((key,"support",p))
            b = atlas.block(*p)
            if b.endswith("_door"):
                doors.add(p)
                lo = atlas.state(p)["Properties"]
                hi = atlas.state((x,y+1,z)).get("Properties",{})
                if (lo.get("half")!="lower" or hi.get("half")!="upper" or
                        any(lo.get(k)!=hi.get(k) for k in ("open","hinge","facing"))):
                    issues.append((key,"door",p))
            elif (b not in atlas.air|{"wall_torch","torch"} and not b.endswith("_carpet")
                  or atlas.block(x,y+1,z) not in atlas.air):
                issues.append((key,"obstruction",p,b))
        people = [v for v in town["residents"] if v.get("lodging") and
                  xyz(v["lodging"]["rest"]) in homes[anchor]]
        if len(people)!=1:
            issues.append((key,"occupants",len(people)))
            continue
        v = people[0]
        bed = xyz(v["lodging"]["rest"])
        work = xyz(v["workplace"])
        if v["id"] in occupants or v["job"]!=job or sum(abs(a-b) for a,b in zip(work,station))!=1:
            issues.append((key,"assignment",v["id"],work))
        occupants.add(v["id"])
        x,y,z = bed
        if (atlas.state(bed).get("Properties",{}).get("part")!="head"
            or atlas.block(x,y+1,z) not in atlas.air or atlas.block(x,y-1,z) in atlas.air):
            issues.append((key,"bed",bed))
        print(key,v["id"],v["job"],bed,work)
    print(count,"homes",len(occupants),"occupants",len(doors),"doors",len(steps),"stair blocks",issues)
    if count!=16 or issues:
        raise SystemExit(1)


if __name__=="__main__":
    audit(Path(sys.argv[1]))
