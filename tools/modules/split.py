"""Build a shared skill module and the optional integrated Middle-earth distribution."""
from pathlib import Path
import json, re, sys, zipfile, shutil
root=Path('src/main/java/ru/middleearth/marches')
res=Path('src/main/resources')
extended='--extended' in sys.argv
out=Path('build/lotr-extended' if extended else 'build/lotr-modules')
src=out/'src'
dist=out/'jars'/re.search(r'^version="([^"]+)"',(res/'META-INF/neoforge.mods.toml').read_text(encoding='utf8'),re.M).group(1)
classes=out/'classes'
shared='Hero Paths Careers Mastery Inscriptions'.split()
base='ru.middleearth.marches'
skills='ru.middleearth.paths'
def read(name):
    return (root/(name+'.java')).read_text(encoding='utf8')
def save(path,s):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(s,encoding='utf8')
def solo(name,s):
    save(src/'paths'/(name+'.java'),s.replace(base,skills))

def prepare():
    # Use the same source for both game modes. Only expose declarations needed across packages.
    for name in shared:
        s=read(name)
        s=re.sub(r'(?m)^final class ','public final class ',s)
        s=re.sub(r'(?m)^    (?=(?:static (?!\{)|final |class |record |enum |(?:int|boolean|double|long|String|Paths|Careers.Record|int\[\]) \w+))','    public ',s)
        s=re.sub(r'(?m)^        (?=(?:final String |(?:String|int|boolean|void|long|long\[\]|Spec|Map<String,Integer>) \w+))(?=[^\n]*(?:\(|;))',lambda m:m.group() if name!='Careers' or m.start()<s.index('static class Record') else '        public ',s)
        s=s.replace('        final String ','        public final String ').replace('        String description()','        public String description()').replace('        String format(','        public String format(').replace('        int partner(','        public int partner(')
        solo(name,s.replace("        String extra()", "        public String extra()"))
    for path in root.rglob('*.java'):
        if path.stem in shared:continue
        s=path.read_text(encoding='utf8')
        imports=[]
        for n in shared:
            if re.search(r'\b'+n+r'\b',s):
                s=re.sub(r'ru\.middleearth\.marches\.'+n+r'\b',skills+'.'+n,s)
                imports.append('import '+skills+'.'+n+';')
        s=s.replace('package '+base+';','package '+base+';\n'+'\n'.join(imports))
        if path.stem=='CitySnapshot':
            s=s.replace('CitySnapshot.class.getResourceAsStream','ru.middleearth.atlas.Atlas.class.getResourceAsStream')
        save(src/'core'/path.relative_to(root),s)
    save(src/'atlas/Atlas.java','package ru.middleearth.atlas;\n@net.neoforged.fml.common.Mod("marches_atlas") public final class Atlas {}\n')
    for name in ['AstralCanvas','DestinyScreen','DestinyMap','SkillIcons','Tempo']:
        solo(name,read(name))
    solo('Lore',read('Lore').split('    static Art known(')[0]+'}\n')
    c=read('Council')
    solo('Council','package '+skills+';\nimport java.util.*;\nfinal class Council {\n'+c[c.index('    static final String[] TALENTS'):c.index('    record School')]+c[c.index('    record Plan'):c.index('    static final class Reserve')]+'}\n')
    s=read('HeroProgress')
    solo('HeroProgress',s[:s.index('    static void reward')]+s[s.index('    static void apply'):])
    s=read('Vocations').replace('import ru.middleearth.marches.steel.Steel;','')
    s=s.replace('Duel.guardian(m)?Keeper.engaged(p,m):','').replace('||Duel.guardian(m)','').replace('!Duel.guardian(m)','true')
    s=re.sub(r'(?m)^.*Keeper\.support.*$','',s)
    s=s.replace('Steel.cue(p,1,ult?10:9);','p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);')
    solo('Vocations',s)
    solo('Echoes',read('Echoes').replace('else if(!Duel.guardian(m))switch','else switch'))
    s=read('LoreMenu')
    s=s[:s.index('    static void open(ServerPlayer')]+s[s.index('    static void paths(ServerPlayer'):]
    s=s[:s.index('        if(paths){')] + s[s.index('        if(paths){')+len('        if(paths){'):s.index('            return;',s.index('        if(paths){'))]+'    }\n'+s[s.index('    @Override public void broadcastChanges'):]
    s=s.replace('else if(!paths)refresh(c);','').replace('}else if(!Lore.choose(c,n,owner.isCreative()))return false;','}else return false;')
    solo('LoreMenu',s)
    s=read('LoreScreen').replace('modid="marches"','modid="marches_paths"').replace('if(e.getNewScreen()', 'if(Marches.solo()&&e.getNewScreen()').replace('t.getKey().equals("marches.lore")||','')
    solo('LoreScreen',s)
    s=read('TreeKeys').split('    @SubscribeEvent public static void register')[0].replace('modid="marches"','modid="marches_paths"')
    s=re.sub(r'=new KeyMapping\((.*)\);',r'=Marches.solo()?new KeyMapping(\1):null;',s)
    solo('TreeKeys',s+Path('tools/modules/client.inc').read_text(encoding='utf8'))
    solo('Marches',Path('tools/modules/Standalone.java').read_text(encoding='utf8'))

    files=sorted(src.rglob('*.java'))
    args=['--release','21','-encoding','UTF-8','-proc:none','-d',classes.as_posix(),'-classpath','"'+sys.argv[2].replace('\\','/')+'"']
    save(out/'compiler.args','\n'.join(args+['"'+p.as_posix()+'"' for p in files]))
