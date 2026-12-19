"""Fit occupied-city interiors against the static atlas and the 0.10.3 repair plans."""
from collections import Counter, deque
from pathlib import Path
from functools import lru_cache
from residences import air, block

root = Path(__file__).resolve().parents[2] / "src/main/resources/marches"
cities = {"nogrod", "dol_amroth"}
def pos(s):
    return tuple(map(int,s.split(",")))
def fmt(p):
    return ",".join(map(str,p))
def shift(p,x=0,y=0,z=0):
    return p[0]+x,p[1]+y,p[2]+z
def near(p):
    return [shift(p,x,0,z) for x,z in ((1,0),(0,1),(-1,0),(0,-1))]

previous, homes, taken, writes = {}, {}, set(), {}
for line in (root/"indoor.tsv").read_text().splitlines():
    previous[tuple(map(int,line.split()[:3]))]="air"
for line in (root/"repairs.tsv").read_text().splitlines():
    city,key,a,b,*changes=line.split()
    if city not in cities:continue
    homes[pos(key)]=(city,pos(a),[pos(v) for v in b.split(";") if v!="-"],True)
    for c in changes:
        xyz,change=c.split("=")
        previous[pos(xyz)]=change.split(">")[1].split("/")[0].split(":")[-1]
for line in (root/"residences.tsv").read_text().splitlines():
    row=line.split()
    if not row or row[0] not in cities:continue
    pts=[tuple(map(int,row[j:j+3])) for j in range(1,len(row)-2,3)]
    homes.setdefault(pts[0],(row[0],pts[1],pts[2:],False))
    taken.update(pts)
for _,a,beds,_ in homes.values():
    for p in [a,*beds]:
        taken.update((p,shift(p,y=1),shift(p,y=-1)))
taken.update(previous)

@lru_cache(None)
def original(p):
    return previous[p] if p in previous else block(*p)
def at(p):
    return writes.get(p) or original(p)
def vacant(p):
    return p not in taken and at(p)=="air"
def solid(p):
    b=at(p)
    return b in {"stone","blue_rock","grass_block","dirt","calcite","smooth_quartz","polished_andesite","polished_deepslate"} or b.endswith(("_bricks","_planks","_tiles","_terracotta","_concrete","_wool","_log"))
def put(p,b):
    if vacant(p):
        writes[p]=b
        return True
    return False

rows=[]
def finish(key,kind,start):
    city,a,beds,repair=homes[key]
    changes=[fmt(p)+"="+writes[p] for p in sorted(writes.keys()-start)]
    if changes:
        rows.append(" ".join([city,fmt(key),kind,fmt(a),str(int(repair)),*changes]))

# Relative coordinates measured from the accessible side of each bunk.
def lodge(key,bounds,height,openings,fixtures):
    city,a,beds,_=homes[key]
    before=set(writes)
    x0,x1,z0,z1=bounds
    dwarf=city=="nogrod"
    base,post,trim,roof,glass=("deepslate_bricks","polished_basalt","chiseled_stone_bricks","deepslate_tiles","orange_stained_glass") if dwarf else ("smooth_quartz","quartz_pillar","chiseled_quartz_block","blue_terracotta","light_blue_stained_glass")
    def place(x,y,z,b):
        put(shift(a,x,y,z),b)
    for x in range(x0,x1+1):
        for z in range(z0,z1+1):
            rim=x in (x0,x1) or z in (z0,z1)
            corner=x in (x0,x1) and z in (z0,z1)
            place(x,-1,z,base if rim else ("spruce_planks" if dwarf else "birch_planks"))
            if corner:
                for d in range(2,14):
                    if not vacant(shift(a,x,-d,z)):break
                    place(x,-d,z,base)
            if rim:
                for y in range(height):
                    if (x,z) in openings and y<3:continue
                    material=post if corner else glass if y in (1,2) else base
                    if y==height-1:material=trim if corner else ("dark_oak_planks" if dwarf else "quartz_bricks")
                    place(x,y,z,material)
            place(x,height,z,base if rim else roof)
            if not rim and height>=4:place(x,height+1,z,roof)
            if corner:place(x,height+1,z,trim)
    if key==(-23280,97,-12288):
        for d in range(14):
            for x in (-2,2):
                for depth in range(d+1,d+8):
                    if not vacant(shift(a,x,-depth,4+d)):break
                    place(x,-depth,4+d,"deepslate_bricks")
                if d%4==0:
                    place(x,-d,4+d,"chiseled_stone_bricks")
                    place(x,1-d,4+d,"lantern")
    for x,y,z,material in fixtures:
        place(x,y,z,material)
    finish(key,"lodge",before)

