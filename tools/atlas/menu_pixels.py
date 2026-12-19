"""Native 64px pixel art for the player menus. No source bitmaps required."""
from pathlib import Path
from random import Random
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[2]/'src/main/resources/assets/marches/textures/gui'
rng = Random(1853)

def shade(hexcolor, v):
    return tuple(max(0,min(255,c+v)) for c in bytes.fromhex(hexcolor))+(255,)

def palette(base, edge, light):
    return base, shade(edge,0), shade(light,0)

frames = Image.new("RGBA",(64,64))
d = ImageDraw.Draw(frames)
for row,(base,edge,light) in enumerate([
    palette("211810","967044","dfb36a"),palette("61401d","e7ab4b","ffecaa"),
    palette("121a23","75818f","c8d2db"),palette("374756","c7d3de","f4f9ff"),
    palette("251f20","907353","ddbc80"),palette("671717","c19762","ffdd99")]):
    y = row*10
    for j in range(10):
        cut=abs(2*j-9)//2
        for i in range(cut,64-cut):
            border=min(i-cut,63-cut-i,j,9-j)
            c=shade(base,rng.randint(-4,4)+[0,10,4,2,0,-1,-2,-4,-9,0][j])
            if not border:c=light if (j==0 and i%16<6 or i in (0,63)) else edge
            frames.putpixel((i,y+j),c)
    for x,side in [(5,1),(58,-1)]:
        d.polygon([(x-2,y+4),(x,y+2),(x+2,y+4),(x,y+7)],fill=edge)
        d.line((x,y+3,x,y+5),fill=light)
        for k in (1,8):
            d.line((x+side,y+k,x+side*5,y+k),fill=shade(base,30))
frames.save(OUT/'frames.png')

sheet=Image.new("RGBA",(64,64))
d=ImageDraw.Draw(sheet)
for y in range(64):
    for x in range(64):
        v=rng.randrange(-4,5)+((x//8+y//8)%2)*2
        sheet.putpixel((x,y),shade('19191f',v))
sheet.save(OUT/'iron.png')
sheet=Image.new("RGBA",(64,64))
d=ImageDraw.Draw(sheet)
for i,base in enumerate(['393237','4a3730','302c34','62252a','45424a','322931']):
    x=i%3*20;y=i//3*20
    for j in range(18):
        for k in range(18):
            rim=min(j,k,17-j,17-k)
            c=shade(base,rng.randint(-3,3)-max(0,5-j)*2)
            if rim==0:c=shade('100e12' if j==0 or k==0 else '876443',0)
            if rim==1 and (j==1 or k==1):c=shade(base,-16)
            sheet.putpixel((x+k,y+j),c)
    d.point((x+17,y+17),'#bd9161')
for i in range(1,4):
    x=16*i;y=40
    for a in range(2):
        d.line((x+1,y+a,x+14,y+a),'#c9a574')
        d.line((x+a,y+1,x+a,y+14),'#c9a574')
    d.line([(x+1,y+12),(x+12,y+1)],'#845330')
    d.line([(x+2,y+6),(x+6,y+2)],'#f3d498')
    d.rectangle((x+2,y+2,x+3,y+3),'#8d2425')
# A silver-white tree for the shield above the player and the workbench.
for a in (-1,1):
    for h,w in [(4,3),(6,5),(9,6)]:
        d.line([(7,40+h),(7+a*w,40+h-3),(7+a*w,40+h-5)],'#ddc48b')
    d.line((7,51,7+a*4,53),'#ddc48b')
d.line((7,42,7,52),'#fff2c4')
sheet.save(OUT/'fittings.png')
