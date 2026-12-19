"""Additional interiors for the static atlas. Only previously vacant blocks are eligible."""
from functools import lru_cache
from pathlib import Path
from residences import air, state

def furnish(root, rows, writes, previous, taken, at, original, fmt, pos, shift, near):
    styles = {"khazad_dum":"DWARVEN"}
    for line in (root/"atlas.tsv").read_text().splitlines():
        if not line.strip() or line.startswith("#"): continue
        culture, plan, *towns = line.split()
        if plan not in ("VILLAGE","RUIN"):
            styles.update({t:culture for t in towns if t not in {"archet","combe","staddle","hobbiton"}})
    themes = {
        "DWARVEN": ("smithing_table","stonecutter","smoker","barrel","potted_brown_mushroom"),
        "GONDOR": ("stonecutter","smoker","smithing_table","bookshelf","potted_blue_orchid"),
        "NORTH": ("smoker","smithing_table","smoker","barrel","potted_fern"),
        "ROHAN": ("smoker","smithing_table","stonecutter","barrel","potted_dandelion"),
        "SHIRE": ("smoker","smoker","smithing_table","barrel","potted_poppy"),
        "SHADOW": ("smithing_table","stonecutter","smithing_table","barrel","potted_dead_bush"),
        "EAST": ("stonecutter","smithing_table","smoker","bookshelf","potted_allium"),
        "HARAD": ("smoker","stonecutter","smithing_table","barrel","potted_cactus"),
        "JUNGLE": ("smoker","stonecutter","smoker","barrel","potted_bamboo"),
        "ELVEN": ("smoker","stonecutter","smithing_table","bookshelf","potted_lily_of_the_valley"),
    }
    # Retain the four work positions occupied in the 0.18 migration tour.
    taken.update({(52901,68,57397),(59355,63,81825),(78797,101,61866),(106318,68,152692)})
    used = {pos(l.split()[1]) for l in rows}
    for name in ("apartments","citadel"):
        for line in (root/(name+".tsv")).read_text().splitlines():
            for s in line.split():
                if "=" in s: taken.add(pos(s.split("=")[0]))
    repairs = {}
    for line in (root/"repairs.tsv").read_text().splitlines():
        t,k,a,b,*changes = line.split()
        repairs[pos(k)] = pos(a),[pos(v) for v in b.split(";") if v!="-"]
        for change in changes:
            p,v = change.split("=")
            previous[pos(p)] = v.split(">")[1].split("/")[0].split(":")[-1]
            taken.add(pos(p))
    original.cache_clear()
    homes = []
    for line in (root/"residences.tsv").read_text().splitlines():
        if not line or line.startswith("#"):continue
        t,*xyz=line.split(" !")[0].split()
        k,a,*beds=zip(*[iter(map(int,xyz))]*3,strict=True)
        if k in repairs:a,beds=repairs[k]
        taken.update([k,a,*beds])
        if t in styles and k not in used and a!=k and beds:homes.append((t,k,a,beds))
    @lru_cache(150000)
    def structural(p):
        b=original(p)
        return (b.endswith(("_bricks","_brick","_planks","_tile","_tiles","_concrete","_terracotta","_wool","_log","_wood","_rock"))
                or b in {"stone","smooth_stone","cobblestone","bricks","sandstone","smooth_sandstone","cut_sandstone","quartz_block","smooth_quartz","calcite","polished_andesite","polished_deepslate","hay_block","bookshelf","packed_mud","polished_basalt","blackstone","cut_copper","weathered_cut_copper"}
                or b.endswith("_slab") and state(p).get("Properties",{}).get("type") in ("top","double"))
    def clear(p):
        return at(p) in air and at(shift(p,y=1)) in air and structural(shift(p,y=-1))
    def reach(start, tiles):
        todo=[start]
        seen={start}
        while todo:
            for p in near(todo.pop()):
                if p in tiles and p not in seen:
                    seen.add(p)
                    todo.append(p)
        return seen
    def wall(p):
        return any(structural(n) and structural(shift(n,y=1)) for n in near(p))
    def sheltered(p):
        return any((styles[t]=="SHIRE" and original(shift(p,y=h))=="dirt") or structural(shift(p,y=h)) or original(shift(p,y=h)).endswith(("_stairs","_slab")) for h in range(2,10))
    def aisle(p):
        return any(at(n).endswith(("_stairs","_door","_gate","_trapdoor","_bed","_chest","ladder","barrel","chest","furnace"))
                   or at(n).startswith("stairs_") or at(shift(n,y=-1)).endswith("_stairs") for n in near(p))
    for t,k,a,beds in sorted(homes):
        if not clear(a):continue
        if not any(at(b).endswith("_bed") and at(shift(b,y=1)) in air and sum((i-j)**2 for i,j in zip(b,a))<=121 for b in beds):continue
        tiles={a}
        todo=[a]
        while todo:
            for p in near(todo.pop()):
                if p not in tiles and abs(p[0]-a[0])+abs(p[2]-a[2])<=9 and clear(p):
                    tiles.add(p)
                    todo.append(p)
        if not any(tiles.intersection(near(b)+[m for n in near(b) if at(n).endswith("_bed") for m in near(n)]) for b in beds):continue
        def fits(p):
            return (p!=a and p not in taken and shift(p,y=1) not in taken and at(p)=="air"
                    and at(shift(p,y=1))=="air" and wall(p) and not aisle(p) and sheltered(p))
        options=sorted((p for p in tiles if fits(p)),key=lambda p:(sum(n in tiles for n in near(p)),-sum(abs(i-j) for i,j in zip(a,p)),p))
        # Keep the stove on the north side of the double room at Cair Andros.
        if k==(78802,101,61870):
            options=[(78798,101,61867)]
            assert options[0] in tiles and options[0] not in taken
        if k==(106318,68,152689):
            options=[(106317,68,152692)]
            assert options[0] in tiles and options[0] not in taken
        placed=[]
        for p in options:
            if placed and not any(p in near(q) for q in placed):continue
            rest=tiles-set(placed)-{p}
            if len(rest)<4 or reach(a,rest)!=rest or any(not rest.intersection(near(q)) for q in placed+[p]):continue
            placed.append(p)
            if len(placed)==3:break
        if not placed:continue
        theme=themes[styles[t]]
        job=theme[(k[0]+k[1]+7*k[2])%3]
        if job=="stonecutter" and len(placed)==1:job="smithing_table"
        parts=[(placed[0],job)]
        if len(placed)>1:
            parts.append((placed[1],theme[3]))
            if job!="stonecutter":parts.append((shift(placed[0],y=1),theme[4]))
        if len(placed)>2:parts.append((placed[2],"crafting_table" if job!="smoker" else "composter"))
        parts.append((shift(placed[min(1,len(placed)-1)],y=1),"lantern"))
        # A separate reading or dining corner. Keep the same connected floor,
        # including all surviving routes to the bed, door and station.
        if len(tiles)>=22:
            for q in options:
                if any(sum(abs(i-j) for i,j in zip(q,p))<3 for p in placed):continue
                for seat in near(q):
                    if seat not in options or seat in placed:continue
                    free=tiles-set(placed)-{seat,q}
                    if reach(a,free)!=free or any(not free.intersection(near(p)) for p in placed+[q,seat]):continue
                    facing=("west","north","east","south")[near(seat).index(q)]
                    wood={"ELVEN":"birch","ROHAN":"spruce","SHIRE":"oak","NORTH":"spruce",
                          "HARAD":"acacia","JUNGLE":"jungle","EAST":"mangrove"}.get(styles[t],"dark_oak")
                    parts.extend([(seat,wood+"_stairs/"+facing),(q,wood+"_planks"),
                                  (shift(q,y=1),theme[4] if len(placed)==1 else "flower_pot")])
                    break
                else:continue
                break
        for p,b in parts:
            assert p not in writes and original(p)=="air"
            writes[p]=b
        rows.append(" ".join([t,fmt(k),"city_"+job,fmt(a),str(int(k in repairs)),*(fmt(p)+"="+b for p,b in parts)]))
    # Second pass for 0.18 workshops. Never change their original plan IDs.
    accents=[]
    for line in rows:
        t,key,style,entry,_,*items=line.split()
        if t not in {"nogrod","belegost","erebor","khazad_dum","dale_city"} or not style.startswith("city_"): continue
        a=pos(entry)
        if not clear(a):continue
        tiles={a}
        todo=[a]
        while todo:
            for p in near(todo.pop()):
                if p not in tiles and abs(p[0]-a[0])+abs(p[2]-a[2])<=9 and clear(p):
                    todo.append(p)
                    tiles.add(p)
        fixtures={pos(i.split("=")[0]) for i in items}
        choices=sorted(p for p in tiles if fits(p) and not fixtures.intersection(near(p)))
        # In the compact houses of Dale the floor is already occupied by
        # carpets and seats. Suspend a lamp from an intact beam instead.
        if t=="dale_city" or not choices or len(tiles)<10:
            for q in sorted(tiles,key=lambda v:(-sum((i-j)**2 for i,j in zip(v,a)),v)):
                if q in taken or aisle(q) or min((sum((i-j)**2 for i,j in zip(q,u)) for u in fixtures),default=0)<9:continue
                lamp=next((shift(q,y=h) for h in (2,3,4)
                           if all(at(shift(q,y=k))=="air" for k in range(2,h+1))
                           and structural(shift(q,y=h+1)) and not original(shift(q,y=h+1)).endswith("_slab")),None)
                if lamp is None or lamp in taken:continue
                writes[lamp]="lantern/hanging"
                accents.append(key+" "+fmt(lamp)+"=lantern/hanging")
                break
            continue
        for q in choices:
            rest=tiles-{q}
            if reach(a,rest)!=rest or not rest.intersection(near(q)):continue
            decoration="potted_fern" if t=="dale_city" else "potted_brown_mushroom"
            parts=[(q,"bookshelf" if "barrel" in line else "crafting_table"),(shift(q,y=1),decoration)]
            for p,b in parts:writes[p]=b
            accents.append(" ".join([key,*(fmt(p)+"="+b for p,b in parts)]))
            break
    # The single berth in the elven lodge has a carpeted cross aisle.
    # Keep the entire strip between the bed and the main carpet empty.
    k=(78385,67,-12451)
    a=(78385,67,-12449)
    if k not in used:
        parts=[((78385,67,-12447),"smithing_table"),((78384,67,-12447),"bookshelf"),
               ((78384,68,-12447),"lantern"),((78385,68,-12447),"potted_fern")]
        assert clear((78385,67,-12448)) and clear(a) and all(at((x,67,-12448))=="green_carpet" for x in range(78381,78385))
        for p,b in parts:
            assert at(p)=="air" and p not in taken
            writes[p]=b
        rows.append(" ".join(["thranduil_halls",fmt(k),"city_smithing_table",fmt(a),"0",*(fmt(p)+"="+b for p,b in parts)]))
    # Stone halls without individual door markers. Bed and workbench share
    # a back wall. Preserve two complete rows of circulation space.
    # The west gate economy has its own hall behind the mountain entrance.
    # Its western side room already has a table and benches on the east side.
    k=(41690,88,18380)
    a=(41695,88,18383)
    assert all(clear((x,88,z)) for x in range(41692,41698) for z in (18381,18382,18383))
    parts=[((41691,88,18382),"gray_bed/north/foot"),((41691,88,18381),"gray_bed/north/head"),
           ((41692,88,18380),"smithing_table"),((41691,88,18380),"barrel"),((41691,89,18380),"lantern")]
    for p,b in parts:
        assert p not in taken and at(p)=="air" and sheltered(p)
        writes[p]=b
    addresses=[" ".join(["west_gate",*map(str,k+a)])]
    rows.append(" ".join(["west_gate",fmt(k),"city_smithing_table",fmt(a),"0",*(fmt(p)+"="+b for p,b in parts)]))
    for line in (Path(__file__).with_name("alcoves.tsv")).read_text().splitlines():
        if not line or line.startswith("#"):continue
        t,*coords=line.split()
        x,y,z,dx,dz,d=map(int,coords)
        def point(u,v):return x+u*d*dz+v*dx,y,z-u*d*dx+v*dz
        k=point(0,-1)
        a=point(1,2)
        assert structural(k) and all(clear(point(i,h)) for i in range(4) for h in range(3)),line
        assert all(sheltered(point(i,0)) for i in range(4)),line
        assert all(k!=pos(s.split()[1]) for s in rows)
        color={"rivendell":"cyan","helms_deep":"green","minas_morgul":"black","fornost":"gray"}[t]
        facing=("east","south","west","north")[near(point(1,0)).index(point(0,0))]
        bed=color+"_bed/"+facing
        job=themes[styles[t]][(x+z+y)%3]
        parts=[(point(1,0),bed+"/foot"),(point(0,0),bed+"/head"),(point(2,0),job),
               (point(3,0),themes[styles[t]][3]),(shift(point(3,0),y=1),"lantern")]
        for p,b in parts:
            assert at(p)=="air" and p not in taken,line
            writes[p]=b
        addresses.append(" ".join([t,*map(str,k+a)]))
        rows.append(" ".join([t,fmt(k),"city_"+job,fmt(a),"0",*(fmt(p)+"="+b for p,b in parts)]))
    # Second wave. Explore connected covered floors from actual entrances.
    # Keep all previous keys and reserve both sides of every existing aisle.
    fixed = {line.split()[0] for line in Path("docs/inn-tour.tsv").read_text(encoding="utf8").splitlines()[1:]
             if line.split()[3]=="1"}
    entries = []
    keys = {pos(line.split()[1]) for line in rows}
    reserved = set(keys)
    for line in (root/"residences.tsv").read_text().splitlines()+addresses:
        if not line or line.startswith("#"):continue
        t,*xyz=line.split(" !")[0].split()
        k,a,*beds=zip(*[iter(map(int,xyz))]*3,strict=True)
        reserved.add(k)
        if k in repairs:a,beds=repairs[k]
        if t in fixed and a!=k:
            entries.append((k in keys or bool(beds) or k in repairs,t,k,a))
    for line in rows:
        t,key,_,entry,_,*items=line.split()
        taken.add(pos(entry))
        if t in fixed:entries.append((True,t,pos(key),pos(entry)))
        for item in items:
            p,b=item.split("=")
            if "_bed/" in b or b in ("smithing_table","stonecutter","smoker"):
                taken.update(near(pos(p)))
    for s in accents:
        for item in s.split()[1:]:
            p,b=item.split("=")
            writes[pos(p)]=b
    colors=dict(zip(themes,("gray","blue","brown","green","yellow","black","red","orange","lime","cyan")))
    woods=dict(zip(themes,("dark_oak","dark_oak","spruce","spruce","oak","dark_oak","mangrove","acacia","jungle","birch")))
    compact=set("annuminas dale_city fornost isengard tharbad thranduil_halls west_gate".split())
    for line in Path(__file__).with_name("hall_seeds.tsv").read_text().splitlines():
        t,x,y,z=line.split()
        k=int(x),int(y),int(z)
        for p in near(k):
            if clear(p):
                entries.append((True,t,k,p))
                break
    processed=set()
    added=[]
    for occupied,t,k,a in sorted(set(entries)):
        if a in processed or not clear(a):continue
        processed.add(a)
        theme=themes[styles[t]]
        todo=[a]
        tiles={a}
        while todo:
            for p in near(todo.pop()):
                if p in tiles or abs(p[0]-a[0])+abs(p[2]-a[2])>10:continue
                if clear(p):tiles.add(p);todo.append(p)
        if len(tiles)<(8 if t in compact else 10):continue
        def roof(p):
            return sheltered(p) or any(structural(shift(p,y=h)) for h in range(10,18))
        def available(p):
            return (p in tiles and p not in taken and p!=a and shift(p,y=1) not in taken
                    and at(p)=="air" and at(shift(p,y=1))=="air" and not aisle(p))
        options={p for p in tiles if (wall(p) or t in compact) and available(p) and roof(p)}
        if len(options)<3:continue
        def dist(p,q):return sum((i-j)**2 for i,j in zip(p,q))
        gap=2 if t in compact else 3
        def layout():
            for head in sorted(options,key=lambda p:(sum(n in tiles for n in near(p)),-dist(p,a),p)):
                if dist(head,a)>110:continue
                if any(at((x,head[1],z)).endswith("_bed") or "_bed/" in at((x,head[1],z))
                       for x in range(head[0]-gap,head[0]+gap+1) for z in range(head[2]-gap,head[2]+gap+1)):continue
                for foot in near(head):
                    if foot not in options:continue
                    for back in near(head):
                        if not structural(back) or not structural(shift(back,y=1)) or back in reserved:continue
                        if at(back)!=original(back) or back in writes or back in taken:continue
                        if original(back)=="bookshelf":continue
                        dx,dz=head[0]-back[0],head[2]-back[2]
                        if dx*(foot[0]-head[0])+dz*(foot[2]-head[2]):continue
                        front=[shift(q,dx,0,dz) for q in (head,foot)]
                        if not set(front)<=tiles or not all(roof(q) for q in front):continue
                        for station in sorted(options-{foot,head},key=lambda p:(dist(p,foot),p)):
                            if not wall(station) or dist(station,foot)>36 or station in front:continue
                            base=[head,foot,station]
                            rest=tiles-set(base)
                            if not rest.intersection(near(station)) or reach(a,rest)!=rest:continue
                            if occupied and (len(tiles)<(10 if t in compact else 20) or dist(a,head)>100):continue
                            # Each new room must have a usable approach outside its furniture.
                            if not any(dist(p,head)>=(9 if t in compact else 16) for p in rest):continue
                            def extend(more):
                                free=tiles-set(base+more)
                                return reach(a,free)==free and all(free.intersection(near(q)) for q in base+more)
                            for q in near(station):
                                if q in options and wall(q) and q not in base+front and extend([q]):
                                    base.append(q);break
                            if len(tiles)>=32:
                                for q in sorted(options-set(base+front)):
                                    if not wall(q) or min(dist(q,v) for v in base)<9:continue
                                    seat=next((s for s in near(q) if s in options and wall(s) and s not in base+front and extend([q,s])),None)
                                    if seat:
                                        base.extend([q,seat]);break
                            return back,base,front
        result=layout()
        if not result:continue
        back,base,front=result
        head,foot,station,*extra=base
        key=back if occupied else k
        if key in keys:continue
        if not occupied and (at(k) in ("barrel","chest","hearth") or k in writes):continue
        facing=("east","south","west","north")[near(foot).index(head)]
        bed=colors[styles[t]]+"_bed/"+facing
        job=theme[(head[0]+head[2]+head[1])%3]
        parts=[(head,bed+"/head"),(foot,bed+"/foot"),(station,job)]
        if len(extra)%2:
            cabinet=extra.pop(0)
            parts.extend([(cabinet,theme[3]),(shift(cabinet,y=1),"lantern")])
        else:
            if job=="stonecutter":job="smithing_table";parts[2]=(station,job)
            parts.append((shift(station,y=1),"lantern"))
        if extra:
            table,seat=extra
            wood=woods[styles[t]]
            direction=("west","north","east","south")[near(seat).index(table)]
            parts.extend([(table,wood+"_planks"),(seat,wood+"_stairs/"+direction),(shift(table,y=1),theme[4])])
        for p,b in parts:
            assert original(p)=="air" and p not in writes and p not in taken
            writes[p]=b
        if occupied:addresses.append(" ".join([t,*map(str,key+a)]))
        taken.update(front+near(station)+[a,key])
        keys.add(key)
        reserved.add(key)
        rows.append(" ".join([t,fmt(key),"hall_"+job,fmt(a),"0",*(fmt(p)+"="+b for p,b in parts)]))
        added.append((t,key,a,head,len(tiles),len(parts)))
    print("second wave",len(added),len(set(v[0] for v in added)),sorted(fixed-set(v[0] for v in added)))
    # Three occupied northern workshops have no spare bedrooms. Retain their
    # existing beds and work positions. The lamp hangs above the passage.
    north = {
        "795,54,-9041": [((795,82,-9049),"bookshelf"),((795,83,-9049),"potted_fern")],
        "21677,80,19604": [((21677,84,19608),"lantern/hanging")],
        "11072,56,-9862": [((11069,56,-9865),"bookshelf"),((11069,57,-9865),"lantern"),
                          ((11070,56,-9865),"crafting_table"),((11070,57,-9865),"potted_fern")],
    }
    for key,parts in north.items():
        assert pos(key) in keys
        for p,b in parts:
            assert original(p)=="air" and p not in writes and p not in taken, p
            writes[p]=b
        accents.append(" ".join([key,*(fmt(p)+"="+b for p,b in parts)]))
    (root/"workshop_details.tsv").write_text("\n".join(accents)+"\n",encoding="utf8")
    (root/"alcoves.tsv").write_text("\n".join(addresses)+"\n",encoding="utf8")
