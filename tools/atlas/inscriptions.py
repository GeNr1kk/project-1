"""Generate the immutable paths catalogue and its 32x30 engraving sheet (Pillow)."""
from pathlib import Path
import re, math, hashlib, sys
from PIL import Image, ImageDraw
root=Path(__file__).resolve().parents[2]
res=root/'src/main/resources'
java=root/'src/main/java/ru/middleearth/marches'
art=res/'assets/marches/textures/gui/destiny'
conditions="""клинка|При ближнем ударе
тетивы|При непрямом попадании
полуночи|Удар ночью
рассвета|Удар днём
охоты|Удар, оставивший менее 50% здоровья
заставы|Удар, оставивший от 50% здоровья
рубежа|Удар в пределах 3 блоков
дозора|Удар с дистанции от 4 блоков
похода|Удар на бегу
засады|Удар крадучись
утёса|Удар стоя на земле
глубин|Удар при заряде ниже 50
венца|Удар при заряде от 50
кузни|Удар при запасе сил от 50
пепла|Удар при запасе сил ниже 50
победы|При смертельном ударе
стражи|При получении урона от существа
бастиона|Ранение при броне от 10
странника|Ранение при броне ниже 10
заката|Ранение ночью
солнца|Ранение днём
крови|Ранение ниже половины здоровья
крепости|Ранение от половины здоровья
погони|Ранение в пределах 4 блоков
мастера|При обычном приёме
владыки|При высшем приёме
одиночки|Приём без союзников рядом
братства|Приём рядом с союзником
ратника|Приём рядом с врагом
тишины|Приём в положении крадучись
надежды|Приём при неполном здоровье
звёзд|При расходе средоточия"""
gifts="""Порыв|Скорость на 4 с
Натиск|Сила на 3 с
Панцирь|Сопротивление на 3 с
Искра|Вернуть 9 выносливости
Ритм|Вернуть 6 заряда
Исток|Восстановить 1 здоровье
Дыхание|Регенерация на 4 с
Печать|Поглощение на 5 с
Свет|Ночное зрение на 20 с
Крыло|Плавное падение на 6 с
Прыжок|Прыгучесть на 5 с
Пламя|Огнестойкость на 8 с
Стремнина|Подводное дыхание на 12 с
Труд|Спешка на 5 с
Покров|Невидимость на 3 с
Чистота|Снять яд и вернуть 3 силы
Сияние|Снять слепоту и дать ночное зрение на 12 с
Ясность|Снять слабость и вернуть 3 заряда
Горн|Снять замедление и ускорить на 2 с
Роса|Погасить огонь и вылечить 0,5 здоровья
Отзвук|Сократить ожидание приёма на 1 с
Время|Сократить ожидание высшего приёма на 2 с
Решимость|Следующий удар усилен в течение 3 с
Шквал|Скорость и спешка на 2 с
Благословение|Лечение отряда на 1 здоровье
Знамя|Вернуть отряду 5 выносливости
Зов|Ускорить отряд на 3 с
Щит|Сопротивление отряда на 2 с
Взор|Подсветить врагов в радиусе 9 блоков
Оковы|Замедлить врагов в радиусе 5 блоков на 2 с
Сумрак|Ослабить врагов в радиусе 5 блоков на 3 с
Разряд|Оттолкнуть врагов в радиусе 4 блоков"""
def split(text):return [line.split('|') for line in text.splitlines()]
gifts,conditions=split(gifts),split(conditions)
# Explicit stable order. Never derive a save key from display order.
keys="""blade.1 blade.2 blade.3 blade.4 guard.1 guard.2 guard.3 guard.4 knight.1 knight.2 knight.3 knight.4 chief.1 chief.2 chief.3 hunter.1 hunter.2 hunter.3 hunter.4 bow.1 bow.2 bow.3 bow.4 shade.1 shade.2 shade.3 shade.4 knife.1 knife.2 knife.3 scout.1 scout.2 scout.3 rune.1 rune.2 rune.3 rune.4 flame.1 flame.2 flame.3 flame.4 frost.1 frost.2 frost.3 sage.1 sage.2 sage.3 healer.1 healer.2 healer.3 healer.4 song.1 song.2 song.3 wild.1 wild.2 wild.3 smith.1 smith.2 smith.3 monk.1 monk.2 monk.3 monk.4""".split()
def pair(i,n):
    j=2*n+i//32
    trigger=(i+7*j)%32
    return (trigger^(trigger>>2)),((j+2*trigger)%32)^(((j+2*trigger)%32)>>3)
