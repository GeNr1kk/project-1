"""Check a closed test world after visiting both districts, including all remote lodges."""
import gzip
import json
import sys
from collections import Counter
from pathlib import Path
from check_repairs import atlas, pos, packed

def audit(world):
    atlas.root=world/"dimensions/lotr/middle_earth/region"
    towns=json.loads(atlas.read_nbt(gzip.decompress((world/"data/marches_economy.dat").read_bytes()))["data"]["ledger"])["towns"]
    resources=Path(__file__).resolve().parents[2]/"src/main/resources/marches"
    changes=set()
    counts=Counter()
    issues=[]
    for line in (resources/"quarters.tsv").read_text().splitlines():
        city,key,style,door,repaired,*parts=line.split()
        t=towns[city]
        anchor=packed(pos(key))
        if anchor not in t.get("interiors",[]):issues.append((city,key,"missing"))
        if repaired=="1" and anchor not in t.get("restored",[]):issues.append((city,key,"not repaired"))
        x,y,z=pos(door)
        if any(atlas.block(x,y+j,z) not in atlas.air for j in (0,1)):issues.append((city,key,"approach"))
        counts[city]+=1
        for item in parts:
            xyz,block=item.split("=")
            p=pos(xyz)
            if p in changes:raise ValueError(("duplicate",p))
            changes.add(p)
            if atlas.block(*p)!=block.split("/")[0]:issues.append((city,key,xyz,block,atlas.block(*p)))
            spec=block.split("/")
            if len(spec)==3:
                props=atlas.state(p).get("Properties",{})
                part="part" if spec[0].endswith("_bed") else "half"
                if props.get(part)!=spec[2] or props.get("facing")!=spec[1]:
                    issues.append((city,key,xyz,"orientation",props))
        if city=="nogrod" and any(item.endswith("/head") for item in parts):
            fixtures={pos(p):b for p,b in (item.split("=") for item in parts)}
            bed=next(p for p,b in fixtures.items() if b.endswith("/head"))
            station=next(p for p,b in fixtures.items() if b==style)
            gate=next(p for p,b in fixtures.items() if b.endswith("/lower"))
            north=fixtures[gate].split("/")[1]=="south"
            def point(i,j):
                return (gate[0]+(j if north else i+7),gate[1],gate[2]+(i+7 if north else j))
            route=([point(i,0) for i in range(-10,-1) if i!=-7]+
                   [point(-2,j) for j in range(-4,0)]+[point(i,-4) for i in range(-1,3)])
            for a,b,c in route:
                floor=atlas.block(a,b-1,c)
                feet=atlas.block(a,b,c)
                if (floor in atlas.air|{"water","lava"} or atlas.block(a,b+1,c) not in atlas.air
                        or feet not in atlas.air and not feet.endswith("_carpet")):
                    issues.append((city,key,"route",a,b,c))
            for a,b,c in (bed,point(3,-4),station,gate):
                if atlas.block(a,b-1,c) in atlas.air|{"water","lava"}:
                    issues.append((city,key,"support",a,b,c))
            def resting(v):
                rest=(v.get("lodging") or {}).get("rest") or {}
                return tuple(rest.get(k) for k in "xyz")
            occupants=[v for v in t["residents"] if resting(v)==bed]
            if len(occupants)!=1:
                issues.append((city,key,"occupants",len(occupants)))
            else:
                v=occupants[0]
                work=tuple(v["workplace"][k] for k in "xyz")
                expected={"smithing_table":"smith","stonecutter":"builder","smoker":"cook"}[style]
                if v["job"]!=expected or sum(abs(a-b) for a,b in zip(work,station))!=1:
                    issues.append((city,key,"job",v["job"],work))
                print(key,v["id"],v["job"],bed,work)
    # Each list starts at an address and ends beyond the facade or on its landing.
    exits={
        (-23338,80,-11446):[(-1,0,z) for z in range(9)],
        (-23279,97,-12276):[(0,0,z) for z in range(1,4)]+[(0,-d,4+d) for d in range(14)],
        (43673,86,77015):[(-1,0,0),(-2,0,0),(-2,0,1),(-2,0,2),(-3,0,2),(-4,0,2)],
        (43758,106,77106):[(0,0,-1),(-1,0,-1),(-1,0,-2),(-2,0,-2),(-2,0,-3),(-2,0,-4)],
        (43946,85,76865):[(1,0,z) for z in range(7)]
    }
    for (x,y,z),path in exits.items():
        for dx,dy,dz in path:
            a,b,c=x+dx,y+dy,z+dz
            if (atlas.block(a,b-1,c) in atlas.air|{"water","lava"} or
                    any(atlas.block(a,b+h,c) not in atlas.air for h in (0,1))):
                issues.append(("exit",a,b,c))
    for city in counts:
        t=towns[city]
        people=[v for v in t["residents"] if v["id"].startswith("settled_")]
        if len(people)!=t["newCitizens"]:issues.append((city,"population"))
        for field in ("workplace","bed"):
            points=set()
            for v in people:
                p=v["workplace"] if field=="workplace" else v["lodging"]["rest"]
                q=tuple(p[k] for k in "xyz")
                if q in points:issues.append((city,field,q,"duplicate"))
                points.add(q)
                if field=="bed" and not atlas.block(*q).endswith("_bed"):issues.append((city,field,q,"missing bed"))
                if field=="workplace" and q in changes:issues.append((city,field,q,"blocked"))
        print(city,counts[city],"interiors,",len(people),"settlers,",len(t["residents"]),"residents")
    print(len(changes),"blocks,",len(issues),"issues",issues[:10])
    if issues:raise SystemExit(1)

if __name__=="__main__":
    audit(Path(sys.argv[1]))
