"""Derive minimal, guarded block replacements from the shipped city snapshot."""
from collections import Counter, defaultdict, deque
from pathlib import Path
import sys
from residences import air, block, chunk, around, solid, state

resources=Path('src/main/resources/marches')
rows=[l.split() for l in (resources/'residences.tsv').read_text().splitlines()[1:]]
def xyz(row): return tuple(map(int,row[1:4]))
def plus(p,x=0,y=0,z=0):
    return p[0]+x,p[1]+y,p[2]+z
def up(p):return plus(p,y=1)
def down(p):return plus(p,y=-1)
dirs={'north':(0,1),'south':(0,-1),'west':(1,0),'east':(-1,0)}
def step(p,d,n=1):
    a,b=dirs[d]
    return plus(p,a*n,0,b*n)

def plant(b):
    return b in {"short_grass","tall_grass","grass","grass_short","grass_tall","fern","large_fern","dead_bush",
                 "dandelion","poppy","azure_bluet","cornflower","oxeye_daisy","blue_orchid","allium","lily_of_the_valley",
                 "rose_bush","peony","lilac","sunflower","vine","vines","brown_mushroom","red_mushroom","sugar_cane",
                 "bamboo","cactus","hanging_roots","spore_blossom","moss_carpet","sweet_berry_bush"} or b.endswith(
                ("_grass","_leaves","_sapling","_tulip","_flower","_fern","_reeds","_grass_short","_grass_tall","_mushroom"))
def log(b):return b.endswith('_log') and not b.startswith('stripped_')
def modular(p):
    x,y,z=p
    f=state(p).get("Properties",{}).get("facing")
    if f not in dirs:return
    a,b=dirs[f]
    a,b=-a,-b
    for w in (3,4,5):
        for d in (4,5,6):
            kiln=plus(p,2*w*b+(d-2)*a,0,-2*w*a+(d-2)*b)
            if block(*kiln)!="furnace":continue
            for front in (1,-1):
                door=plus(p,w*b+(d*front-1)*a,0,-w*a+(d*front-1)*b)
                if block(*door)=="oak_door":
                    return a,b,w,d,door,front,kiln

