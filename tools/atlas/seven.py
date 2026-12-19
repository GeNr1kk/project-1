"""Furnish surveyed floors in the original Minas Tirith. No construction or demolition."""
from pathlib import Path
from residences import air, state

SURVEY = Path(__file__).resolve().parents[2]/"src/main/resources/marches/seven.tsv"
LEVELS = (68,112,153,188,224,252,272)
FACING = {(1,0):"east",(-1,0):"west",(0,1):"south",(0,-1):"north"}
# Economic station, secondary furnishing, local textile colour.
ROOMS = {
    "home": ("smoker","barrel","blue"),
    "forge": ("smithing_table","blast_furnace","gray"),
    "bakery": ("smoker","furnace","orange"),
    "weaver": ("smithing_table","cartography_table","purple"),
    "market": ("smoker","cartography_table","cyan"),
    "library": ("smithing_table","cartography_table","light_blue"),
    "hall": ("stonecutter","cartography_table","white"),
}


def sites():
    for line in SURVEY.read_text().splitlines():
        tier,kind,room,access,*points = line.split()
        key,entry,foot,head,work,cabinet,*extras = [tuple(map(int,p.split(","))) for p in points]
        y = key[1]
        if (len(set(points))!=len(points) or any(p[1]!=y for p in (entry,foot,head,work,cabinet,*extras))
                or sum(y>=base for base in LEVELS)!=int(tier)
                or sum((a-b)**2 for a,b in zip(entry,head))>121):
            raise ValueError(line)
        yield kind,key,entry,foot,head,work,cabinet,extras


def addresses():
    for _,key,entry,*_ in sites():
        yield "minas_tirith "+" ".join(map(str,(*key,*entry)))


def furnish(rows,writes,original,fmt):
    used = {row.split()[1] for row in rows}
    reserved = {p for _,key,entry,*_ in sites() for p in (key,entry)}
    for kind,key,entry,foot,head,work,cabinet,extras in sites():
        if fmt(key) in used:raise ValueError(key)
        used.add(fmt(key))
        station,storage,color = ROOMS[kind]
        bed = color+"_bed/"+FACING[head[0]-foot[0],head[2]-foot[2]]
        parts = [(foot,bed+"/foot"),(head,bed+"/head"),(work,station),(cabinet,storage)]
        decor = {
            "forge": ["barrel","crafting_table","bookshelf","barrel"],
            "weaver": ["loom","barrel","bookshelf","loom"],
            "market": ["barrel","barrel","bookshelf","crafting_table"],
            "library": ["bookshelf","bookshelf","bookshelf","barrel"],
            "hall": ["bookshelf","barrel","bookshelf","bookshelf"],
            "bakery": ["barrel","crafting_table","barrel","bookshelf"],
            "home": ["bookshelf","crafting_table","barrel","bookshelf"],
        }
        parts.extend(zip(extras,decor[kind],strict=False))
        for p,_ in parts:
            x,y,z=p
            base=(x,y-1,z)
            if (p in reserved or original(base) in air or original((x,y+1,z)) not in air
                    or (original(base).endswith("_slab") and state(base)["Properties"]["type"]=="bottom")
                    or not any(original((x,y+h,z)) not in air for h in range(2,43))):
                raise ValueError(("unsupported or uncovered furniture",p))
        x,y,z=cabinet
        parts.append(((x,y+1,z),"lantern"))
        if extras:
            x,y,z=extras[0]
            if decor[kind][0]!="loom":
                parts.append(((x,y+1,z),"potted_fern" if kind in ("home","market") else "potted_blue_orchid"))
        for p,b in parts:
            if p in writes or original(p)!="air":raise ValueError(("overlap",p))
            writes[p]=b
        rows.append(" ".join(["minas_tirith",fmt(key),"city_"+station,fmt(entry),"0",
                              *(fmt(p)+"="+b for p,b in parts)]))
