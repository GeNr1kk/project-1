# Inn block geometry using vanilla material references.
from pathlib import Path
import json
root=Path(__file__).resolve().parents[1]/"src/main/resources/assets/marches"
pieces=[]
wood="dark_oak_planks"
gold="gold_block"
def box(tex,x,y,z,w,h,d):
    assert all(-16<=a<=32 for a in (x,y,z,x+w,y+h,z+d))
    pieces.append({"from":[x,y,z],"to":[x+w,y+h,z+d],"faces":{
        f:{"texture":"#"+tex,"uv":[0,0,min(w,16),min(h,16)]} for f in ("north","south","east","west","up","down")}})
def save(name):
    textures={p["faces"]["north"]["texture"][1:] for p in pieces}
    mat={t:"minecraft:block/"+t for t in sorted(textures)}
    mat["particle"]="minecraft:block/"+wood
    for folder,data in (("models/block",dict(textures=mat,elements=pieces)),("blockstates",{"variants":{"":{"model":"marches:block/"+name}}})):
        path=root/folder/(name+".json")
        path.parent.mkdir(exist_ok=True,parents=True)
        path.write_text(json.dumps(data,separators=(",",":"))+"\n",encoding="ascii")
    pieces.clear()

for i in range(4):
    for j in range(3):
        box("shroomlight" if (i+j)%3 else "honeycomb_block",1+j*5,i*4,5,4,4,6)
for x in (0,5,10,15):box(wood,x,0,3,1,16,10)
for y in (0,4,8,12,15):box(wood,0,y,3,16,1,10)
save("inn_lattice")
for x in (-3,15):box("polished_blackstone",x,19,6,2,13,3)
for i in range(7):box(("spruce_planks","stripped_spruce_log","stripped_oak_log")[i%3],-5+i*3,-7,5,3,23,6)
for y in (-7,7,14):
    box("polished_blackstone",-6,y,4,23,3,8)
    box("light_gray_concrete",-5,y+1,3,21,1,10)
for y in (-4,10):box("smooth_stone",16,y,5,8,3,6)
box("smooth_stone",22,-3,5,3,14,6)
for i,h in enumerate([3,5,6,5,3]):box("white_wool",-6+i*5,16,3,5,h,10)
box("white_wool",-2,12,2,4,6,12)
save("inn_tankard")
for name,cloth,art in [
    ("inn_steed","green_wool",["  #   #  ","  ###### "," ###  ## ","  #######","   ######","   ###  #","  ####   "," #####   ","#######  "]),
    ("inn_tree","blue_wool",["    #    "," #  #  # ","  # # #  ","#  ###  #"," ### ### ","   ###   ","    #    ","   ###   "," ##   ## "])]:
    box(cloth,-4,-14,8,24,44,2)
    box(wood,-7,29,6,30,3,6)
    for x in (-4,19):box(gold,x,-14,7,1,43,1)
    for y in (26,-12):box(gold,-4,y,7,24,1,1)
    for j,row in enumerate(art):
        for i,p in enumerate(row):
            if p=="#":box(gold,-1+i*2,17-j*2,6,2,2,2)
    for x in (-3,3,9,15):box(gold,x,-16,7,3,3,3)
    save(name)
box("polished_deepslate",0,0,1,16,16,15)
for x in (0,14):box("weathered_cut_copper",x,0,0,2,16,1)
for y in (0,14):box("cut_copper",2,y,0,12,2,1)
for y in range(6):
    for x in sorted({6-y*2 if y<3 else (y-2)*2,8+y*2 if y<3 else 14-(y-2)*2}):
        box("copper_block",x,2+y*2,0,2,2,1)
box(gold,6,6,-1,4,4,2)
save("inn_knot")
