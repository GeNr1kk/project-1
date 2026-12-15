package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;
import static ru.middleearth.marches.RoadNet.*;

final class Roads {
    static void load(MinecraftServer server){
        active=null;
        var stops=new TreeMap<String,P>();
        MarketSites.sites.forEach((id,list)->stops.put(id,new P(list.getFirst().x(),list.getFirst().z())));
        for(var site:SettlementAtlas.index().byId().values())
            if(site.plan()!=SettlementAtlas.Plan.RUIN&&StaticMap.villageAllowed(site))
                stops.putIfAbsent(site.id(),new P(site.x(),site.z()));
        stops.put("minas_tirith",point(MinasBakery.GATE));
        stops.put("helms_deep",new P(SettlementAtlas.HORNBURG_X,SettlementAtlas.HORNBURG_Z));
        try(var reader=server.getResourceManager().openAsReader(ResourceLocation.parse("lotr:roads/roads.json"))){
            active=RoadNet.read(reader,stops);
            com.mojang.logging.LogUtils.getLogger().info("Marches roads: {} stops, {} tracks, {} transfers",
                stops.size(),active.tracks.size(),active.transfers);
        }catch(Exception ex){
            com.mojang.logging.LogUtils.getLogger().warn("Roads unavailable, using direct fares",ex);
        }
    }
    static String summary(Post.Route route){
        var path=active==null?null:active.between(route.from(),route.to());
        if(path==null)return "Расстояние по прямой.";
        return path.transfers()==0?"По трактам.":"Тракты и переезды между ними ("+path.transfers()+").";
    }
    static P point(BlockPos b){return new P(b.getX(),b.getZ());}
    static boolean board(ServerLevel l,BlockPos b){
        var s=l.getBlockState(b);
        return s.is(InnDecor.BOARD.get())||s.is(InnDecor.BOARD_EAST.get());
    }
    static boolean open(ServerPlayer p,BlockPos b){
        if(!board(p.serverLevel(),b)&&!board(p.serverLevel(),b.above()))return false;
        show(p,Marches.ledger(p.server).realm,b);
        return true;
    }
    static String compass(P a,P b){
        int n=(int)Math.round(Math.atan2(b.z()-a.z(),b.x()-a.x())*4/Math.PI);
        return List.of("В","ЮВ","Ю","ЮЗ","З","СЗ","С","СВ").get(Math.floorMod(n,8));
    }
    static Component name(String id){
        return Component.translatableWithFallback("lotr.waypoint."+id,id.replace('_',' '));
    }
    static void atlas(ServerPlayer p,Realm r,Realm.Citizen c,String[] args){
        boolean all=args.length>1&&args[1].equals("all");
        int page=args.length>(all?2:1)?MarketCommands.number(args,all?2:1,1,10000):1;
        var places=new TreeMap<String,P>();
        r.towns.forEach((id,t)->places.put(id,new P(t.x,t.z)));
        if("lotr:middle_earth".equals(r.dimension))
            SettlementAtlas.index().byId().forEach((id,s)->places.put(id,new P(s.x(),s.z())));
        if(active!=null&&"lotr:middle_earth".equals(r.dimension))places.putAll(active.stops);
        int total=places.size();
        if(!all)places.keySet().retainAll(c.discovered);
        var here=point(p.blockPosition());
        var ids=new ArrayList<>(places.keySet());
        if(MarketCommands.here(p,r))ids.sort(Comparator.comparingInt(id->here.dist(places.get(id))));
        int pages=Math.max(1,(ids.size()+4)/5);
        Realm.require(page<=pages,"Последняя страница · "+pages);
        MarketCommands.say(p,(all?"Общий атлас":"Личная карта")+"  ·  "+ids.size()+" / "+total+"  ·  "+page+" из "+pages);
        for(String id:ids.subList(5*(page-1),Math.min(ids.size(),5*page))){
            var spot=places.get(id);
            boolean known=c.discovered.contains(id);
            var line=Component.literal(known?"◆  ":"◇  ").withStyle(known?ChatFormatting.GOLD:ChatFormatting.GRAY);
            if("lotr:middle_earth".equals(r.dimension)&&SettlementAtlas.index().byId().containsKey(id))
                line.append(name(id));
            else line.append(r.towns.containsKey(id)?r.towns.get(id).name:id);
            line.append("  ·  "+spot.x()+"  "+spot.z()+"  ·  "+id);
            if(known&&active!=null&&active.stops.containsKey(id)&&StaticMap.middleEarth(p.serverLevel()))
                line.append(Component.literal("  [Путь]").withStyle(s->s.withColor(ChatFormatting.YELLOW)
                    .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,"/marches roads "+id))));
            p.sendSystemMessage(line);
        }
        String base=all?"map all ":"map ";
        var links=new ArrayList<String>();
        if(page>1)Collections.addAll(links,"Назад",base+(page-1));
        if(page<pages)Collections.addAll(links,"Далее",base+(page+1));
        Collections.addAll(links,all?"Моя карта":"Общий атлас",all?"map":"map all","Тракты","roads");
        MarketCommands.row(p,"",links.toArray(String[]::new));
    }
    static void guide(ServerPlayer p,Realm.Citizen c,String id){
        Realm.require(active!=null&&StaticMap.middleEarth(p.serverLevel()),"Войдите в Средиземье.");
        Realm.require(c.discovered.contains(id),"Сначала посетите это место.");
        P here=point(p.blockPosition());
        var g=active.towards(here,active.nearest(here),id);
        Realm.require(g!=null,"У этого места нет остановки.");
        if(here.dist(active.stops.get(id))<=8){MarketCommands.say(p,"Вы у цели.");return;}
        p.sendSystemMessage(Component.empty().append(name(id)).append("  ·  ≈ "+g.distance()+" бл.  ·  переездов "+g.transfers()).withStyle(ChatFormatting.GOLD));
        MarketCommands.say(p,"Следующая точка · "+compass(here,g.next())+"  X "+g.next().x()+"  Z "+g.next().z());
        MarketCommands.row(p,"","Обновить","roads "+id,"Извозчики","coach","Моя карта","map");
    }
    static void show(ServerPlayer p,Realm r,BlockPos b){
        if(active!=null&&StaticMap.middleEarth(p.serverLevel())){
            P here=point(b);
            Edge e=active.nearest(here);
            P foot=e.project(here);
            MarketCommands.say(p,"Ближайший тракт · X "+foot.x()+"  Z "+foot.z()+" · "+here.dist(foot)+" бл.");
            for(var g:active.directions(foot,e))
                p.sendSystemMessage(Component.literal(compass(foot,g.next())+"  ").append(name(g.id()))
                    .append(" · ≈ "+g.distance()+" бл."+(g.transfers()>0?" · с переездом":"")).withStyle(ChatFormatting.GOLD));
            r.signposts.values().stream().map(BlockPos::of).filter(s->s.distSqr(b)<256*256)
                .min(Comparator.comparingDouble(b::distSqr)).ifPresent(s->MarketCommands.say(p,"Указатель · "+s.toShortString()));
        }else MarketCommands.say(p,"Тракты Средиземья здесь недоступны.");
        MarketCommands.row(p,"Почтовый двор","Извозчики","coach","Почта","mail","Караваны","routes","Карта","map");
    }

    // Each section has shared endpoints with its neighbours. Limit work to loaded chunks.
    static void tick(ServerPlayer p,Marches.Ledger data){
        var l=p.serverLevel();
        if(active==null||!StaticMap.middleEarth(l))return;
        Realm r=data.realm;
        P here=point(p.blockPosition());
        for(var label:l.getEntitiesOfClass(Display.TextDisplay.class,p.getBoundingBox().inflate(32),
            d->d.getTags().contains("marches_wayboard"))){
            if(!board(l,label.blockPosition()))label.discard();
        }
        if(r.signposts.entrySet().removeIf(entry->{
            BlockPos b=BlockPos.of(entry.getValue());
            return b.distSqr(p.blockPosition())<1024&&l.hasChunkAt(b)&&!board(l,b.above())&&!board(l,b.above(2));
        }))data.setDirty();
        var near=active.tracks.stream().filter(e->e.project(here).dist(here)<56)
            .sorted(Comparator.comparingInt(e->e.project(here).dist(here))).toList();
        for(var e:near){
            int n=(e.length()+15)/16;
            int mid=Math.min(n-1,(int)(e.fraction(here)*n));
            for(int off:new int[]{0,-1,1,-2,2,-3,3}){
                int i=mid+off;
                if(i<0||i>=n)continue;
                P a=e.a().towards(e.b(),(double)i/n),b=e.a().towards(e.b(),(double)(i+1)/n);
                String key=a.x()+","+a.z()+"/"+b.x()+","+b.z();
                if(r.roadwork.contains(key)||a.dist(here)>72)continue;
                if(!l.hasChunksAt(Math.min(a.x(),b.x())-16,Math.min(a.z(),b.z())-16,
                        Math.max(a.x(),b.x())+16,Math.max(a.z(),b.z())+16))continue;
                var top=Scenery.surface(l,a.x(),a.z());
                if(top==null||Math.abs(top.getY()-p.getBlockY())>48)continue;
                var path=walk(l,r,a,b);
                if(!path.isEmpty())pave(l,r,path);
                if(n>=2&&(i%8==0||i==n-1||!path.isEmpty())){
                    BlockPos post=place(l,r,e,a.towards(b,.5),path);
                    if(post!=null)r.signposts.put(key,post.asLong());
                }
                r.roadwork.add(key);
                data.setDirty();
                return;
            }
        }
    }
    static boolean earth(ServerLevel l,BlockPos floor){
        var s=l.getBlockState(floor);
        if(s.is(Blocks.GRASS_BLOCK)||s.is(Blocks.DIRT)||s.is(Blocks.COARSE_DIRT)||s.is(Blocks.PODZOL))return true;
        var id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock());
        return id.getNamespace().equals("lotr")&&id.getPath().endsWith("grass_block");
    }
    static BlockPos ground(ServerLevel l,Realm r,P p){
        BlockPos b=Scenery.surface(l,p.x(),p.z());
        if(b==null||!l.getWorldBorder().isWithinBounds(b))return null;
        if(!l.isEmptyBlock(b.above())&&!(l.getBlockState(b).is(Blocks.TALL_GRASS)&&l.getBlockState(b.above()).is(Blocks.TALL_GRASS)))return null;
        var plant=l.getBlockState(b);
        if(!plant.isAir()&&!plant.is(Blocks.SHORT_GRASS)&&!plant.is(Blocks.FERN)&&!plant.is(Blocks.TALL_GRASS))return null;
        var below=l.getBlockState(b.below());
        if(!earth(l,b.below())&&!road(l,b)&&!below.is(Blocks.COBBLESTONE))return null;
        if(Households.reserved(l,r,b)||r.justice.at(b.asLong())!=null||l.getBlockEntity(b.below())!=null)return null;
        return b;
    }
    static boolean road(ServerLevel l,BlockPos b){
        var s=l.getBlockState(b.below());
        if(s.is(Blocks.DIRT_PATH)||s.is(Blocks.GRAVEL))return true;
        var id=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock());
        return id.getNamespace().equals("lotr")&&(id.getPath().endsWith("_path_block")||
            id.getPath().endsWith("_path_slab")||id.getPath().equals("gravel_slab"));
    }
    // Select the same anchor from either adjacent section. Prefer an existing carriageway.
    static P anchor(ServerLevel l,Realm r,P hint){
        P best=null;
        int score=100;
        for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
            var p=new P(hint.x()+x,hint.z()+z);
            int d=x*x+z*z;
            if(d>=score||d>16)continue;
            var b=ground(l,r,p);
            if(b==null)continue;
            if(!road(l,b))d+=18;
            if(d<score){best=p;score=d;}
        }
        return best;
    }
    static List<BlockPos> walk(ServerLevel l,Realm r,P start,P goal){
        record Step(BlockPos at,int cost,int score){}
        var q=new PriorityQueue<Step>(Comparator.comparingInt(Step::score));
        var prev=new HashMap<P,BlockPos>();
        var costs=new HashMap<P,Integer>();
        start=anchor(l,r,start);
        goal=anchor(l,r,goal);
        if(start==null||goal==null||start.equals(goal))return List.of();
        var corridor=new Edge(start,goal);
        BlockPos root=ground(l,r,start);
        if(root==null||ground(l,r,goal)==null)return List.of();
        q.add(new Step(root,0,0));costs.put(start,0);
        for(int count=0;count<260&&!q.isEmpty();count++){
            var s=q.remove();
            P pos=point(s.at);
            if(costs.get(pos)!=s.cost)continue;
            if(pos.equals(goal)){
                var list=new ArrayList<BlockPos>();
                for(var b=s.at;b!=null;b=prev.get(point(b)))list.add(b);
                return list;
            }
            for(var d:Direction.Plane.HORIZONTAL){
                P next=point(s.at.relative(d));
                int drift=corridor.project(next).dist(next);
                if(drift>5)continue;
                var b=ground(l,r,next);
                if(b==null||Math.abs(b.getY()-s.at.getY())>1)continue;
                int cost=s.cost+10+drift*2+(earth(l,b.below())?4:0)+(b.getY()==s.at.getY()?0:6);
                if(cost>=costs.getOrDefault(next,Integer.MAX_VALUE))continue;
                costs.put(next,cost);prev.put(next,s.at);
                q.add(new Step(b,cost,cost+next.dist(goal)*10));
            }
        }
        return List.of();
    }
    static void pave(ServerLevel l,Realm r,List<BlockPos> path){
        // Survey first. An earlier shoulder must not be mistaken for an existing road.
        Set<BlockPos> center=new LinkedHashSet<>(),shoulder=new LinkedHashSet<>();
        for(var b:path){
            if(road(l,b))continue;
            center.add(b);
            for(var d:Direction.Plane.HORIZONTAL){
                var side=ground(l,r,point(b.relative(d)));
                if(side!=null&&side.getY()==b.getY())shoulder.add(side);
            }
        }
        for(var b:center)surface(l,b);
        for(var b:shoulder)surface(l,b);
    }
    static void surface(ServerLevel l,BlockPos b){
        if(!earth(l,b.below()))return;
        if(l.getBlockState(b).is(Blocks.TALL_GRASS))l.removeBlock(b.above(),false);
        if(!l.isEmptyBlock(b))l.removeBlock(b,false);
        l.setBlock(b.below(),Blocks.DIRT_PATH.defaultBlockState(),2);
    }
    static BlockPos place(ServerLevel l,Realm r,Edge e,P center,List<BlockPos> path){
        if(r.signposts.values().stream().anyMatch(v->point(BlockPos.of(v)).dist(center)<105))return null;
        boolean east=Math.abs(e.b().x()-e.a().x())<Math.abs(e.b().z()-e.a().z());
        Direction face=east?Direction.EAST:Direction.SOUTH;
        Direction along=face.getClockWise();
        for(int shift:new int[]{0,2,-2,4,-4,6,-6})for(int side:new int[]{-4,4,-5,5,-3,3,-6,6,-7,7}){
            P mid=new P(center.x()+shift*along.getStepX(),center.z()+shift*along.getStepZ());
            P loc=new P(mid.x()+side*face.getStepX(),mid.z()+side*face.getStepZ());
            BlockPos base=ground(l,r,loc);
            if(base==null||!earth(l,base.below())||!l.isEmptyBlock(base))continue;
            if(path.stream().anyMatch(b->point(b).dist(loc)<3))continue;
            boolean verge=false;
            for(int step=2;step<=6;step++){
                var lane=ground(l,r,point(base.relative(face,side>0?-step:step)));
                if(lane!=null&&Math.abs(lane.getY()-base.getY())<=1&&road(l,lane)){verge=true;break;}
            }
            if(!verge)continue;
            boolean clear=true;
            for(int h=1;h<=3;h++)for(int i=-1;i<=1;i++){
                var b=base.above(h).relative(along,i);
                if(!l.isEmptyBlock(b)||Households.reserved(l,r,b)||r.justice.at(b.asLong())!=null
                    ||!l.getEntitiesOfClass(LivingEntity.class,new AABB(b)).isEmpty())clear=false;
            }
            var guides=active.directions(e.project(loc),e);
            if(!clear||guides.isEmpty())continue;
            for(int k=-2;k<=2;k++)for(int offset=-1;offset<=1;offset++){
                var vergePos=base.relative(face,k).relative(along,offset);
                var plant=l.getBlockState(vergePos);
                if(!Households.reserved(l,r,vergePos)&&r.justice.at(vergePos.asLong())==null&&
                    (plant.is(Blocks.TALL_GRASS)||plant.is(Blocks.SHORT_GRASS)||plant.is(Blocks.FERN)))
                    l.removeBlock(vergePos,false);
            }
            l.setBlock(base,Blocks.DARK_OAK_FENCE.defaultBlockState(),3);
            for(int i=0;i<guides.size();i++){
                var g=guides.get(i);
                var panel=base.above(guides.size()-i);
                l.setBlock(panel,(east?InnDecor.BOARD_EAST:InnDecor.BOARD).get().defaultBlockState(),3);
                var text=Component.empty().append(name(g.id()).copy().withStyle(ChatFormatting.GOLD))
                    .append(Component.literal("\n"+compass(e.project(loc),g.next())+"  ·  "+g.distance()+" бл."+(g.transfers()>0?" *":"")).withStyle(ChatFormatting.YELLOW));
                label(l,panel,face,text);
                label(l,panel,face.getOpposite(),text);
            }
            return base;
        }
        return null;
    }
    static void label(ServerLevel l,BlockPos b,Direction face,Component text){
        var d=EntityType.TEXT_DISPLAY.create(l);
        if(d==null)return;
        var tag=d.saveWithoutId(new CompoundTag());
        tag.putString("text",Component.Serializer.toJson(text,l.registryAccess()));
        tag.putInt("background",0);
        tag.putBoolean("shadow",true);
        tag.putInt("line_width",106);
        d.load(tag);
        d.moveTo(b.getX()+.5+face.getStepX()*.15,b.getY()+.24,b.getZ()+.5+face.getStepZ()*.15,face.toYRot(),0);
        d.addTag("marches_wayboard");
        l.addFreshEntity(d);
    }
}