lodge((-23280,97,-12288),(-3,3,-2,3),4,{(0,3),(3,1)},[
    (-2,0,0,"blast_furnace"),(-2,0,1,"smithing_table"),(-2,1,1,"lantern"),
    (-2,0,2,"barrel"),(2,0,2,"crafting_table"),(2,1,2,"lantern"),(1,0,2,"bookshelf"),
    (1,1,2,"bookshelf"),(-1,0,2,"spruce_stairs"),*[(x,-1-d,4+d,"stone_brick_stairs/north") for d in range(15) for x in (-1,0,1)]])
lodge((-23337,80,-11454),(-2,2,-2,2),3,{(-1,2),(-2,1)},[
    (0,0,-1,"barrel"),(0,1,-1,"lantern"),(-1,0,-1,"crafting_table"),
    *[(x,-1,z,"deepslate_bricks") for x in (-2,-1) for z in range(3,9)]])
lodge((43672,85,77018),(-3,3,-3,3),5,{(-3,2),(-1,3),(3,0),(0,3)},[
    (1,0,0,"barrel"),(2,0,1,"quartz_pillar"),(1,0,1,"quartz_pillar"),(2,0,0,"cartography_table"),
    (2,0,-1,"bookshelf"),(2,1,-1,"bookshelf"),(2,2,-1,"lantern"),
    *[(x,-1,z,"quartz_bricks") for x in (-5,-4) for z in range(1,4)]])
lodge((43757,105,77111),(-3,1,-3,2),4,{(-2,-3)},[
    (-2,0,-1,"loom"),(-2,1,-1,"lantern")])
lodge((43946,84,76858),(-1,2,-3,1),3,{(1,1),(2,0),(-1,0)},[
    (1,0,-2,"barrel"),(1,1,-2,"lantern"),(1,0,-1,"cartography_table"),
    *[(x,-1,z,"quartz_bricks") for x in range(1,4) for z in range(0,7)],
    *[(3,0,z,"smooth_quartz") for z in range(1,7)],(0,-1,6,"quartz_bricks"),(2,0,6,"lantern")])

def walkable(p):
    return at(p) in air and at(shift(p,y=1)) in air and solid(shift(p,y=-1))

