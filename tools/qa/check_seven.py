"""Audit the seven-level survey and assignments in a closed Minas Tirith test save."""
import argparse
from collections import Counter
from pathlib import Path

from check_capitals import assignments, read
from check_city_population import JOBS, RESOURCES, point
from check_repairs import packed, pos


def buildings():
    plans = {pos(v[1]):v for v in map(str.split,(RESOURCES/"quarters.tsv").read_text().splitlines())
             if v[0]=="minas_tirith"}
    for line in (RESOURCES/"seven.tsv").read_text().splitlines():
        tier,kind,room,access,anchor,landing,*_ = line.split()
        key = pos(anchor)
        _,_,style,entry,_,*parts = plans[key]
        if entry!=landing:
            raise ValueError(("entry mismatch",key))
        station = style.removeprefix("city_")
        blocks = {pos(t):v for t,v in (item.split("=") for item in parts)}
        bed, = [p for p,v in blocks.items() if v.endswith("/head")]
        job, = [p for p,v in blocks.items() if v==station]
        if sum((i-j)**2 for i,j in zip(bed,pos(entry)))>121:
            raise ValueError(("bed too far",key))
        yield int(tier),kind,key,pos(entry),bed,job,JOBS[station]


def preservation(world,baseline):
    """Compare each installation and surrounding structure against the unmodified save."""
    from check_repairs import atlas
    keys = {k for _,_,k,*_ in buildings()}
    edits = {}
    area = set()
    for line in (RESOURCES/"quarters.tsv").read_text().splitlines():
        city,anchor,_,_,_,*parts = line.split()
        if city!="minas_tirith" or pos(anchor) not in keys:
            continue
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


def check(world, baseline, first):
    town = read(world)["minas_tirith"]
    people = assignments(town)
    old = assignments(read(baseline)["minas_tirith"])
    beds = {point(home["rest"]):uid for uid,(_,_,_,home) in people.items() if home}
    issues = []
    occupied, total = Counter(),Counter()
    if first:
        for uid,record in assignments(read(first)["minas_tirith"]).items():
            if people.get(uid)!=record:
                issues.append(("changed after reload",uid))
    for tier,kind,key,door,bed,station,role in buildings():
        total[tier]+=1
        if packed(key) not in town["interiors"]:
            issues.append(("missing",tier,kind,key))
        if bed not in beds:
            issues.append(("unoccupied",tier,kind,key))
            continue
        uid = beds[bed]
        job,family,work,home = people[uid]
        if (not work or not family or job!=role or point(home["entrance"])!=door
                or sum(abs(i-j) for i,j in zip(point(work),station))!=1):
            issues.append(("assignment",key,uid))
        occupied[tier]+=1
    if set(occupied)!=set(range(1,8)) or old.keys()-people.keys():
        issues.append("incomplete tier coverage or lost residents")
    print("Minas Tirith",len(town["residents"]),"residents",len(people)-len(old),"new settlers")
    print("Per tier",sorted(occupied.items()),"of",sorted(total.items()))
    if issues:
        raise SystemExit(str(issues[:12]))


if __name__=="__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world",type=Path)
    parser.add_argument("baseline",type=Path)
    parser.add_argument("--first",type=Path)
    args=parser.parse_args()
    preservation(args.world,args.baseline)
    check(args.world,args.baseline,args.first)