def catalogue():
    m=(java/'Mastery.java').read_text(encoding='utf8')
    c=(java/'Careers.java').read_text(encoding='utf8')
    effects={k:d for k,title,d in re.findall(r'(\w+)\("([^"]+)","([^"]+)"\)',m)}
    roles={}
    for row,perks in re.findall(r'case (.+?)->List.of\((.*?)\);',m):
        for name in re.findall(r'"(\w+)"',row):roles[name]=perks.split(',')
    rows=[]; labels=[]; pairs=set()
    for line in c.splitlines():
        if 'r=role("' in line:key,role=re.findall('"([^"]+)"',line)[:2]
        if 'add(r,"' not in line:continue
        num,spec,gift=re.search(r'add\(r,"(\d+)","([^"]+)",Trait.\w+,Gift.(\w+)',line).groups()
        ident=key+'.'+num
        traits=re.search(r'add\("'+re.escape(ident)+r'",([A-Z,]+)\);',m).group(1).split(',')
        for n,base in enumerate(roles[key]+traits+['FLOW','RESERVE','RETURN','CYCLE',gift]):
            i=keys.index(ident);a,b=pair(i,n)
            title=gifts[b][0]+' '+conditions[a][0]
            pairs.add((a,b))
            labels.append([ident,n,i*15+n,a,b,title,conditions[a][1],gifts[b][1],base])
            rows.append([ident,role,spec,['Приём','Мастерство','Высший дар'][n//5],n%5+1,title,effects[base],conditions[a][1],gifts[b][1]])
    assert len(rows)==len(pairs)==len(set(x[5] for x in rows))==960
    def save(path,rows):
        data=''.join('\t'.join(map(str,r))+'\n' for r in rows).encode()
        if not path.exists() or path.read_bytes()!=data:path.write_bytes(data)
    save(res/'marches/inscriptions.tsv',labels)
    save(root/'docs/specialization-skills.tsv',[['Ключ','Класс','Специализация','Ветвь','Ступень','Навык','Базовый бонус','Условие','Особое действие']]+rows)

# Each foreground is a hand-defined heraldic charge. The paired device behind
# it represents the condition and changes the outline at HUD resolution.
shapes=[
"1,6 18,16 34,16 29,21 60,10 44,31 52,30 31,50 37,38 18,41 26,33 9,26 19,26",
"30,2 37,13 36,40 51,37 50,45 35,45 35,55 39,59 26,59 29,55 29,45 13,45 12,37 28,40 27,13",
"9,15 32,4 55,15 50,41 32,60 14,41",
"31,3 39,11 40,23 34,29 55,20 50,38 32,58 12,38 8,20 28,29 23,17",
"34,1 13,33 29,32 20,60 53,22 38,23 49,8",
"9,19 19,9 32,17 45,9 56,19 55,32 32,56 9,32",
"29,3 45,15 52,36 43,52 32,58 18,53 11,40 14,28",
"32,4 39,21 56,14 46,32 56,50 39,43 32,60 25,43 8,50 18,32 8,14 25,21",
"47,5 30,14 23,31 29,45 53,50 36,58 19,52 9,37 11,19 27,6",
"4,16 17,23 30,22 36,15 61,8 52,24 57,24 42,39 48,38 27,55 16,52 28,39 14,39",
"9,14 32,3 55,14 48,45 41,40 33,60 24,40 16,45",
"31,1 48,21 47,28 55,22 54,42 40,56 26,59 10,45 8,26 21,35 20,22 29,18",
"4,30 15,17 30,17 46,26 61,17 55,32 41,37 20,29 9,39|8,45 21,35 42,43 55,39 45,51 27,50 16,54",
"7,20 18,6 52,17 56,34 45,37 33,28 23,59 16,56 25,24",
"31,4 47,11 58,47 46,42 32,58 17,42 6,47 18,11",
"23,5 41,5 39,14 37,23 51,34 51,49 41,57 23,57 13,49 13,34 27,23 25,14",
"32,1 37,25 58,32 37,37 32,63 27,37 6,32 27,25|14,10 23,14 27,22 18,19|50,10 46,19 37,22 41,14",
"30,4 55,16 44,44 30,58 19,43 9,20",
"5,28 17,20 18,27 30,35 39,34 49,14 59,9 56,30 46,45 27,50 14,42",
"31,3 41,21 55,20 51,45 32,59 14,47 8,28 22,34",
"55,7 54,30 46,46 30,51 18,46 9,57 6,52 15,41 10,26 22,16",
"12,8 52,8 48,17 38,31 47,43 52,56 12,56 17,43 26,31 16,17",
"5,14 16,7 29,26 32,6 39,24 50,8 58,16 46,40 36,58 19,50 17,37",
"5,21 18,12 29,13 51,24 58,17 57,31 45,37 33,33 16,21|7,33 21,28 40,42 54,38 47,49 30,51 16,42",
"10,12 54,12 49,33 36,41 36,49 48,55 16,55 28,49 28,41 15,33",
"14,9 19,5 22,10 52,12 43,22 53,37 21,34 20,58 14,56",
"4,14 14,10 24,19 32,15 40,19 50,10 60,14 54,37 42,31 32,56 22,31 10,37",
"6,15 21,24 32,6 43,24 58,15 49,47 32,55 15,47",
"2,32 15,20 32,14 48,20 62,32 48,44 32,50 15,44",
"7,17 16,8 28,15 21,24 28,31 33,27 39,34 44,29 37,21 45,11 57,18 55,38 32,58 10,39",
"32,5 50,14 53,34 42,41 41,53 34,56 32,50 29,56 22,53 21,41 11,33 14,15",
"32,6 39,17 54,13 49,29 59,39 41,43 32,60 23,43 5,39 15,29 10,13 25,17"]
S=3;N=64*S
def render(a,b):
    im=Image.new('RGB',(N,N),'#110f12')
    draw=ImageDraw.Draw(im)
    def poly(points,fill,edge=None,w=1):
        pts=[(int(x*S),int(y*S)) for x,y in points]
        draw.polygon(pts,fill)
        if edge:draw.line(pts+[pts[0]],edge,max(1,round(S*w)),joint='curve')
    def line(points,c,w=1):
        draw.line([(round(x*S),round(y*S)) for x,y in points],c,max(1,round(S*w)),joint='curve')
    def circle(x,y,r,c,edge=None,w=1):
        draw.ellipse(tuple(int(v*S) for v in (x-r,y-r,x+r,y+r)),c,edge,max(1,int(S*w)))
    def polar(deg,r):
        t=math.radians(deg)
        return 32+math.cos(t)*r,32+math.sin(t)*r
    accent=['#bd6847','#5c9c88','#7a9fc0','#bd963d','#a879b2','#a9b266','#dc8455','#80a5ab'][a%8]
    circle(32,32,31,'#1b1617','#9b7951',.8)
    circle(32,32,29,'#19181c','#4e3928',.6)
    arms=3+a%8
    for j in range(arms):
        t=360*j/arms+11*(a//8)-90
        h=115/arms
        def pts(seq):return [polar(t+f*h,r) for f,r in seq]
        motif=[
        [(-.75,15),(-1,25),(-.25,23),(0,30),(.25,23),(1,25),(.75,15)],
        [(-.9,16),(-.75,27),(0,30),(.75,27),(.9,16),(0,22)],
        [(-1,19),(-1,26),(-.3,24),(0,29),(.3,24),(1,26),(1,19),(0,12)],
        [(-1,13),(-1,22),(-.55,28),(.55,30),(0,25),(.3,20),(1,16)]][a//8]
        poly(pts(motif),accent,'#e1bf86',.5)
        line(pts([(-.5,17),(0,26),(.4,20)]),'#39241d',1.5)
        circle(*polar(t+180/arms,26),1,'#f2daa5')
    circle(32,32,20,'#19171b','#7e613d',1)
    circle(32,32,18,'#241d19','#08080b',1)
    def cv(x,y):
        t=math.radians((a%8-3.5)*6)
        # Forged, curved, flared and tapered variants of the main charge.
        x=32+(x-32)*(1+((a//8)-1.5)*(y-32)/115)
        y+=((x-32)/29)**2*((a//8)-1.5)*4
        x=(x-32)*.68;y=(y-32)*.68
        return 32+x*math.cos(t)-y*math.sin(t),32+x*math.sin(t)+y*math.cos(t)
    def stroke(points,c,w=1):line([cv(*pt) for pt in points],c,w)
    for shape in shapes[b].split('|'):
        pts=[cv(*map(int,p.split(','))) for p in shape.split()]
        poly(pts,'#d9b67d','#08080a',3.5)
        poly(pts,'#a47c4a','#fff2c6',1.25)
        for j,(x,y) in enumerate(pts):
            u,v=pts[j-1]
            inner=lambda x,y:(.68*x+10.24,.68*y+10.24)
            poly([(x,y),(u,v),inner(u,v),inner(x,y)],'#f4db9d' if x<u else '#67452f')
        line(pts+[pts[0]],'#ffebbc',.7)
    if b in (2,10,17,27):
        stroke([(32,11),(32,51)],'#fff0cc',1.4)
        stroke([(16,21),(32,36),(48,21)],'#392a26',2)
    if b in (5,6,11,19,20,31):
        poly([cv(*p) for p in [(32,21),(41,37),(32,49),(23,37)]],accent,'#44271b',1.6)
        stroke([(32,24),(32,43)],'#fff5dc')
    if b in (14,30):
        for x,sign in [(22,1),(42,-1)]:stroke([(x-6*sign,26),(x+5*sign,31),(x,33),(x-6*sign,26)],'#120e12',2.3)
    if b in (7,16,28):
        circle(32,32,7,accent,'#261419',1.8);circle(32,32,3,'#0c0b0f');circle(30,30,1.4,'#fff3dd')
    if b in (15,24):stroke([(18,38),(29,41),(46,37)],accent,3)
    if b==21:stroke([(19,16),(44,16),(32,32),(22,47),(42,47)],'#231619',2)
    # Foreground sigils occupy the centre of the seal even with its rim cropped.
    sign=a//8
    t=(a%8)*45
    u,v=polar(t,12)
    if sign==0:
        poly([(u,v-5),(u+3,v),(u,v+5),(u-3,v)],accent,'#281812',1.5)
        line([(u,v-3),(u,v+2)],'#fff6ca')
    elif sign==1:
        circle(u,v,4.3,accent,'#261511',1.4)
        circle(u,v,2,'#ffe3a8')
    elif sign==2:
        poly([polar(t,6),polar(t-18,16),polar(t,13),polar(t+18,16)],'#f5dc9c','#2a1a18',1.3)
    else:
        line([polar(t-19,14),polar(t,9),polar(t+19,14)],'#201111',4)
        line([polar(t-19,14),polar(t,9),polar(t+19,14)],'#ffebbe',1.8)
    return im.resize((64,64),Image.Resampling.LANCZOS)
def sheet():
    img=Image.new('RGB',(2048,1920));seen=set();cores=set()
    for n in range(960):
        tile=render(*pair(*divmod(n,15)))
        mask=tile.convert('L').resize((24,24),Image.Resampling.LANCZOS).point(lambda p:255 if p>95 else 0)
        seen.add(mask.tobytes());cores.add(mask.crop((6,6,18,18)).tobytes())
        img.paste(tile,(n%32*64,n//32*64))
    assert len(seen)==len(cores)==960,(len(seen),len(cores))
    p=art/'inscriptions.png'
    img.save(p)
    (art/'inscriptions.png.mcmeta').write_text('{"texture":{"blur":true,"clamp":true}}\n')
    with Image.open(p) as loaded:assert loaded.tobytes()==img.tobytes()
    print('Verified 960 masks, atlas bytes',p.stat().st_size)
if __name__=='__main__':
    catalogue()
    # No second atlas or screenshots are cached. Text-only edits reuse the existing art.
    file=art/'inscriptions.png'
    stamp=root/'build/inscriptions.sha256'
    recipe=hashlib.sha256((str([pair(i,n) for i in range(64) for n in range(15)])+
                            Path(__file__).read_text(encoding='utf8').split('# Each foreground')[1]).encode()).hexdigest()
    def signature():return recipe+' '+hashlib.sha256(file.read_bytes()).hexdigest()
    if '--force' not in sys.argv and file.exists() and (art/'inscriptions.png.mcmeta').exists() and stamp.exists() and stamp.read_text()==signature():
        print('PASS 960 definitions. Verified existing atlas, skipped rendering.')
    else:
        sheet()
        stamp.parent.mkdir(exist_ok=True)
        stamp.write_text(signature())
