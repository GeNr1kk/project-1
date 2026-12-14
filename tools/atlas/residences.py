"""Index structural markers from the complete baked map, including distant quarters."""
import json, re, struct, sys, zlib
from collections import defaultdict, Counter, deque
from functools import lru_cache
from itertools import chain
from pathlib import Path
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from check_static_map import read_nbt

root = Path("build/atlas/marches/atlas/region")
marker = re.compile(rb"(_door|_bed|:bed(?!rock)|:door|:furnace|:crafting_table|:hearth|:fireplace|:barrel|:bookshelf)")
def scan(plan, output):
    chunks = defaultdict(list)
    for name, sites in plan.items():
        for x,z in sites:
            chunks[x,z].append(name)
    counts = Counter()
    with output.open("w") as dest:
        for file in sorted(root.glob("r.*.mca")):
            _,rx,rz,_ = file.name.split(".")
            with file.open("rb") as f:
                index = f.read(4096)
                for i in range(1024):
                    x,z = int(rx)*32+i%32,int(rz)*32+i//32
                    if (x,z) not in chunks: continue
                    offset=int.from_bytes(index[i*4:i*4+3],"big")
                    if not offset: continue
                    f.seek(offset*4096)
                    size,codec=struct.unpack(">IB",f.read(5))
                    assert codec==2
                    data=zlib.decompress(f.read(size-1))
                    if not marker.search(data): continue
                    for sec in read_nbt(data)["sections"]:
                        states=sec.get("block_states",{})
                        labels={}
                        for j,b in enumerate(states.get("palette",[])):
                            k=b["Name"]
                            if not marker.search(k.encode()): continue
                            prop=b.get("Properties",{})
                            if prop.get("half")=="upper" or prop.get("part")=="foot":continue
                            labels[j]=(k,prop.get("facing","-"))
                        if not labels or "data" not in states: continue
                        bits=max(4,(len(states["palette"])-1).bit_length())
                        mask=(1<<bits)-1
                        n=64//bits
                        for w,(value,) in enumerate(struct.iter_unpack(">Q",states["data"])):
                            if not value and 0 not in labels: continue
                            for sub in range(min(n,4096-w*n)):
                                k=value&mask
                                value>>=bits
                                if k not in labels:continue
                                b,face=labels[k]
                                idx=w*n+sub
                                counts[b]+=1
                                print(",".join(chunks[x,z]),x*16+idx%16,sec["Y"]*16+idx//256,z*16+idx//16%16,b,face,file=dest)
    print(counts.most_common(35))

# A survey looks only at static blocks. Never derive addresses from a player's save.
@lru_cache(256)
def chunk(x,z):
    file = root/f"r.{x//32}.{z//32}.mca"
    if not file.exists(): return {}
    with file.open("rb") as f:
        f.seek(4*(x%32+z%32*32))
        offset=int.from_bytes(f.read(3),"big")
        if not offset:return {}
        f.seek(offset*4096)
        size,codec=struct.unpack(">IB",f.read(5))
        assert codec==2
        sections=read_nbt(zlib.decompress(f.read(size-1)))["sections"]
    return {s["Y"]:s["block_states"] for s in sections if "block_states" in s}

@lru_cache(2048)
def layer(x,y,z):
    st=chunk(x,z).get(y)
    if not st:return None
    names=[b["Name"].split(":")[1] for b in st["palette"]]
    bits=max(4,(len(names)-1).bit_length())
    raw=st.get("data",b"")
    return names,struct.unpack(">%dQ"%(len(raw)//8),raw),bits,64//bits,(1<<bits)-1

def state(p):
    x,y,z=p
    s=layer(x//16,y//16,z//16)
    if not s:return {"Name":"minecraft:air"}
    _,data,bits,n,mask=s
    i=x%16+z%16*16+y%16*256
    slot=(data[i//n]>>(i%n*bits))&mask if data else 0
    return chunk(x//16,z//16)[y//16]["palette"][slot]

def block(x,y,z):
    s=layer(x//16,y//16,z//16)
    if not s:return "air"
    names,data,bits,n,mask=s
    i=x%16+z%16*16+y%16*256
    return names[(data[i//n]>>(i%n*bits))&mask] if data else names[0]

air={"air","cave_air","void_air"}
@lru_cache(120000)
def room(x,y,z):
    if block(x,y-1,z) in air|{"water","lava"}:return False
    if block(x,y,z) not in air and not block(x,y,z).endswith(("_carpet","_bed")):return False
    if block(x,y+1,z) not in air:return False
    return any(block(x,y+j,z) not in air for j in range(2,10))

def around(p):
    x,y,z=p
    for a,b in [(1,0),(0,1),(-1,0),(0,-1)]:
        yield x+a,y,z+b

def interior(p):
    seen=set()
    q=deque([p])
    while q and len(seen)<400:
        v=q.popleft()
        if v in seen or not room(*v):continue
        seen.add(v)
        for n in around(v):
            if n not in seen and max(abs(n[i]-p[i]) for i in (0,2))<=14:q.append(n)
    return seen

aliases={"moria":"khazad_dum","dale":"dale_city","esgaroth":"long_lake","helm_s_deep":"helms_deep",
         "gundabad":"mount_gundabad","kirith_ungol":"cirith_ungol"}

def towns(src):
    groups=defaultdict(dict)
    for line in src.read_text().splitlines():
        towns,x,y,z,k,_=line.split()
        town=towns.split(",")[0]
        x,y,z=map(int,(x,y,z))
        if town in ("argonath","amon_sul"):continue
        if town=="osgiliath":town="osgiliath_east" if x>=79616 else "osgiliath_west"
        if town=="moria" and k.endswith(":barrel"):continue
        groups[aliases.get(town,town)][x,y,z]=k.split(":")[1]
    return groups

def survey(m):
    doors={p for p,b in m.items() if b.endswith("_door") and b!="iron_door"}
    beds={p for p,b in m.items() if b.endswith("_bed") or b=="bed"}
    used=set()
    def unit(p,inside):
        near=inside|set(chain.from_iterable(map(around,inside)))
        rests=sorted((beds&near)-used)
        gates=sorted((doors&near)-used)
        used.update(rests+gates)
        paths=sorted(v for v in inside if block(*v) in air and block(v[0],v[1]-1,v[2]) not in air)
        def dist(v):
            return (v[0]-p[0])**2+(v[2]-p[2])**2
        entry=next((q for gate in gates for q in around(gate) if q in paths),None)
        entry=entry or min(paths,key=dist,default=None)
        return (rests or gates or [p])[0],entry,rests
    # The modular quarters use one bed per cottage and a door on the same level.
    # Match the footprint exactly even if decorations block the interior walk.
    for x,y,z in sorted(beds):
        p=(x,y,z)
        if m[p]!="red_bed":continue
        for a,b in ((1,0),(-1,0),(0,1),(0,-1)):
            gate=None
            for w in (3,4,5):
                for d in (4,5,6):
                    kiln=(x+2*w*b+(d-2)*a,y,z-2*w*a+(d-2)*b)
                    if m.get(kiln)!="furnace":continue
                    for front in (1,-1):
                        q=(x+w*b+(d*front-1)*a,y,z-w*a+(d*front-1)*b)
                        if q in doors:
                            gate=q
                            entry=(q[0]-front*a,y,q[2]-front*b)
                            break
                    if gate:break
                if gate:break
            if gate:
                used.update([p,gate,kiln])
                if not room(*entry) or block(*entry) not in air:
                    entry=next((q for q in around(entry) if room(*q) and block(*q) in air),None)
                yield p,entry,[p]
                break
    for p in sorted(beds):
        if p in used:continue
        inside=interior(p)
        if not inside:
            inside=max((interior(q) for q in around(p)),key=len)
        if not inside:
            used.add(p)
            yield p,None,[p]
        else:
            yield unit(p,inside|{p})
    for p in sorted(doors):
        if p in used:continue
        areas=[interior(q) for q in around(p) if room(*q)]
        inside=max((a for a in areas if 4<=len(a)<400),key=len,default=None)
        if inside and not inside&beds:
            yield unit(p,inside)
    # Open arches occur in place of doors. Require an enclosed, furnished interior.
    for p,b in sorted(m.items()):
        if b not in ("furnace","crafting_table") or p in used:continue
        inside=max((interior(q) for q in around(p)),key=len)
        if not 6<=len(inside)<400:continue
        near=inside|set(chain.from_iterable(map(around,inside)))
        if near&(beds|doors|used):continue
        fixtures={v for v in near if v in m}
        if len({m[v] for v in fixtures})<2:continue
        used.update(fixtures)
        yield unit(p,inside)

def combine(units):
    # Bunk beds and long dormitories may have no walkable space between the beds.
    # Consolidate neighbouring headboards only where no partition intervenes.
    units=list(units)
    head={bed:i for i,(_,_,beds) in enumerate(units) for bed in beds}
    for i,(anchor,entry,beds) in enumerate(units):
        if entry or not beds:continue
        group=set()
        for x,y,z in beds:
            for a,b in ((1,0),(-1,0),(0,1),(0,-1)):
                for step in range(1,4):
                    q=x+a*step,y,z+b*step
                    if q in head:
                        group.add(head[q])
                        break
                    if block(*q) not in air or block(q[0],y+1,q[2]) not in air:break
        group.discard(i)
        if group:
            j=min(group,key=lambda j:(not units[j][1],j))
            units[j][2].extend(beds)
            for bed in beds:head[bed]=j
            units[i]=None,None,[]
    return [u for u in units if u[0]]

def solid(name):
    return name not in air | {"water", "lava", "magma_block", "fire", "bedrock", "barrier", "ladder", "chest", "lantern", "chain"} and not name.endswith(
        ("_bed","_button","_plate","_wall","_fence","_gate","_slab","_stairs","_torch","_carpet","_pane","_door","_sign","_leaves"))

def reach(bed, facing):
    """Try the aisle at the foot of a berth, including a half step or carpet."""
    x,y,z=bed
    dx,dz={"north":(0,1),"south":(0,-1),"west":(1,0),"east":(-1,0)}[facing]
    foot=(x+dx,y,z+dz)
    if block(*bed)!=block(*foot):return None,"broken"
    if any(block(a,y+1,b) not in air for a,_,b in (bed,foot)):return None,"blocked"
    if not any(solid(block(a,y-1,b)) for a,_,b in (bed,foot)):return None,"support"
    options=[]
    q=deque([(foot,0),(bed,0)])
    seen={bed,foot}
    while q:
        p,n=q.popleft()
        if n>=3:continue
        for v in around(p):
            if v in seen:continue
            seen.add(v)
            a,h,b=v
            if block(a,h+1,b) not in air:continue
            name=block(*v)
            if name in air and solid(block(a,h-1,b)):
                if any(solid(block(a,h+j,b)) or block(a,h+j,b).endswith(("_slab","_stairs")) for j in range(2,11)):
                    options.append(v)
                continue
            if name.endswith(("_carpet","_slab")) and block(a,h+2,b) in air and solid(block(a,h-1,b)):
                q.append((v,n+1))
    return (options[0],"aisle") if options else (None,"no_aisle")

def review(src,lines):
    directions={}
    for row in src.read_text().splitlines():
        _,x,y,z,name,face=row.split()
        if name.endswith("_bed"):directions[int(x),int(y),int(z)]=face
    stats=Counter()
    for i,line in enumerate(lines):
        if line.startswith("#"):continue
        town,*coords=line.split()
        anchor,access,*beds=zip(*[iter(map(int,coords))]*3,strict=True)
        if anchor!=access:continue
        if not beds:
            lines[i]+=" !no_aisle"
            continue
        aisle,reason=reach(anchor,directions[anchor])
        stats[reason]+=1
        if aisle:
            lines[i]=town+" "+" ".join(map(str,chain(anchor,aisle,*beds)))
        else:lines[i]+=" !"+reason
    print(stats)


def export(src,dest):
    lines=["# town origin(x y z) access(x y z) bed_heads(x y z ...); optional !reason when access=origin"]
    for town,m in sorted(towns(src).items()):
        count=0
        for anchor,access,beds in combine(survey(m)):
            lines.append(town+" "+" ".join(map(str,chain(anchor,access or anchor,*beds))))
            count+=1
        print(town,count,flush=True)
    review(src,lines)
    from seven import addresses as seven_addresses
    lines.extend(Path(__file__).with_name("arches.tsv").read_text().splitlines())
    lines.extend(seven_addresses())
    dest.write_text(chr(10).join(lines)+chr(10))

def validate(src, dest):
    groups=towns(src)
    remaining={(town,p) for town,m in groups.items() for p,b in m.items() if b.endswith("_bed") or b=="bed"}
    from seven import addresses as seven_addresses
    arches=set(Path(__file__).with_name("arches.tsv").read_text().splitlines())
    arches.update(seven_addresses())
    addresses=set()
    review=0
    for line in dest.read_text().splitlines():
        if line.startswith("#"):continue
        town,*data=line.split()
        reason=data.pop() if data[-1].startswith("!") else None
        anchor,entry,*beds=zip(*[iter(map(int,data))]*3,strict=True)
        if (town,anchor) in addresses or (anchor not in groups[town] and line not in arches):
            raise ValueError(f"Invalid address {town} {anchor}")
        addresses.add((town,anchor))
        if anchor==entry:
            if reason not in {"!blocked","!support","!no_aisle","!broken"}:
                raise ValueError(f"Missing reason {anchor}")
            review+=1
        elif reason or block(*entry) not in air or block(entry[0],entry[1]+1,entry[2]) not in air:
            raise ValueError(f"Obstructed entry {town} {entry}")
        for bed in beds:
            remaining.remove((town,bed))
    if remaining:raise ValueError(f"Unassigned bed heads: {len(remaining)}")
    print("PASS", len(addresses), "unique addresses,", review, "require inspection")

if __name__=="__main__":
    if len(sys.argv)!=4 or sys.argv[1] not in ("scan","export","check"):
        raise SystemExit("residences.py scan PLAN MARKERS | export MARKERS TSV | check MARKERS TSV")
    src,dest=map(Path,sys.argv[2:])
    if sys.argv[1]=="scan":scan(json.loads(src.read_text()),dest)
    else:
        if sys.argv[1]=="export":export(src,dest)
        validate(src,dest)
