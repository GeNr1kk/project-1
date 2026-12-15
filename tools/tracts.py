import json,random,struct,zlib
from pathlib import Path
root=Path(__file__).resolve().parents[1]/'src/main/resources/assets/marches'
def save(path,obj):
    (root/(path+'.json')).write_text(json.dumps(obj,separators=(',',':'))+'\n')
def chunk(k,d):return struct.pack('>I',len(d))+k+d+struct.pack('>I',zlib.crc32(k+d))
for seed,(n,c) in enumerate([('waystone',(134,112,83)),('kingstone',(159,154,139)),('blackstone_road',(86,79,75))]):
    rng=random.Random(seed)
    px=bytearray()
    for y in range(32):
        px.append(0)
        for x in range(32):
            row=y//8
            q=(x+row*5)%32
            for i,w in enumerate([(10,13,9),(7,10,15),(13,9,10),(8,14,10)][row]):
                if q<w:break
                q-=w
            dy=y%8
            v=((23*i+row*17+seed)%27)-12+rng.randint(-9,9)
            if q==0 or dy==0 or (q in (1,w-1) and dy in (1,7) and rng.randrange(2)):v=-37+rng.randrange(13)
            elif q==1 or dy==1:v+=19
            elif q==w-1 or dy==7:v-=12
            px.extend(k+v for k in c)
    data=bytes.fromhex('89504e470d0a1a0a')+chunk(b'IHDR',struct.pack('>IIBBBBB',32,32,8,2,0,0,0))+chunk(b'IDAT',zlib.compress(px,9))+chunk(b'IEND',b'')
    (root/'textures/block'/(n+'.png')).write_bytes(data)
    key='marches:block/'+n
    save('blockstates/'+n,{'variants':{'':{'model':key}}})
    save('models/block/'+n,{'parent':'minecraft:block/cube_all','textures':{'all':key}})
    save('blockstates/'+n+'_slab',{'variants':{'type='+t:{'model':key+s} for t,s in [('top','_top'),('bottom','_slab'),('double','')]}})
    for typ in ['slab','slab_top']:
        save('models/block/'+n+('_top' if typ=='slab_top' else '_slab'),{'parent':'minecraft:block/'+typ,'textures':dict.fromkeys(['side','bottom','top'],key)})
for fixed in [False,True]:
    name='waycart' if fixed else 'broken_cart'
    parts=[]
    def box(a,b,t):
        parts.append({'from':a,'to':b,'faces':{k:{'texture':'#'+t,'uv':[0,0,16,16]} for k in ['up','down','west','east','north','south']}})
    box([-4,7,-10],[20,10,26],'wood')
    for x in [-4,18]:
        box([x,10,-10],[x+2,18,26],'oak')
        for z in [-10,6,23]:box([x,8,z],[x+2,20,z+2],'wood')
    for z in [-10,24]:box([-4,10,z],[20,16,z+2],'oak')
    for x in [0,14]:box([x,5,24],[x+2,7,32],'wood')
    for z in [-3,19]:
        box([-7,6,z-1],[23,8,z+1],'wood')
        for x in [-8,21]:
            if not fixed and x==21 and z==19:
                box([19,0,12],[31,2,24],'wood')
                box([22,2,15],[28,3,21],'iron')
                continue
            for a,b,c,d in [(-4,4,0,2),(-4,4,12,14),(-7,-5,3,11),(5,7,3,11),(-6,-3,1,4),(3,6,1,4),(-6,-3,10,13),(3,6,10,13),(-6,6,6,8),(-1,1,1,13)]:
                box([x,c,z+a],[x+3,d,z+b],'wood')
            box([x-1,5,z-2],[x+4,9,z+2],'iron')
    box([-1,10,-9],[11,22,3],'crate')
    box([3,10,4],[17,24,18],'hay')
    box([1,24,4],[17,25,18],'cloth')
    for z in [6,15]:box([1,25,z],[17,26,z+1],'wood')
    mats=dict(wood='dark_oak_planks',oak='spruce_planks',iron='iron_block',hay='hay_block_side',crate='barrel_side',cloth='red_wool',particle='spruce_planks')
    save('blockstates/'+name,{'variants':{'':{'model':'marches:block/'+name}}})
    save('models/block/'+name,{'textures':{k:'minecraft:block/'+v for k,v in mats.items()},'elements':parts})

# Regional encounters use displays so no container or bed is added to the save.
for name in ['trail_desk','exile_bundles']:
    parts=[]
    if name=='trail_desk':
        for x in [2,19]:
            for z in [0,10]:box([x,0,z],[x+2,12,z+2],'wood')
        box([0,12,-2],[23,14,14],'oak')
        box([2,14,0],[16,14.5,12],'paper')
        for x in [2,15]:box([x,14,-1],[x+1,15.5,13],'paper')
        for x,z in [(5,4),(6,5),(7,6),(9,6),(10,6),(11,7),(11,8)]:box([x,14.5,z],[x+1,14.7,z+1],'ink')
        box([17,14,1],[22,15,6],'wood')
        box([17.5,15,1.5],[21.5,20,5.5],'light')
        box([17,20,1],[22,21,6],'wood')
        box([18,21,2],[21,22,5],'iron')
        box([4,0,16],[16,10,25],'crate')
        box([4,8,16],[16,9,25],'wood')
    else:
        box([0,0,-2],[14,11,11],'crate')
        box([1,11,-1],[13,14,10],'linen')
        box([0,14,-2],[14,18,11],'rust')
        for x in [2,10]:box([x,0,-2.1],[x+1,18.1,11.1],'wood')
        box([15,0,1],[24,10,12],'cloth')
        box([16,10,2],[23,12,11],'linen')
        box([18,12,4],[21,14,9],'cloth')
        box([0,0,14],[25,1,24],'teal')
        box([0,1,14],[6,6,24],'teal')
        box([6,1,15],[11,3,23],'linen')
        for z in [15,21]:box([0,6,z],[6,6.3,z+1],'wood')
    mats.update(paper='sandstone_top',ink='brown_wool',light='shroomlight',teal='cyan_wool',linen='white_wool',rust='terracotta',cloth='brown_wool')
    save('blockstates/'+name,{'variants':{'':{'model':'marches:block/'+name}}})
    save('models/block/'+name,{'textures':{k:'minecraft:block/'+v for k,v in mats.items()},'elements':parts})
