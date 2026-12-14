"""Audit physical room restorations after the integrated server has closed the QA world."""
import gzip
import json
import sys
from pathlib import Path
from collections import Counter
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"atlas"))
import residences as atlas

def pos(s):
    return tuple(map(int,s.split(",")))

def packed(p):
    x,y,z=p
    n=((x&0x3ffffff)<<38)|((z&0x3ffffff)<<12)|(y&4095)
    return n if n<1<<63 else n-(1<<64)

def audit(world):
    ledger=json.loads(atlas.read_nbt(gzip.decompress((world/"data/marches_economy.dat").read_bytes()))["data"]["ledger"])
    atlas.root=world/"dimensions/lotr/middle_earth/region"
    resources=Path(__file__).resolve().parents[2]/"src/main/resources/marches"
    issues=Counter()
    beds=set()
    count=0
    for i,line in enumerate((resources/"repairs.tsv").read_text().splitlines()):
        name,anchor,access,heads,*edits=line.split()
        failed=set()
        if packed(pos(anchor)) not in ledger["towns"][name].get("restored",[]):failed.add("not_applied")
        x,y,z=pos(access)
        if atlas.block(x,y,z) not in atlas.air or atlas.block(x,y+1,z) not in atlas.air or atlas.block(x,y-1,z) in atlas.air:
            failed.add("access")
        for head in heads.split(";"):
            if head=="-":continue
            point=x,y,z=pos(head)
            if point in beds:failed.add("duplicate")
            beds.add(point)
            if not atlas.block(x,y,z).endswith("_bed") or atlas.block(x,y+1,z) not in atlas.air:
                failed.add("bed")
            if atlas.block(x,y-1,z) in atlas.air:failed.add("floor")
            bed=atlas.state(point)
            props=bed.get("Properties",{})
            facing=props.get("facing")
            offsets={"north":(0,1),"south":(0,-1),"east":(-1,0),"west":(1,0)}
            if props.get("part")!="head" or facing not in offsets:
                failed.add("head")
                continue
            dx,dz=offsets[facing]
            foot=atlas.state((x+dx,y,z+dz))
            if (foot["Name"]!=bed["Name"] or foot.get("Properties",{}).get("part")!="foot"
                    or foot.get("Properties",{}).get("facing")!=facing):
                failed.add("foot")
        for edit in edits:
            where,change=edit.split("=")
            after=change.split(">")[1].split("/")[0].split(":")[1]
            actual=atlas.block(*pos(where))
            if actual!=after:failed.add("edit")
        if failed:
            issues.update(failed)
            print(i,name,anchor,sorted(failed))
        else:count+=1
    vegetation=0
    for line in (resources/"indoor.tsv").read_text().splitlines():
        x,y,z,b=line.split()
        if atlas.block(int(x),int(y),int(z))==b.split(":")[1]:vegetation+=1
    citizens=sum(t.get("newCitizens",0) for t in ledger["towns"].values())
    print(f"Restored {count}, beds {len(beds)}, vegetation remaining {vegetation}, new citizens {citizens}, issues {issues}")
    if issues or count!=845 or vegetation:raise SystemExit(1)

if __name__=="__main__":audit(Path(sys.argv[1]))