def vegetation(dest):
    removed={}
    matched=0
    def clear(p,wood=False):
        b=block(*p)
        local=b in {"clover","grass_wheat","reeds","marigold","mordor_scrub","lily_pad","lavender",
                    "bluebell","grass_nettle","wild_pipeweed","grass_thistle","mordor_thorn",
                    "simbelmyne","raspberry_bush","asphodel","cocoa","snow","banana_block","date_block"}
        if plant(b) or local or b.startswith(("harad_flower_","rhun_flower_")) or wood and log(b):
            removed[p]=state(p)['Name']
    for row in sorted(rows,key=xyz):
        p=xyz(row)
        shape=modular(p) if block(*p)=='red_bed' else None
        if shape:
            matched+=1
            a,b,w,d,door,front,kiln=shape
            for i in range(2*w+1):
                for j in range(-d,d-1):
                    q=plus(p,i*b+a*j,0,-i*a+b*j)
                    for h in range(3+(min(i,2*w-i)+1)//2):
                        v=plus(q,y=h)
                        if block(*v) in air:continue
                        clear(v,q!=kiln)
            for j in (-1,1,2):
                for h in range(3): clear(plus(door,j*front*a,h,j*front*b),True)
            continue
        # Bound searches in original masonry to the furnished room.
        access=tuple(map(int,row[4:7]))
        if access==p:continue
        queue=deque([access])
        seen=set()
        while queue and len(seen)<160:
            q=queue.popleft()
            if q in seen or abs(q[0]-access[0])>9 or abs(q[2]-access[2])>9:continue
            seen.add(q)
            b=block(*q)
            if b not in air and not plant(b) and not log(b) and not b.endswith(('_bed','_carpet')):continue
            floor=block(*down(q))
            if floor in air or floor in ('grass_block','dirt','water','lava') or plant(floor):continue
            if not any(block(*plus(q,y=i)) not in air and not plant(block(*plus(q,y=i))) and not log(block(*plus(q,y=i))) for i in range(3,9)):continue
            tree=log(b) and any(block(*v).endswith('_leaves') for i in range(5) for v in around(plus(q,y=i)))
            for i in range(4):
                v=plus(q,y=i)
                name=block(*v)
                if name in air or plant(name) or tree and log(name):clear(v,tree)
                elif not name.endswith(('_carpet','_bed')):break
            queue.extend(around(q))
    print(matched,len(removed),Counter(removed.values()).most_common(20),flush=True)
    dest.write_text(''.join(f"{x} {y} {z} {b}\n" for (x,y,z),b in sorted(removed.items())))

if __name__=='__main__' and sys.argv[1]=='green':vegetation(resources/'indoor.tsv')

# The origin is immutable even when the usable bed has to move away from a wall.
green={tuple(map(int,a[:3])) for line in (resources/'indoor.tsv').read_text().splitlines() for a in [line.split()]}
edits={}
reserved=set()
aisles=set()
plans=[]
def current(p):
    if p in edits:return edits[p].split(':')[-1].split('/')[0]
    return 'air' if p in green else block(*p)

def loadbearing(b):
    return not b.startswith(("stairs_","slab_","wall_","fence_")) and not b.endswith(("_skull","_head","_floor","_casket","_bomb")) and solid(b) and b not in ('glass','snow','torch','wall_torch','rail','tripwire_hook','iron_bars','carpet','flower_pot','grass_short','ladder','water','lava','vine','scaffolding') and not plant(b) and not b.endswith(('_torch','_fence_gate','_bars','_sign','_carpet','_bed','_trapdoor','_chest','_ladder','_banner','_wall_banner','_glass_pane'))

def empty(p):
    return bool(chunk(p[0]//16,p[2]//16)) and (current(p) in air or plant(current(p)))
def free(p):
    return empty(p) and empty(up(p)) and loadbearing(current(down(p)))
def support(p):
    b=current(down(p))
    return loadbearing(b) or (empty(down(p)) and down(p) not in reserved and down(p) not in aisles)
def high(p):
    return any(loadbearing(current(plus(p,y=j))) for j in (2,3,4,5,6,7,8))
def openable(p):
    return all((empty(v) or current(v).endswith(('_carpet','_slab','_stairs')) or current(v) in ('torch','wall_torch','snow')) and v not in reserved for v in (p,up(p)))
def walk(p,ignore):
    # Require a two-block approach and a neighbouring aisle, not a one-cell pocket.
    best=None
    for q in around(p):
        if q in ignore or not support(q) or not openable(q):continue
        for r in around(q):
            if r in ignore or not support(r) or not openable(r):continue
            score=sum((0 if free(v) else 4 if empty(v) else 7) for v in (q,r))
            pick=(score,q,r)
            if best is None or pick<best:best=pick
            if score==0:return best
    return best

def candidates(p):
    x,y,z=p
    for radius in range(0,18):
        for dy in (0,1,-1,2,-2,3,-3):
            h=radius-abs(dy)*3
            if h<0:continue
            for dx in range(-h,h+1):
                for dz in {h-abs(dx),abs(dx)-h}:
                    yield radius,(x+dx,y+dy,z+dz)

def choose(p,foot):
    best=None
    for radius,q in candidates(p):
        if best and radius*4>best[0]:break
        if q in reserved or q in aisles or not empty(q) or not empty(up(q)) or not support(q):continue
        for d in dirs:
            f=step(q,d)
            if f in reserved or f in aisles or not empty(f) or not empty(up(f)) or not support(f):continue
            score=radius*4+sum(12 for v in (q,f) if not free(v))
            if best and score>=best[0]:continue
            path=walk(f,{q,f}) or walk(q,{q,f})
            if not path:continue
            cost,a,b=path
            if not any(free(t) for t in (q,f,a,b)):continue
            # Prefer covered positions well away from river edges and raw terrain.
            score+=sum(22 for v in (q,f) if not high(v))
            score+=sum(18 for v in (q,f) if current(down(v)) in ('dirt','grass_block','sand','gravel'))
            if best and score>=best[0]:continue
            neighbours={n for v in (q,f,a) for n in around(v)}
            if any(current(n) in ('water','lava') for n in neighbours):score+=55
            if any(current(n) in ('dirt','grass_block') for n in neighbours):score+=14
            option=(score+cost,q,f,d,a,b)
            if best is None or option<best:best=option
    return best

def foundation(v,material):
    if not loadbearing(current(down(v))):
        assert empty(down(v)) and down(v) not in reserved
        edits[down(v)]=material
    reserved.update((down(v),up(v)))

def pave(a,b,material):
    for pos in (a,b):
        foundation(pos,material)
        for v in (pos,up(pos)):
            if block(*v) not in air:edits[v]='minecraft:air'
        aisles.add(pos)

def generate():
    wanted=[v for v in rows if v[-1].startswith("!")]
    for row in rows:
        access=tuple(map(int,row[4:7]))
        if xyz(row)!=access:
            aisles.add(access)
            reserved.add(up(access))
    named={(78001,195,66123):(78002,195,66124),(78007,195,66123):(78006,195,66124)}
    for path in resources.glob("*_courts.tsv"):
        for line in path.read_text().splitlines():
            fields=line.split("\t")
            named[tuple(map(int,fields[10:13]))]=tuple(map(int,fields[13:16]))
    aisles.update(named.values())
    moved=0
    for row in sorted(wanted,key=xyz):
        town=row[0];anchor=xyz(row)
        before=set(edits)
        new=[]
        access=None
        material='minecraft:spruce_planks' if town in ('edoras','hobbiton','tharbad','long_lake','dale_city') else 'minecraft:stone_bricks'
        for i in range(7,len(row)-1,3):
            p=tuple(map(int,row[i:i+3]))
            facing=state(p)['Properties']['facing']
            f=step(p,facing)
            path=None
            if block(*p)==block(*f) and state(f).get('Properties',{}).get("part")=="foot" and state(f)['Properties'].get("facing")==facing and empty(up(p)) and (empty(up(f)) or current(up(f))=='wall_torch') and support(p) and support(f):
                path=walk(f,{p,f}) or walk(p,{p,f})
                if path and not any(free(v) for v in path[1:]) and not loadbearing(current(down(p))):path=None
            # The fixed artisan dormitory is buried in the mountain. Retain the
            # registered beds and cut three lanes to the open hall at z=66268.
            if p in {(x,161,66263) for x in (78149,78151,78153)}:
                assert f==plus(p,z=1)
                for dz in range(5):
                    v=plus(p,z=dz)
                    for q in ([up(v)] if dz<2 else [v,up(v)]):
                        if block(*q) in air:continue
                        assert block(*q) in ('stone','gondor_bricks')
                        edits[q]='minecraft:air'
                path=(0,plus(p,z=2),plus(p,z=3))
            if p in named:
                a=named[p]
                assert free(a)
                path=(0,a,next(q for q in around(a) if free(q)))
            if path:
                _,a,b=path
                for v in (p,f):
                    foundation(v,material)
                    if block(*up(v)) not in air:edits[up(v)]='minecraft:air'
                new.append(p)
            else:
                pick=choose(plus(p,y=28) if town=='annuminas' else p,f)
                if not pick:
                    for shift in (4,-4,8,-8,12,-12,16,-16,20,-20,24,-24,28,-28,32,-32):
                        pick=choose(plus(p,y=shift),f)
                        if pick:break
                if not pick:raise ValueError((town,p))
                _,q,g,d,a,b=pick
                for v,part in ((q,'head'),(g,'foot')):
                    foundation(v,material)
                    edits[v]='minecraft:red_bed/'+d+'/'+part
                    if block(*up(v)) not in air:edits[up(v)]='minecraft:air'
                for v,part in ((p,'head'),(f,'foot')):
                    if state(v).get('Properties',{}).get('part')==part and block(*v)==block(*p) and state(v)['Properties']['facing']==facing:
                        edits[v]='minecraft:air'
                        reserved.add(v)
                new.append(q)
                moved+=1
            pave(a,b,material)
            access=access or a
        if not new:
            d=state(anchor)['Properties']['facing']
            options=[walk(anchor,{anchor})]
            best=next((v for v in options if v),None)
            if not best:raise ValueError((town,anchor,'door'))
            _,access,b=best
            pave(access,b,material)
        touched=set(edits)-before
        plans.append((town,anchor,access,new,touched))
    print('addresses',len(plans),'moved',moved,'edits',len(edits))
    for pos in aisles:
        if pos in edits and not free(pos):raise ValueError(('blocked',pos))
    out=[]
    def coords(v):return ','.join(map(str,v))
    for town,p,a,beds,changed in plans:
        assert free(a),(town,p,a)
        for v in beds:
            assert current(v).endswith('_bed') and empty(up(v)) and loadbearing(current(down(v))),(town,p,v)
        line=[town,coords(p),coords(a),';'.join(map(coords,beds)) or '-']
        for v in sorted(changed):
            line.append(coords(v)+'='+state(v)['Name']+'>'+edits[v])
        out.append(' '.join(line))
    (resources/'repairs.tsv').write_text('\n'.join(out)+'\n')
if __name__=='__main__' and sys.argv[1]=='plan':generate()
