"""Check a closed Citadel upgrade, including children and the original apartment roster."""
import argparse
from collections import Counter
from pathlib import Path

from check_apartments import plans as apartments, preservation
from check_capitals import read
from check_city_population import RESOURCES, point
from check_repairs import packed, pos


def plans():
    flats = {key:(details,second) for key,details,_,second,*_ in apartments()}
    for line in (RESOURCES/"citadel.tsv").read_text().splitlines():
        anchor,role,target,play,*items = line.split()
        key = pos(anchor)
        yield key,*flats[key],role,pos(target),pos(play) if play!="-" else None,items


def audit(world, baseline, first=None, arrivals=()):
    town = read(world)["minas_tirith"]
    old = read(baseline)["minas_tirith"]
    now = {p["id"]:p for p in town["residents"]}
    if len(now)!=len(town["residents"]) or set(old["interiors"])!=set(town["interiors"]):
        raise ValueError("duplicate ID or changed address list")
    for src in (baseline,first):
        if src is None:
            continue
        prev = read(src)["minas_tirith"]["residents"]
        fields = "name familyId surname job lodging workplace spouse craft parent secondParent born apprenticeship".split()
        for p in prev:
            for field in fields:
                if p["id"] not in now or now[p["id"]].get(field)!=p.get(field):
                    raise ValueError((p["id"],field))
        if src==first and set(now)-{p["id"] for p in prev}!=set(arrivals):
            raise ValueError("unexpected population change after reload")
    # A longer service tour can reach previously unoccupied city workshops.
    # Require explicit IDs, a pre-existing empty bed and a matching job next to its station.
    from check_city_population import JOBS
    for uid in arrivals:
        v = now[uid]
        rest = point(v["lodging"]["rest"])
        work = point(v["workplace"])
        if (not uid.startswith("settled_minas_tirith_") or v.get("parent") or
                any(p.get("lodging") and point(p["lodging"]["rest"])==rest for p in old["residents"])):
            raise ValueError(("unexpected arrival",uid))
        houses = {}
        for row in (RESOURCES/"residences.tsv").read_text().splitlines():
            if row.startswith("minas_tirith "):
                pts = list(zip(*[iter(map(int,row.split(" !")[0].split()[1:]))]*3,strict=True))
                houses[pts[0]] = pts[2:]
        for row in (RESOURCES/"quarters.tsv").read_text().splitlines():
            city,key,style,entry,_,*blocks = row.split()
            if city!="minas_tirith" or rest not in houses.get(pos(key),[]):
                continue
            fixture = style.removeprefix("city_")
            if packed(pos(key)) not in old["interiors"] or JOBS.get(fixture)!=v["job"]:
                continue
            if pos(entry)==point(v["lodging"]["entrance"]) and any(
                    item.endswith("="+fixture) and sum(abs(x-y) for x,y in zip(work,pos(item.split("=")[0])))==1
                    for item in blocks):
                break
        else:
            raise ValueError(("unverified workshop",uid))
        print("Additional workshop arrival",uid,rest,work)
    beds = {}
    for v in now.values():
        if v.get("lodging"):
            rest = point(v["lodging"]["rest"])
            if rest in beds:
                raise ValueError(("shared bed",rest))
            beds[rest] = v
    kids,roles = set(),Counter()
    for key,(tier,kind,entry,bed),second,role,target,play,parts in plans():
        if packed(key) not in town.get("citadel",[]):
            raise ValueError(("room not installed",key))
        roles[role]+=1
        if role!="FAMILY":
            if not any(s.endswith("=cartography_table") and pos(s.split("=")[0])==target for s in parts):
                raise ValueError(("service",key))
            continue
        a,b,v = beds[bed],beds[second],beds[target]
        if not (a["spouse"]==b["id"] and b["spouse"]==a["id"]
                and {a["id"],b["id"]}=={v["parent"],v["secondParent"]}
                and {a["familyId"],b["familyId"]}<=set(v["ancestry"])
                and v["surname"]==a["surname"] and v["job"]=="child" and not v.get("workplace")
                and not v.get("employer") and v["apprenticeship"] in (a["job"],b["job"])
                and v["born"]==a["lastBirth"]==b["lastBirth"]>=0
                and point(v["lodging"]["entrance"])==entry and v["lodging"]["bed"]):
            raise ValueError(("child",key,v["id"]))
        kids.add(v["id"])
    if set(now)-{v["id"] for v in old["residents"]}!=kids|set(arrivals):
        raise ValueError("unexpected resident changes")
    print(len(old["residents"]),"->",len(now),"residents",roles)
    preservation(world,baseline,plans)


if __name__=="__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("world",type=Path)
    parser.add_argument("baseline",type=Path)
    parser.add_argument("--first",type=Path)
    parser.add_argument("--arrival",action="append",default=[],help="Extra adult settler ID after the first save")
    args = parser.parse_args()
    audit(args.world,args.baseline,args.first,args.arrival)
