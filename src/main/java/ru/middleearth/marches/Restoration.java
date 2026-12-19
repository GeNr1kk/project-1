package ru.middleearth.marches;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Workplaces.*;

/** One-time repairs of authored rooms. No chunk tickets and no replacement of unexpected blocks. */
final class Restoration {
    record Change(BlockPos at,Block expected,BlockState after){}
    record Plan(String town,BlockPos anchor,BlockPos access,List<BlockPos> beds,List<Change> changes){}
    static final Map<BlockPos,Plan> plans=new LinkedHashMap<>();
    private static final Map<Long,List<Plan>> areas=new HashMap<>();
    private static final Map<Long,List<Change>> foliage=new HashMap<>();
    private static final Map<Long,List<Residences.House>> districts=new HashMap<>();
    static BlockPos read(String value){
        String[] a=value.split(",");
        return new BlockPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));
    }
    static Block block(String name){
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(name)).orElseThrow(()->new IllegalArgumentException(name));
    }
    static List<String> file(String name){
        try(var stream=Restoration.class.getResourceAsStream("/marches/"+name+".tsv");
            var reader=new BufferedReader(new InputStreamReader(Objects.requireNonNull(stream),StandardCharsets.UTF_8))){
            return reader.lines().toList();
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    static {
        for(var row:file("repairs")){
            var a=row.split(" ");
            var edits=new ArrayList<Change>();
            for(int i=4;i<a.length;i++){
                var c=a[i].split("[=>]");
                var b=c[2].split("/");
                var state=block(b[0]).defaultBlockState();
                if(b.length==3)state=state.setValue(BedBlock.FACING,Direction.byName(b[1])).setValue(BedBlock.PART,
                    b[2].equals("head")?BedPart.HEAD:BedPart.FOOT);
                edits.add(new Change(read(c[0]),block(c[1]),state));
            }
            var beds=a[3].equals("-")?List.<BlockPos>of():Arrays.stream(a[3].split(";")).map(Restoration::read).toList();
            var plan=new Plan(a[0],read(a[1]),read(a[2]),beds,List.copyOf(edits));
            if(plans.put(plan.anchor,plan)!=null)throw new IllegalStateException(row);
            areas.computeIfAbsent(ChunkPos.asLong(plan.anchor),k->new ArrayList<>()).add(plan);
        }
        for(var row:file("indoor")){
            var a=row.split(" ");
            var p=new BlockPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));
            foliage.computeIfAbsent(ChunkPos.asLong(p),k->new ArrayList<>()).add(new Change(p,block(a[3]),Blocks.AIR.defaultBlockState()));
        }
        var cities=new LinkedHashSet<>(SettlementAtlas.index().byId().keySet());
        cities.add(Delving.CITY); // The underground city has its own registry.
        for(var id:cities)for(var h:Residences.houses(id))
            districts.computeIfAbsent(ChunkPos.asLong(h.anchor()),k->new ArrayList<>()).add(h);
    }
    static boolean loaded(ServerLevel l,BlockPos p){return l.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;}
    static boolean protectedAt(ServerLevel l,Realm r,BlockPos p){
        return Households.reserved(l,r,p)||l.getBlockEntity(p)!=null&&!(l.getBlockState(p).getBlock() instanceof BedBlock);
    }
    static boolean bedReady(ServerLevel l,BlockPos p){
        return loaded(l,p)&&l.getBlockState(p).getBlock() instanceof BedBlock&&
            loaded(l,p.relative(l.getBlockState(p).getValue(BedBlock.FACING).getOpposite()))&&Households.head(l,p);
    }
    static void clean(ServerLevel l,Marches.Ledger data,long chunk){
        var plants=foliage.get(chunk);
        if(plants==null||data.realm.cleaned.contains(chunk)||!loaded(l,plants.getFirst().at))return;
        for(var c:plants)if(l.getBlockState(c.at).is(c.expected)&&!protectedAt(l,data.realm,c.at))
            l.setBlock(c.at,c.after,2|16|32);
        data.realm.cleaned.add(chunk);data.setDirty();
    }
    static boolean apply(ServerLevel l,Marches.Ledger data,Plan plan){
        var t=data.realm.towns.get(plan.town);
        if(t==null||t.external||!loaded(l,plan.anchor)||!loaded(l,plan.access))return false;
        if(t.restored.contains(plan.anchor.asLong()))return true;
        if(protectedAt(l,data.realm,plan.anchor)||protectedAt(l,data.realm,plan.access))return false;
        var before=new LinkedHashMap<BlockPos,BlockState>();
        for(var c:plan.changes){
            if(!loaded(l,c.at))return false;
            var s=l.getBlockState(c.at);
            if(s.equals(c.after))continue;
            boolean cleared=s.isAir()&&foliage.getOrDefault(ChunkPos.asLong(c.at),List.of()).stream()
                    .anyMatch(g->g.at.equals(c.at)&&g.expected==c.expected);
            if(!s.is(c.expected)&&!cleared&&!(s.isAir()&&c.after.isAir()))return false;
            if(protectedAt(l,data.realm,c.at)||s.getBlock() instanceof BedBlock&&s.getValue(BedBlock.OCCUPIED))return false;
            if(!c.after.isAir()&&!l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                    new net.minecraft.world.phys.AABB(c.at)).isEmpty())return false;
            before.put(c.at,s);
        }
        for(var c:plan.changes)if(before.containsKey(c.at))l.setBlock(c.at,c.after,2|16|32);
        if(!safe(l,plan.access)||!plan.beds.stream().allMatch(p->bedReady(l,p))){
            before.forEach((p,s)->l.setBlock(p,s,2|16|32));
            return false;
        }
        for(var h:Residences.houses(t.id))if(h.anchor().equals(plan.anchor)){
            for(var resident:t.residents)if(resident.lodging!=null&&resident.lodging.bed()){
                var old=pos(resident.lodging.rest());
                int i=h.beds().indexOf(old);
                if(i>=0&&i<plan.beds.size()&&!old.equals(plan.beds.get(i)))
                    resident.lodging=new Lodging(place(plan.access),place(plan.beds.get(i)),true);
            }
            break;
        }
        t.restored.add(plan.anchor.asLong());t.nextSurvey=0;t.linked=false;t.boundHouses=null;
        data.setDirty();
        return true;
    }
    static void visit(ServerLevel l,Marches.Ledger data){
        var nearby=new LinkedHashSet<Long>();
        for(var player:l.players()){
            var c=player.chunkPosition();
            for(int radius=0;radius<=5;radius++)for(int i=-radius;i<=radius;i++)for(int j=-radius;j<=radius;j++)
                if(Math.max(Math.abs(i),Math.abs(j))==radius)nearby.add(ChunkPos.asLong(c.x+i,c.z+j));
        }
        // Outer districts can lie hundreds of blocks from the discovery marker.
        // Register their fixed settlement without granting a discovery or quest
        // reward. Leave the 112-block player discovery rule in SettlementAtlas.
        for(long k:nearby)for(var h:districts.getOrDefault(k,List.of())){
            if(data.realm.towns.containsKey(h.town())||!loaded(l,h.anchor())
                    ||!Quarters.plans.containsKey(h.anchor()))continue;
            var site=SettlementAtlas.index().byId().get(h.town());
            if(site==null||!SettlementAtlas.fixed(site))continue;
            SettlementAtlas.register(site,data);
            if(data.realm.towns.containsKey(h.town()))data.setDirty();
        }
        for(long k:nearby)clean(l,data,k);
        int budget=24;
        for(long k:nearby)for(var p:areas.getOrDefault(k,List.of())){
            var t=data.realm.towns.get(p.town);
            if(t!=null&&!t.restored.contains(p.anchor.asLong())&&apply(l,data,p)&&--budget==0)return;
        }
        Quarters.visit(l,data,nearby);
        // A save may happen before the next five-second reconciliation.
        int moved=settle(l,data,nearby);
        for(String id:InnStaff.TOWNS)if(InnStaff.visit(l,data,data.realm.towns.get(id)))moved++;
        if(moved>0)AtlasVillages.reconcile(l,data);
    }
    // A pass may inspect hundreds of adjacent rooms. Index occupied points only once per town.
    private static final class Occupancy {
        final Set<BlockPos> beds=new HashSet<>(), jobs=new HashSet<>();
        Occupancy(Town town){
            for(var person:town.residents){
                if(person.lodging!=null)beds.add(pos(person.lodging.rest()));
                if(person.workplace!=null)jobs.add(pos(person.workplace));
            }
        }
    }
    static int settle(ServerLevel l,Marches.Ledger data,Set<Long> nearby){
        int moved=0;
        var occupied=new HashMap<Town,Occupancy>();
        for(long k:nearby)for(var original:districts.getOrDefault(k,List.of())){
            var t=data.realm.towns.get(original.town());
            if(t==null||!t.fixedCity||t.external||t.residents.size()>=Quarters.capacity(t.id)||!loaded(l,original.anchor()))continue;
            int limit=Math.min(12,Math.max(2,Residences.houses(t.id).size()/4));
            var fit=Quarters.selected(t,original.anchor());
            if(original.beds().isEmpty()&&(fit==null||fit.bed()==null))continue;
            if(fit!=null&&!t.interiors.contains(original.anchor().asLong()))continue;
            String trade=fit==null?null:Quarters.trade(fit);
            // Street-level workshops add one specialist slot each, still subject to the city cap.
            if((fit==null||fit.bed()==null&&!fit.terrace()&&!fit.cityRoom())&&t.newCitizens>=limit+(trade==null?0:12))continue;
            if(trade!=null&&(!loaded(l,fit.station())||
                    !l.getBlockState(fit.station()).is(fit.blocks().get(fit.station()).getBlock())))continue;
            var h=Residences.current(t,original);
            var door=h.entrance();
            if(Residences.issue(h)!=null||!safe(l,door)||protectedAt(l,data.realm,door))continue;
            var suite=Apartments.suites.get(original.anchor());
            if(suite!=null&&Apartments.join(l,data,t,fit,suite)){
                occupied.remove(t);
                if(++moved>=4)return moved;
                continue;
            }
            var used=occupied.computeIfAbsent(t,Occupancy::new);
            if(!Collections.disjoint(used.beds,h.beds()))continue;
            for(var bed:h.beds()){
                if(suite!=null&&!bed.equals(fit.bed()))continue;
                if(!bedReady(l,bed)||protectedAt(l,data.realm,bed)||bed.distSqr(door)>121||
                        l.getBlockState(bed).getValue(BedBlock.OCCUPIED))continue;
                var floor=fit!=null&&fit.hall()?Quarters.hallFloor(l,fit):null;
                if(floor!=null&&Direction.Plane.HORIZONTAL.stream().map(bed::relative).noneMatch(floor::contains))continue;
                var bench=Direction.Plane.HORIZONTAL.stream().map((trade==null?door:fit.station())::relative)
                    .filter(p->loaded(l,p)&&safe(l,p)&&!protectedAt(l,data.realm,p))
                    .filter(p->floor==null||floor.contains(p))
                    .filter(p->!used.jobs.contains(p)).findFirst();
                // Two adjoining workshops can share their only aisle. Leave
                // the first worker in place and find a reachable second spot.
                if(bench.isEmpty()&&floor!=null){
                    bench=Direction.Plane.HORIZONTAL.stream().map(fit.station()::relative)
                        .filter(floor::contains)
                        .flatMap(q->Direction.Plane.HORIZONTAL.stream().map(q::relative))
                        .filter(floor::contains)
                        .filter(q->!q.equals(door)&&!used.jobs.contains(q)&&!protectedAt(l,data.realm,q))
                        .findFirst();
                }
                if(bench.isEmpty())continue;
                int n=t.newCitizens++;
                String job=trade!=null?trade:switch(n%4){case 0->"farmer";case 1->"cook";case 2->"builder";default->"smith";};
                var v=new Resident("settled_"+t.id+"_"+n,name(t,n),job,t.residents.size());
                v.origin=t.culture;v.lodging=new Lodging(place(door),place(bed),true);v.workplace=place(bench.get());
                t.residents.add(v);t.housing=Math.max(t.housing,t.residents.size());
                used.beds.add(bed);
                used.jobs.add(bench.get());
                t.linked=false;data.setDirty();Society.seed(t);
                if(++moved>=4)return moved;
                break;
            }
        }
        return moved;
    }
    static String name(Town t,int i){
        String names=switch(t.culture){
            case "shire"->"Додо Белла Фредо Маригольд Хильда Ферди Холда Поло Дейзи Мерло Фалько Иви";
            case "dwarves"->"Харин Нали Вигдис Торви Дориан Брокк Грета Фрин Хельга Эйри Браги Фольк";
            case "elven"->"Калэнон Нимриэль Элендал Лаэриль Эйрион Мириэн Галлан Линвен Элинор Фаэлас Тинвэ Орлин";
            case "rohan"->"Гримвальд Хильда Эдрик Фрида Альдред Эльфлед Беорнвин Теодгар Рунхильд Гармунд Фреавин Херефрид";
            case "gondor"->"Ворон Эленвен Барадор Дирвин Гилдор Марвен Элдарин Лотвен Халрон Нариль Брегон Ивриэль";
            case "mordor"->"Горш Шарг Муграт Загду Шаклук Угр Ларз Краг Снарг Рук Гриз Шуг";
            case "harad","jungle","east"->"Рашид Надира Фаррух Зара Самир Лейла Тарик Амира Кадир Нури Рамиз Айла";
            default->"Эллиот Мара Хальд Рута Фенрик Агнес Тарн Эдна Отто Ида Виллем Ханна";
        };
        if(i>=12&&(t.culture.equals("gondor")||t.culture.equals("dwarves")))names=t.culture.equals("dwarves")
                ?"Борин Фрейдис Трорин Диса Бреннир Эйдис Гроин Сигрун Нарви Урса Хедин Брунна"
                :"Альфир Лотириэль Хиргон Мириэль Эльфир Брианна Артас Нинель Эдрахиль Лириэль Дамрод Нимрия";
        return names.split(" ")[i%12];
    }
    static final int ACTIVE_SETTLERS=8;
    static final int STREET_BUDGET=14;
    record Local(Town town, Resident person, BlockPos at) {}
    static boolean managed(Resident v){
        return Citadel.play(v)!=null||v.id.startsWith("settled_")&&v.employer.isEmpty()&&v.lodging!=null&&v.workplace!=null;
    }
    // Limit the cost of pathfinding independently of the size of the saved registry.
    // Select for each player, then union by identity so distant players each get a neighbourhood.
    private static boolean nearby(ServerLevel level,Place p){
        for(var player:level.players()){
            var at=player.blockPosition();
            if(at.distToCenterSqr(p.x()+0.5,p.y()+0.5,p.z()+0.5)<=64*64)return true;
        }
        return false;
    }
    static Map<Resident,Local> nearbyResidents(ServerLevel l,Marches.Ledger data,int hour){
        var selected=new IdentityHashMap<Resident,Local>();
        var candidates=new ArrayList<Local>();
        for(var t:data.realm.towns.values())if(t.newCitizens>0)for(var v:t.residents){
            if(!managed(v))continue;
            if(!nearby(l,v.lodging.entrance())&&(v.workplace==null||!nearby(l,v.workplace)))continue;
            var routine=Routine.plan(v,Profession.of(t,v),hour);
            var at=pos(routine==Routine.WORK?v.workplace:v.lodging.entrance());
            if(routine==Routine.FREE&&Citadel.play(v)!=null)at=Citadel.play(v);
            if(loaded(l,at))candidates.add(new Local(t,v,at));
        }
        for(var player:l.players()){
            var center=player.blockPosition();
            candidates.stream().filter(c->center.distSqr(c.at)<=64*64)
                .sorted(Comparator.<Local>comparingDouble(c->center.distSqr(c.at)).thenComparing(c->c.person.id))
                .filter(c->safe(l,c.at)).limit(ACTIVE_SETTLERS).forEach(c->selected.put(c.person,c));
        }
        return selected;
    }
    static void residents(ServerLevel l,Marches.Ledger data,int hour,Map<String,Scenery.Actor> actors,Map<String,Duty> duties,
                          Map<Resident,Local> selected){
        for(var local:selected.values()){
            var v=local.person;
            var t=local.town;
            String key="mar_local_"+v.id;
            if(duties.containsKey(key))continue;
            var job=Profession.of(t,v);
            var routine=Routine.plan(v,job,hour);
            var at=local.at;
            var title=v.minor()?Lineage.stage(v,data.realm.hour/24):job.title;
            actors.put(key,new Scenery.Actor(key,Scenery.residentType(t,v),v.name+" · "+title,at.getX(),at.getZ(),"marches_town_"+t.id,v.minor()?at:null));
            if(routine==Routine.WORK||routine==Routine.SLEEP)duties.put(key,new Duty(data,t,v,job,at,routine));
        }
    }
}
