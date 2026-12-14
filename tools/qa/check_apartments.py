"""Compare a closed, fully visited Minas Tirith save to CityReload and the first upgrade."""
import argparse
from collections import Counter
from pathlib import Path

from check_capitals import read
from check_city_population import RESOURCES, point
from check_repairs import pos, packed
from check_seven import buildings


def plans():
    rooms = {key:(tier,kind,entry,bed) for tier,kind,key,entry,bed,*_ in buildings()}
    for line in (RESOURCES/"apartments.tsv").read_text().splitlines():
        anchor,craft,head,work,*parts = line.split()
        key = pos(anchor)
        yield key,rooms[key],craft,pos(head) if head!="-" else None,pos(work) if work!="-" else None,parts


def preservation(world,baseline,layouts=plans):
    """Compare each installation and surrounding structure against the unmodified save."""
    from check_repairs import atlas
    edits = {}
    area = set()
    for *_,parts in layouts():
        for item in parts:
            location,material = item.split("=")
            p = pos(location)
            if p in edits:
                raise ValueError(("overlap",p))
            edits[p] = material.split("/")[0]
            x,y,z = p
            area.update((u,h,v) for u in range(x-3,x+4)
                        for h in range(y-1,y+6) for v in range(z-3,z+4))

    def scan(path):
        atlas.root = path/"dimensions/lotr/middle_earth/region"
        atlas.chunk.cache_clear()
        atlas.layer.cache_clear()
        return {p:atlas.block(*p) for p in sorted(area)}

    before,after = scan(baseline),scan(world)
    bad = [(p,before[p],after[p]) for p in edits if before[p] not in atlas.air or after[p]!=edits[p]]
    # Check all structural blocks, including stairs, windows and original timber.
    original = {p for p,b in before.items() if b not in atlas.air and
                ("gondor" in b or b.endswith(("_planks","_slab","_stairs","_door","_log","_wall","_fence","_glass"))
                 or b in ("stone","ladder","iron_bars","glass","bookshelf","chest","barrel"))}
    changed = [p for p in original if before[p]!=after[p]]
    print(len(edits),"placements",len(original),"existing structural or furnishing blocks",len(changed),"changed")
    if bad or changed:
        raise SystemExit(str((bad[:6],changed[:6])))



def audit(world, baseline, first):
    town = read(world)["minas_tirith"]
    def people(t):
        return {v["id"]:v for v in t["residents"]}
    now = people(town)
    old = people(read(baseline)["minas_tirith"])
    issues = []
    for source in (baseline,first):
        if source is None:
            continue
        previous = people(read(source)["minas_tirith"])
        fields = ["name","surname","familyId","job","workplace","lodging","craft"]
        if source==first:
            fields += ["spouse","wedding"]
            if set(previous)!=set(now):
                issues.append("changed IDs after reload")
        for uid,v in previous.items():
            for field in fields:
                if uid not in now or v.get(field)!=now[uid].get(field):
                    issues.append((uid,field))
    beds = {point(v["lodging"]["rest"]):v for v in now.values() if v.get("lodging")}
    if len(beds)!=sum(bool(v.get("lodging")) for v in now.values()):
        issues.append("duplicate bed")
    crafts,levels = Counter(),Counter()
    added = set()
    for key,(tier,kind,entry,bed),craft,head,work,_ in plans():
        levels[tier]+=1
        if packed(key) not in town.get("apartments",[]) or bed not in beds:
            issues.append((key,"missing suite or owner"))
        if not head:
            continue
        a,b = beds.get(bed,{}),beds.get(head,{})
        if not (a and b and a["id"] in old and b["id"] not in old
                and a["spouse"]==b["id"] and b["spouse"]==a["id"]
                and a["surname"]==b["surname"] and a["familyId"]!=b["familyId"]
                and a["wedding"]==b["wedding"]>=0 and b.get("craft")==craft
                and point(b["workplace"])==work
                and sum(point(v["workplace"])==work for v in now.values() if v.get("workplace"))==1
                and entry==point(a["lodging"]["entrance"])==point(b["lodging"]["entrance"])):
            issues.append((key,craft,"invalid pair"))
        else:
            crafts[craft]+=1
            added.add(b["id"])
    print(len(old),"->",len(now),"residents",levels,crafts,len(issues),"issues",issues[:8])
    if issues or set(now)-set(old)!=added or set(levels)!=set(range(1,8)):
        raise SystemExit(1)


if __name__=="__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world",type=Path)
    parser.add_argument("baseline",type=Path)
    parser.add_argument("--first",type=Path)
    args = parser.parse_args()
    audit(args.world,args.baseline,args.first)
    preservation(args.world,args.baseline)
