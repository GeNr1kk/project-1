"""Derive local, repeatable crown centres and exact gate obstructions from the baked atlas."""
import sys,struct,zlib,random
from pathlib import Path

sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
from check_static_map import read_nbt

def blocks(folder,cx,cz):
    with (folder/f'r.{cx//32}.{cz//32}.mca').open('rb') as f:
        f.seek(4*(cx%32+32*(cz%32)))
        offset=int.from_bytes(f.read(3),'big')
        if not offset:return
        f.seek(4096*offset)
        size,codec=struct.unpack('>IB',f.read(5))
        assert codec==2
        tag=read_nbt(zlib.decompress(f.read(size-1)))
    for section in tag['sections']:
        y0=section['Y']*16
        if not 48<=y0<=160:continue
        b=section.get('block_states')
        if not b:continue
        palette=[v['Name'] for v in b['palette']]
        gate=cx in (4879,4880,4881) and cz in (-782,-781)
        if not gate and 'lotr:green_oak_log' not in palette:continue
        bits=max(4,(len(palette)-1).bit_length())
        n=64//bits
        data=[w[0] for w in struct.iter_unpack('>Q',b.get('data',b''))]
        for i in range(4096):
            name=palette[(data[i//n]>>(i%n*bits))&((1<<bits)-1)] if data else palette[0]
            if gate or name=='lotr:green_oak_log':
                yield cx*16+i%16,y0+i//256,cz*16+i//16%16,name

def main():
    logs=set()
    rows=[]
    for cx in range(4862,4901):
        for cz in range(-809,-745):
            for x,y,z,name in blocks(Path('build/atlas/marches/atlas/region'),cx,cz):
                if (x-78106)**2+(z+12435)**2<220**2 and y>=94 and name=='lotr:green_oak_log':logs.add((x,y,z))
                if 78078<=x<=78110 and -12507<=z<=-12501 and 63<=y<=89 and name in {'minecraft:'+s for s in ('stone','grass_block','dirt','diorite','granite','andesite','gravel')}:
                    rows.append(f'{x} {y} {z} {name}')
    print('gate',len(rows),'logs',len(logs),flush=True)
    rng=random.Random(817933)
    occupied=set()
    for x,y,z in sorted(logs,key=lambda p:(-p[1],p[0],p[2])):
        if (x,y+1,z) in logs or (x,y,z) in occupied:continue
        # Horizontal branches only. Leave exposed vertical shafts clear.
        if not any((x+dx,y+dy,z+dz) in logs for dx,dz in [(1,0),(-1,0),(0,1),(0,-1),(1,1),(-1,-1),(1,-1),(-1,1)] for dy in (0,-1,1)):continue
        rows.append(f'{x} {y} {z} {rng.randint(3,5)}')
        occupied.update((x+i,y+j,z+k) for i in range(-3,4) for k in range(-3,4) for j in range(-3,4) if i*i+j*j+k*k<=12)
    Path('src/main/resources/marches/halls.tsv').write_text('\n'.join(rows)+'\n',encoding='ascii')
    print('total',len(rows))
if __name__=='__main__':main()
