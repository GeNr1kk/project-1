"""Original 128px skins on the humanoid UV layout and 128x64 wildlife rigs."""
from PIL import Image,ImageDraw
from pathlib import Path
import random
out=Path(__file__).resolve().parents[2]/'src/main/resources/assets/marches/textures/entity'
def canvas(name,w,h):
    global im,d,rng
    rng=random.Random(name)
    im=Image.new('RGBA',(w,h));d=ImageDraw.Draw(im)
def fill(x,y,w,h,c,t=8):
    col=bytes.fromhex(c)
    for j in range(h):
        shade=rng.randrange(-4,5)
        for i in range(w):
            v=shade+rng.randint(-t,t)+(-10 if i in (0,w-1) else 0)
            im.putpixel((x+i,y+j),tuple(max(0,min(255,k+v)) for k in col)+(255,))
def line(x,y,u,v,c,width=1):
    d.line((x,y,u,v),'#'+c,width)
def save(name):im.save(out/(name+'.png'))
for name,cloth,trim,skin,metal,eyes in [
 ('barrow_wight','25363b','6e9a98','97a69d','495152','bafff2'),
 ('misty_goblin','47322b','ab723c','726b43','4f5057','ffb53c'),
 ('dunland_raider','54382c','bd9861','b88666','44484a','38281a'),
 ('harad_lancer','7c2023','e3b553','8d5338','624a33','28191a'),
 ('umbar_corsair','222637','b89d71','ae7652','45444a','212331')]:
    canvas(name,128,128)
    ghost=name.startswith('barrow');south=name.startswith('harad');orc=name.startswith('misty')
    sailor=name.startswith('umbar')
    fill(0,0,64,32,cloth);fill(16,16,16,16,skin)
    # Cheekbones, hood, brow, highlights, nose and beard.
    for x in (16,17,30,31):fill(x,16,1,16,cloth)
    fill(16,16,16,4,cloth);line(16,19,31,19,trim)
    for x in (18,26):
        fill(x,21,5,4,'1b1718',2);fill(x+1,22,3,2,eyes,1)
        line(x,20 if x==18 else 21,x+4,21 if x==18 else 20,'35261f',2)
    fill(23,23,2,4,'76685b' if ghost else '5c4131')
    fill(18,28,12,4,cloth if ghost or south else '382821')
    line(20,28,27,28,'24191a')
    if orc or ghost:
        for x in (20,27):line(x,29,x,26,'e7dbbc')
    if sailor:fill(26,21,5,4,'1b1513');line(25,23,31,18,'181519')
    fill(64,0,64,16,cloth)
    for x in (64,78,96,110):fill(x,16,2,14,cloth)
    if south or ghost:
        fill(64,16,64,3,trim)
        for x in range(64,128,4):line(x,17,x+1,18,cloth)
        fill(86,17,4,4,metal);fill(87,18,2,2,eyes if ghost else 'ad1221')
    fill(32,32,48,32,metal if not sailor else cloth)
    for y in range(41,59,3):
        for x in range(32+(y%2)*2,78,4):line(x,y,x+1,y+1,trim)
    fill(40,40,16,24,cloth)
    for x in (40,54):fill(x,40,2,24,trim)
    for x in (41,53):line(x,40,47,48,trim,2)
    line(55,41,40,57,'30221c',3);line(55,40,40,56,trim)
    fill(32,57,48,4,'35251f');fill(45,57,6,4,trim);fill(47,58,2,2,'4d3523')
    for x,y in [(0,32),(32,96),(80,32),(64,96)]:
        arm=x>=64
        fill(x,y,32,32,cloth)
        fill(x,y+8,32,6,metal)
        fill(x,y+14,32,2,trim)
        fill(x,y+22,32,10,'33261f' if not ghost else '29383a')
        if arm:fill(x,y+28,32,4,skin)
        for k in range(0,32,4):line(x+k,y+10,x+k+1,y+10,trim)
    if ghost:
        for x in range(32,80,3):fill(x,81,2,rng.randrange(6,15),cloth)
    if south:
        for y in range(42,55,2):
            x=47+(y//2)%3;line(x,y,x+1,y+1,'150f13',2)
    if name.startswith('dunland'):
        for x in (16,29):fill(x,16,3,16,'462b20')
        for x in range(40,56,3):fill(x,40,2,rng.randint(3,8),'776151')
    save(name)
for name,coat,ridge,bib in [
 ('woodland_stag','885034','543326','ceab79'),
 ('forest_hind','b57242','673623','f5dba7'),
 ('mountain_sheep','dad0b5','655b50','eaddbc'),
 ('white_stag','d3cdbd','9c9890','efe9d9'),
 ('woodland_boar','513b31','292424','88715c'),
 ('grey_warg','59585d','2d2f33','978c82')]:
    canvas(name,128,64)
    wolf=name=='grey_warg';boar=name=='woodland_boar'
    fill(0,0,128,64,coat,14)
    fill(0,0,62,15,ridge,12)
    for x in range(62):
        line(x,18,x,rng.randint(20,24),ridge)
        if x%3==0:line(x,29,x,rng.randint(25,30),bib)
    if wolf:
        fill(0,32,46,22,ridge,17)
        fill(75,9,10,10,coat)
        for x in (76,82):
            fill(x,12,3,2,'1a1719');fill(x+1,12,1,1,'ffc244')
        fill(72,26,6,3,'211e21')
        fill(72,29,6,2,'964544')
        for x in (72,77):fill(x,28,1,3,'dfd4bb')
        fill(68,50,16,8,ridge)
    else:
        fill(0,40,24,20,bib)
        fill(98,17,28,34,'d4bc95')
        fill(38,45,12,8,ridge)
        fill(70,22,6,4,'65433d' if boar else '241c1c')
        for x in (72,78):
            fill(x,11,2,2,'171213')
            line(x,10,x+1,10,bib)
        for x in (69,82):fill(x,11,2,2,'221917')
        if name=='mountain_sheep':
            fill(64,0,32,16,ridge);fill(72,11,2,2,'161312');fill(78,11,2,2,'161312')
            for n in range(100):fill(rng.randrange(60),rng.randrange(20,32),2,2,bib,15)
        if name in ('forest_hind','woodland_stag','white_stag'):
            for i in range(32):fill(rng.randrange(60),rng.randrange(23,29),1,1,bib)
    save(name)