def furnish(key):
    city,a,beds,repair=homes[key]
    if not beds or not walkable(a):return
    # Only furnish recessed sides of covered rooms. Preserve the whole local
    # walking loop, including all existing approaches to beds and doors.
    todo=deque([a])
    floor={a}
    while todo:
        p=todo.popleft()
        for q in near(p):
            if q in floor or abs(q[0]-a[0])+abs(q[2]-a[2])>7:continue
            if walkable(q):
                floor.add(q)
                todo.append(q)
    if len(floor)<10:return
    def suitable(p):
        if not vacant(p) or not vacant(shift(p,y=1)):return False
        if not any(solid(shift(p,y=h)) for h in range(3,7)):return False
        if any(at(n).endswith(("_door","_bed","_chest","_trapdoor","_ladder")) or at(n) in ("chest","barrel","ladder","furnace") for n in near(p)):return False
        return any(solid(n) and solid(shift(n,y=1)) for n in near(p))
    options={p for p in floor if suitable(p)}
    for p in sorted(options,key=lambda q:(sum(n in floor for n in near(q)),q)):
        for q in near(p):
            if q not in options:continue
            left=floor-{p,q}
            if any(not any(n in left for n in near(v)) for v in (p,q)):continue
            seen={a}
            todo=deque([a])
            while todo:
                for n in near(todo.popleft()):
                    if n in left and n not in seen:
                        seen.add(n)
                        todo.append(n)
            if seen!=left:continue
            before=set(writes)
            styles=(("smithing_table","blast_furnace"),("crafting_table","barrel"),("stonecutter","bookshelf")) if city=="nogrod" else (("loom","barrel"),("cartography_table","bookshelf"),("smoker","barrel"),("crafting_table","bookshelf"))
            bench,cabinet=styles[(key[0]+key[2]*7+key[1])%len(styles)]
            put(p,bench)
            put(q,cabinet)
            put(shift(q,y=1),"lantern")
            # A separate reading or dining nook, with a chair facing the room.
            for seat in sorted(options,key=lambda n: (-abs(n[0]-p[0])-abs(n[2]-p[2]),n)):
                if seat not in left or seat in near(p)+near(q):continue
                for table in near(seat):
                    if table not in options or table not in left:continue
                    space=left-{seat,table}
                    if any(not any(n in space for n in near(v)) for v in (seat,table,p,q)):continue
                    seen={a}
                    todo=deque([a])
                    while todo:
                        for n in near(todo.popleft()):
                            if n in space and n not in seen:
                                seen.add(n)
                                todo.append(n)
                    if seen!=space:continue
                    facing=next((d for d,n in zip(("east","south","west","north"),near(seat)) if solid(n)),None)
                    if not facing:continue
                    put(seat,("spruce_stairs" if city=="nogrod" else "birch_stairs")+"/"+facing)
                    put(table,"bookshelf" if cabinet=="barrel" else "barrel")
                    put(shift(table,y=1),"flower_pot" if city=="dol_amroth" else "lantern")
                    break
                else:continue
                break
            finish(key,bench,before)
            return

special={row.split()[1] for row in rows}
for key in sorted(homes):
    if fmt(key) not in special:furnish(key)
# NOG-02. The original address is the basement workbench. Keep its ID,
# and register a separate bunk upstairs on the street level after installation.
def street_room(key, north, trade, colour):
    city, _, beds, repaired = homes[key]
    assert city == "nogrod" and not beds and not repaired and at(key) == "crafting_table"
    def point(depth, side, height=0):
        dx, dz = (side-2, depth) if north else (depth, side+2)
        return shift(key, dx, 4+height, dz)
    assert at(point(-7,0)) == "dark_oak_fence_gate"
    route = ([point(i,0) for i in range(-10,-1) if i != -7] +
             [point(-2,j) for j in range(-4,0)] + [point(i,-4) for i in range(-1,3)])
    for p in route:
        assert solid(shift(p,y=-1)) and (at(p) in air or at(p).endswith("_carpet")) and at(shift(p,y=1)) in air, p
    before = set(writes)
    facing = "south" if north else "east"
    for h,half in enumerate(("lower","upper")):
        gate = point(-7,0,h)
        if at(gate) != "dark_oak_fence_gate" or gate in taken:
            raise ValueError(("unexpected entry",gate))
        writes[gate] = f"spruce_door/{facing}/{half}"
    for i,j,h,block_name in [
        (3,-4,0,f"{colour}_bed/{facing}/foot"), (4,-4,0,f"{colour}_bed/{facing}/head"),
        (4,-3,0,trade), (3,-5,0,"barrel"), (3,-5,1,"lantern")]:
        p = point(i,j,h)
        if not h and (not solid(shift(p,y=-1)) or at(shift(p,y=1)) not in air):
            raise ValueError(("unsafe fixture", p))
        if not put(p,block_name):
            raise ValueError(("occupied",p))
    access = point(2,-4)
    assert walkable(access) and walkable(point(3,-3))
    changes = [fmt(p)+"="+writes[p] for p in sorted(writes.keys()-before)]
    rows.append(" ".join([city,fmt(key),trade,fmt(access),"0",*changes]))

