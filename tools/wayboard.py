# Original dark-oak road panel. The 3:1 face occupies the top half of a 2:1 atlas.
import struct,zlib,json,random
from pathlib import Path
base=Path(__file__).resolve().parents[1]/"src/main/resources/assets/marches"
rng=random.Random(817933)
width,height=128,64
pixels=[[(40,25,20)]*width for _ in range(height)]
def dot(x,y,c):
    pixels[y][x]=c
brass=(197,144,65)
light=(255,217,130)
shadow=(84,47,25)
for y in range(64):
    grain=rng.randrange(-7,8)
    for x in range(128):
        if x%rng.randrange(4,15)==0:grain=rng.randrange(-7,8)
        k=grain+rng.randrange(-3,4)+(7 if y%10==1 else -9 if y%10==0 else 0)
        dot(x,y,(53+k,33+k,26+k))
for x in range(128):
    for y in range(42):
        u,v=min(x,127-x),min(y,41-y)
        if v==0 or u==0:dot(x,y,(24,17,17))
        elif v in (1,4) or u in (1,4):dot(x,y,brass if v==1 or u==1 else shadow)
        if v==2 and x%16 in (7,8):dot(x,y,light)
        if 1<=u<=15 and v>=1:
            d=abs(u-8)+abs(v-8)
            if d==6:dot(x,y,shadow)
            if d in (4,5):dot(x,y,brass)
            if d<2:dot(x,y,light)
            if u==8 and 13<=v<=20:dot(x,y,brass)
            if abs(u-8)==abs(v-17) and 14<=v<=17:dot(x,y,light)
def chunk(name,data):
    return struct.pack(">I",len(data))+name+data+struct.pack(">I",zlib.crc32(name+data))
raw=b"".join(bytes([0])+bytes(c for color in row for c in color) for row in pixels)
png=bytes.fromhex("89504e470d0a1a0a")+chunk(b"IHDR",struct.pack(">IIBBBBB",width,height,8,2,0,0,0))+chunk(b"IDAT",zlib.compress(raw,9))+chunk(b"IEND",b"")
out=base/"textures/block/wayboard.png"
out.parent.mkdir(parents=True,exist_ok=True)
out.write_bytes(png)
for name,angle in (("wayboard",0),("wayboard_east",90)):
    state={"variants":{"":{"model":"marches:block/wayboard","y":angle}}}
    (base/"blockstates"/(name+".json")).write_text(json.dumps(state)+"\n")
parts=[]
def part(start,end,mat):
    faces={}
    for face in ("north","south","up","down","east","west"):
        uv=[0,0,16,10.5] if face in ("north","south") else [0,11,16,14]
        faces[face]={"texture":"#"+mat,"uv":uv}
    parts.append({"from":start,"to":end,"faces":faces})
part([-16,0,6],[32,16,10],"panel")
part([-16,15,5],[32,16,11],"beam")
part([-16,0,5],[32,1,11],"beam")
model={"textures":{"panel":"marches:block/wayboard","particle":"marches:block/wayboard","beam":"minecraft:block/dark_oak_planks"},"elements":parts}
(base/"models/block/wayboard.json").write_text(json.dumps(model,indent=2)+"\n")