if sys.argv[1]=='prepare':
    for path in (src,classes):
        if path.resolve()!=Path.cwd()/'build'/out.name/path.name:
            raise ValueError('Unsafe generated directory: '+str(path))
        if path.exists():shutil.rmtree(path)
    prepare()

def pack():
    from contextlib import ExitStack
    import tomllib
    meta=(res/'META-INF/neoforge.mods.toml').read_text(encoding='utf8')
    version=tomllib.loads(meta)['mods'][0]['version']
    names={'paths':'Paths of Heroes','core':'Middle-earth Marches','atlas':'Atlas','art':'Artwork','dice':'Dice'}
    if extended:names.update(steel="Steel and Blood",routes="Road Network")
    dist.mkdir(parents=True,exist_ok=True)
    files={k:dist/('LOTR-'+v.replace(' ','-')+'-'+version+'.jar') for k,v in names.items()}
    assert len(list(Path('build/atlas/marches/atlas').rglob('*.mca')))==784,'Missing atlas'
    with ExitStack() as ctx:
        jars={k:ctx.enter_context(zipfile.ZipFile(f,'w',zipfile.ZIP_DEFLATED,compresslevel=3)) for k,f in files.items()}
        for k,z in jars.items():
            if k=='core':continue
            mid='marches_'+k
            loader='lowcodefml' if k in ('dice','art','steel','routes') else 'javafml'
            header=meta[:meta.index('[[mods]]')].replace('javafml',loader)
            deps=meta[meta.index('[[dependencies.'):meta.index('[[dependencies.marches]]\nmodId="lotr"')]
            descriptor=header+'[[mods]]\nmodId="'+mid+'"\nversion="'+version+'"\ndisplayName="LOTR+ '+names[k]+'"\n'+deps.replace('dependencies.marches','dependencies.'+mid)
            z.writestr('META-INF/neoforge.mods.toml',descriptor)
            meta+='\n[[dependencies.marches]]\nmodId="'+mid+'"\ntype="required"\nversionRange="['+version+']"\nordering="AFTER"\nside="BOTH"\n'
            z.write(res/'pack.mcmeta','pack.mcmeta')
        jars['core'].writestr('META-INF/neoforge.mods.toml',meta)
        for p in classes.rglob('*.class'):
            n=p.relative_to(classes).as_posix()
            k='paths' if n.startswith('ru/middleearth/paths/') else 'atlas' if n.startswith('ru/middleearth/atlas/') else 'dice' if '/dice/' in n else 'core'
            if extended and n.startswith('ru/middleearth/marches/steel/'):k='steel'
            if extended and n.startswith('ru/middleearth/marches/routes/'):k='routes'
            jars[k].write(p,n)
        for p in res.rglob('*'):
            if not p.is_file():continue
            n=p.relative_to(res).as_posix()
            if n=='META-INF/neoforge.mods.toml':continue
            if n.startswith('assets/marches/lang/'):
                data=json.loads(p.read_text(encoding='utf8'))
                keys={k:v for k,v in data.items() if k in ['key.marches.'+key for key in ('talents','invoke','ultimate','career')]+['key.categories.marches']}
                jars['paths'].writestr(n,json.dumps(keys,ensure_ascii=False))
                # Separate language file under the art module's namespace.
                jars['art'].write(p,n.replace('assets/marches/','assets/marches_art/'))
            elif n.startswith(('assets/marches/textures/gui/destiny/','assets/marches/font/')) or n=='marches/inscriptions.tsv':
                jars['paths'].write(p,n)
            elif n.startswith('assets/'):jars['art'].write(p,n)
            else:
                jars['core'].write(p,n)
                if n in ('marches/skill-icons.txt','marches/magic-icons.txt'):jars['paths'].write(p,n)
        for p in Path('build/atlas/marches').rglob('*'):
            if p.is_file():jars['atlas'].write(p,p.relative_to('build/atlas').as_posix(),compresslevel=1)
    for k,p in files.items():print(p,p.stat().st_size)
if sys.argv[1]=='pack':pack()