for key,north,trade,colour in [
    ((-23881,66,-11032), True, "smithing_table", "blue"),
    ((-23881,137,-10931), True, "stonecutter", "cyan"),
    ((-23872,83,-10972), False, "smoker", "red"),
    ((-23762,103,-11107), False, "smithing_table", "blue"),
    ((-23760,144,-11598), True, "stonecutter", "cyan"),
    ((-23453,121,-10827), True, "smoker", "red"),
    ((-23318,83,-11486), True, "smithing_table", "blue"),
    ((-23316,99,-12147), False, "stonecutter", "cyan"),
    ((-23284,139,-10896), True, "smoker", "red"),
    ((-23207,97,-11170), True, "smithing_table", "blue"),
]:
    street_room(key,north,trade,colour)

# DOL-02. Surveyed terraces. Anchor IDs and existing bed ownership stay intact.
def terraces():
    survey = Path(__file__).with_name("dol02.tsv")
    occupied = {row.split()[1] for row in rows}
    routes = set()
    for line in survey.read_text(encoding="utf8").splitlines():
        if not line or line.startswith("#"):
            continue
        anchor, camera, path, fixtures = line.split("\t")
        key = pos(anchor)
        city, access, beds, repaired = homes[key]
        if city != "dol_amroth" or not beds or anchor in occupied:
            raise ValueError(("invalid terrace", anchor))
        occupied.add(anchor)
        route = [pos(p) for p in path.split()]
        for p, q in zip(route, route[1:]):
            if abs(p[0]-q[0])+abs(p[2]-q[2]) != 1 or abs(p[1]-q[1]) > 1:
                raise ValueError(("disconnected terrace", p, q))
        routes.update(v for p in route for v in (p,shift(p,y=1)))
        changes = []
        for item in fixtures.split():
            offset, name = item.split("=")
            p = shift(key,*pos(offset))
            if name.startswith("oak_door/"):
                if at(p)!="oak_door" or at(shift(p,y=-1))!="oak_door":
                    raise ValueError(("unexpected doorway",p))
                writes[p] = name
            elif not put(p,name):
                raise ValueError(("occupied terrace",p))
            changes.append(fmt(p)+"="+name)
        station = changes[0].split("=")[1]
        if station not in ("smithing_table","smoker","stonecutter"):
            raise ValueError(("unknown terrace trade",station))
        rows.append(" ".join([city,anchor,"terrace_"+station,fmt(access),str(int(repaired)),*changes]))
    for p in routes:
        if p in writes and not writes[p].startswith("oak_door/"):
            raise ValueError(("blocked terrace path",p))

terraces()
# The earlier districts are generated first to keep their exact plans on upgrade.
import seven

def city_wave():
    from residences import state
    groups = {
        "gondor": {"dol_amroth","pelargir","linhir","osgiliath_east","osgiliath_west","cair_andros","minas_tirith"},
        "dwarves": {"nogrod","belegost","erebor","baraz_dum","khazad_dum"},
        "north": {"dale_city","long_lake","edoras"},
    }
    region = {town:g for g,towns in groups.items() for town in towns}
    palettes = {
        "gondor": ("smoker","stonecutter","smithing_table","smoker"),
        "dwarves": ("smithing_table","stonecutter","smithing_table","smoker"),
        "north": ("smoker","smithing_table","stonecutter","smoker"),
    }
    for line in (root/"repairs.tsv").read_text().splitlines():
        city,key,a,b,*edits = line.split()
        if city not in region or city in cities:continue
        homes[pos(key)] = city,pos(a),[pos(v) for v in b.split(";") if v!="-"],True
        for edit in edits:
            xyz,change = edit.split("=")
            previous[pos(xyz)] = change.split(">")[1].split("/")[0].split(":")[-1]
    planned = set(seven.addresses())
    for line in (root/"residences.tsv").read_text().splitlines():
        if line in planned:continue
        parts = line.split(" !")[0].split()
        if not parts or parts[0] not in region:continue
        key,a,*beds = zip(*[iter(map(int,parts[1:]))]*3,strict=True)
        homes.setdefault(key,(parts[0],a,beds,False))
        taken.update((key,a,*beds))
    taken.update(previous)
    for _,a,beds,_ in homes.values():
        for p in (a,*beds):
            taken.update(shift(p,y=h) for h in (-1,0,1))
    for line in Path(__file__).with_name("dol02.tsv").read_text().splitlines():
        if line and not line.startswith("#"):
            taken.update(pos(v) for v in line.split("\t")[2].split())
    original.cache_clear()
    existing = {row.split()[1] for row in rows}

    @lru_cache(None)
    def base(p):
        b = at(p)
        return solid(p) or b in {"dwarven_bricks_gold","bricks","cobblestone","sandstone","quartz_block","smooth_stone"} or (
            b.endswith("_slab") and state(p).get("Properties",{}).get("type") in ("top","double"))

    def open_tile(p):
        return at(p) in air and at(shift(p,y=1)) in air and base(shift(p,y=-1))

    def connected(space,start):
        seen = {start}
        todo = [start]
        while todo:
            for n in near(todo.pop()):
                if n in space and n not in seen:
                    seen.add(n)
                    todo.append(n)
        return seen

    for key in sorted(homes):
        city,a,beds,repaired = homes[key]
        if city not in region or fmt(key) in existing or not beds or key==a or not open_tile(a):continue
        if not any(at(b).endswith("_bed") and at(shift(b,y=1)) in air for b in beds):continue
        floor = {a}
        todo = [a]
        while todo:
            for v in near(todo.pop()):
                if v in floor or abs(v[0]-a[0])+abs(v[2]-a[2])>6:continue
                if open_tile(v):
                    floor.add(v)
                    todo.append(v)
        if len(floor)<4:continue
        def usable(v):
            if not vacant(v) or not vacant(shift(v,y=1)):return False
            if not any(base(shift(v,y=h)) for h in range(2,7)):return False
            if not any(base(n) and base(shift(n,y=1)) for n in near(v)):return False
            for n in near(v):
                b = at(n)
                if b.endswith(("_door","_bed","_gate","_stairs","_chest","_trapdoor")) or b in ("barrel","chest","ladder","furnace"):return False
                if at(shift(n,y=-1)).endswith("_stairs"):return False
            return True
        options = sorted((v for v in floor if usable(v)),key=lambda v:(sum(w in floor for w in near(v)),v))
        seed = key[0]+7*key[2]+key[1]
        culture = region[city]
        for p in options:
            remaining = floor-{p}
            if not any(n in remaining for n in near(p)) or connected(remaining,a)!=remaining:continue
            cabinet = None
            for q in near(p):
                if q not in options:continue
                free = remaining-{q}
                if all(any(n in free for n in near(v)) for v in (p,q)) and connected(free,a)==free:
                    cabinet=q
                    break
            bench = palettes[culture][seed%4]
            if not cabinet and bench=="stonecutter":bench="smithing_table"
            parts = [(p,bench)]
            if cabinet:
                parts.append((cabinet,"barrel" if seed%2 or culture=="north" else "bookshelf"))
                if bench!="stonecutter" and culture!="dwarves":
                    parts.append((shift(p,y=1),"potted_blue_orchid" if culture=="gondor" else "potted_fern"))
            parts.append((shift(cabinet or p,y=1),"lantern"))
            for v,b in parts:
                if not put(v,b):raise ValueError(("city overlap",city,v))
            changes = [fmt(v)+"="+b for v,b in parts]
            rows.append(" ".join([city,fmt(key),"city_"+bench,fmt(a),str(int(repaired)),*changes]))
            break

    # Fit small rooms from the inside. For a door address, choose the smaller
    # enclosed side and keep both landings and the full aisle network clear.
    capitals = {"minas_tirith":"blue", "erebor":"red", "khazad_dum":"gray", "dale_city":"green"}
    existing = {row.split()[1] for row in rows}
    def room(start):
        if not open_tile(start):return set()
        floor = {start}
        todo = [start]
        while todo and len(floor)<=100:
            for n in near(todo.pop()):
                if n not in floor and (open_tile(n) or (at(n).endswith('_carpet') and base(shift(n,y=-1)) and at(shift(n,y=1)) in air)):
                    floor.add(n)
                    todo.append(n)
        return floor

    def reserved(p):
        return any(at(n).endswith(("_stairs","_door","_gate","ladder","chest"))
                   or at(shift(n,y=-1)).endswith("_stairs") for n in near(p))

    for key,(city,a,beds,repaired) in sorted(homes.items()):
        if city not in capitals or fmt(key) in existing or key==a:continue
        # The brick galleries in Dale are open porches. Erebor's upper
        # guard walk also has a roof, doors and a continuous stone floor.
        if not beds and (city=="dale_city" or (city=="erebor" and key[1]==120)):continue
        if not beds and at(key).endswith("_door"):
            sides = [p for p in near(key) if open_tile(p)]
            if len(sides)!=2:continue
            a = min(sides,key=lambda p:len(room(p)))
        floor = room(a)
        if not open_tile(a) or not 3<=len(floor)<=100:continue
        # A wall torch can occupy the space next to the head. Either bed half
        # provides access, but every previously reachable bed needs a free side.
        def bedside(b):
            facing = state(b).get("Properties",{}).get("facing")
            if not facing:return set(near(b))
            foot = near(b)[("west","north","east","south").index(facing)]
            return set(near(b)+near(foot))
        aisles = [bedside(b)&floor for b in beds]
        if beds and not any(aisles):continue
        options = [p for p in floor if p!=a and vacant(p) and vacant(shift(p,y=1))
                   and sum((x-y)**2 for x,y in zip(p,a))<=121  # Restoration.settle range
                   and not reserved(p) and sum(n in floor for n in near(p))<=3
                   and any(solid(shift(p,y=h)) or at(shift(p,y=h)).endswith(("_slab","_stairs")) for h in range(2,8))]
        options.sort(key=lambda p:(sum(n in floor for n in near(p)),-sum(abs(x-y) for x,y in zip(p,a)),p))
        seed = sum(key)
        def layout():
            for pair in ([()] if beds else [(p,q) for p in options for q in near(p) if q in options]):
                for bench in options:
                    if bench in pair:continue
                    def clear(placed):
                        free = floor-set(placed)
                        return (len(free)>=2 and any(n in free and open_tile(n) for n in near(bench)) and connected(free,a)==free and
                                all(any(n in free for n in near(p)) for p in placed) and
                                all(space&free for space in aisles if space))
                    placed = [*pair,bench]
                    if not clear(placed):continue
                    cabinet = next((n for n in near(bench) if n in options and n not in placed and clear(placed+[n])),None)
                    station = palettes[region[city]][seed%4]
                    if not cabinet and station=="stonecutter":station="smithing_table"
                    parts = [(bench,station)]
                    if cabinet:parts.append((cabinet,"bookshelf" if seed%2 else "barrel"))
                    parts.append((shift(cabinet or bench,y=1),"lantern"))
                    if pair:
                        foot,head = pair
                        facing = ("east","south","west","north")[near(foot).index(head)]
                        color = capitals[city]+"_bed/"+facing
                        parts.extend([(foot,color+"/foot"),(head,color+"/head")])
                    return parts
        parts = layout()
        if not parts:continue
        for p,b in parts:
            if not put(p,b):raise ValueError(("overlap",city,p))
        taken.add(a)
        changes = [fmt(v)+"="+b for v,b in parts]
        rows.append(" ".join([city,fmt(key),"city_"+parts[0][1],fmt(a),str(int(repaired)),*changes]))

city_wave()
seven.furnish(rows,writes,original,fmt)
import living
living.furnish(root, rows, writes, previous, taken, at, original, fmt, pos, shift, near)
print(Counter(row.split()[0] for row in rows),Counter(row.split()[2] for row in rows),len(writes))
(root/"quarters.tsv").write_text("\n".join(rows)+"\n",encoding="utf8")
