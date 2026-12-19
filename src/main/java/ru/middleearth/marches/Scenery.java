package ru.middleearth.marches;

import ru.middleearth.marches.routes.RoadNet;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.level.BlockEvent;
import static ru.middleearth.marches.Realm.*;

final class Scenery {
    record Actor(String key,String type,String name,int x,int z,String group,BlockPos anchor) {}
    static void update(MinecraftServer s,Marches.Ledger d,double fraction) {
        Realm r=d.realm;
        for(ServerLevel level:s.getAllLevels()) {
            if(!level.dimension().location().toString().equals(r.dimension) || level.players().isEmpty()) continue;
            Map<String,Actor> actors=new HashMap<>();
            long atlasStart=LoadProfile.now();
            if(s.getTickCount()%100==0) for(ServerPlayer p:level.players()) SettlementAtlas.visit(p,d);
            LoadProfile.record(LoadProfile.ATLAS,atlasStart);
            int localHour=Routine.clock(r.hour,level.getDayTime());
            for(var t:r.towns.values())if(!t.external){
                boolean changed=Society.seed(t);
                if(Society.evening(t,localHour)||changed)d.setDirty();
            }
            boolean millenaire=net.neoforged.fml.ModList.get().isLoaded("millenaire");
            if(millenaire&&StaticMap.middleEarth(level)){
                long housingStart=LoadProfile.now();
                Restoration.visit(level,d);
                MinasDistricts.tick(level,d);
                Edoras.tick(level,d);
                RiverPorts.populate(level,d,actors);
                LoadProfile.record(LoadProfile.HOUSING,housingStart);
            }
            if(s.getTickCount()%100==0){
                if(StaticMap.middleEarth(level))Regions.scan(level,d);
                if(millenaire){
                    long millStart=LoadProfile.now();
                    if(StaticMap.middleEarth(level))AtlasVillages.reconcile(level,d);
                    MillenaireTrade.discoverAll(level,d);
                    LoadProfile.record(LoadProfile.MILL,millStart);
                }
            }
            long residentsStart=LoadProfile.now();
            if(StaticMap.middleEarth(level))for(var route:Moria.values())route.populate(level,d,actors,millenaire);
            var selected=millenaire&&StaticMap.middleEarth(level)?Restoration.nearbyResidents(level,d,localHour):null;
            for(Town t:r.towns.values()) {
                if(Moria.of(t.id)!=null||Delving.CITY.equals(t.id))continue;
                if(t.id.equals(MinasBakery.CITY) && near(level,MinasBakery.GATE.getX(),MinasBakery.GATE.getZ(),64))
                    add(actors,"gate_clerk","lotr:gondor_soldier","Приёмщик городского совета",MinasBakery.GATE.getX()+2,MinasBakery.GATE.getZ(),"town_"+t.id);
                boolean atKeep=t.id.equals("helms_deep") && near(level,SettlementAtlas.HORNBURG_X,SettlementAtlas.HORNBURG_Z,112);
                boolean bakery=t.id.equals(MinasBakery.CITY) && MinasBakery.near(level);
                if(!atKeep && !bakery && !near(level,t.x,t.z,112)) continue;
                if(t.external) {
                    Watch.roster(level,r,t,actors);
                    if(millenaire && t.lastExchange<r.hour) { MillenaireTrade.exchange(level,r,t); d.setDirty(); }
                    continue;
                }
                var site=r.dimension.equals("lotr:middle_earth") ? SettlementAtlas.index().byId().get(t.id) : null;
                boolean onAtlas=site!=null;
                int cx=t.id.equals("helms_deep")?SettlementAtlas.HORNBURG_X:t.x;
                int cz=t.id.equals("helms_deep")?SettlementAtlas.HORNBURG_Z:t.z;
                boolean military=millenaire&&atKeep;
                if(military)Hornburg.populate(level,d,t,actors);
                if(onAtlas&&!military) {
                    int pairs=switch(site.plan()) {
                        case CITY, NATIVE, PORT -> 5;
                        case FORT, HALL, GATE -> 3;
                        default -> 2;
                    };
                    for(int i=0;i<pairs;i++) {
                        int offset=12+8*i;
                        int dx=(i%2==0?offset:-offset), dz=(i%3-1)*8;
                        add(actors,"market_"+t.id+i,localType(t,"farmer"),"Житель · "+t.name,cx+dx,cz+dz,"town_"+t.id);
                        boolean patrol=t.guards>i && (t.id.equals("helms_deep") || i%2==0);
                        add(actors,"street_"+t.id+i,patrol?guardType(t.ruler):localType(t,"smith"),
                                patrol?"Дозор · "+t.name:"Ремесленник · "+t.name,cx+dz,cz-dx,"town_"+t.id);
                    }
                }
                if(!t.fixedCity && t.built<t.projects && s.getTickCount()%100==0 && build(level,r,t)) {
                    t.built++;
                    t.linked=false;
                    VillageProject completed=t.villageProject;
                    if(completed!=null) {
                        switch(completed.use) {
                            case HOUSE -> {
                                t.housing+=3;
                                for(Resident settler:t.waitingFamily) {
                                    settler.home=t.residents.size();
                                    settler.homeX=completed.doorX;
                                    settler.homeZ=completed.doorZ;
                                    t.residents.add(settler);
                                }
                                t.waitingFamily.clear();
                                t.familySettled=true;
                            }
                            case MILL -> t.millOperating=true;
                            case GRANARY -> t.granaryOperating=true;
                        }
                        t.villageProject=null;
                    }
                    if(t.residents.size()<t.housing && (completed==null || completed.use==BuildingUse.MILL)) {
                        var jobs=List.of("builder","miller","smith","farmer");
                        var names=List.of("Ива","Торен","Элла","Бран");
                        int i=Math.floorMod(t.built-1,jobs.size());
                        String job=completed!=null && completed.use==BuildingUse.MILL?"miller":jobs.get(i);
                        var artisan=new Resident("r"+(++r.serial),names.get(i),job,t.residents.size());
                        artisan.lodging=t.newWorkshopBed;
                        t.residents.add(artisan);
                        t.nextSurvey=0;
                        r.report(t.name+": мастерская готова, прибыл новый житель.");
                    }
                    d.setDirty();
                }
                if(millenaire&&onAtlas&&WestRoad.town(t.id))WestMarkets.visit(level,d,t);
                if(millenaire&&onAtlas&&NorthTrade.city(t.id))NorthMarkets.visit(level,d,t);
                if((onAtlas||t.regional) && millenaire && !t.linked && !t.id.equals(MinasBakery.CITY)){
                    if(t.meeting==null){
                        var place=cityStreet(level,cx,cz);
                        if(place==null){
                            var top=surface(level,cx,cz);
                            if(top!=null)place=MarketSites.nearby(level,r,top);
                        }
                        if(place!=null){
                            t.meeting=new Place(place.getX(),place.getY(),place.getZ());
                            d.setDirty();
                        }
                    }
                    if(t.meeting!=null)AtlasVillages.sync(level,t);
                }
                if(!onAtlas&&!t.regional) banner(level,t);
                if(t.warehouseY!=Integer.MIN_VALUE && millenaire && t.lastExchange<r.hour) {
                    MillenaireTrade.localWarehouse(level,t,r.hour); d.setDirty();
                }
                if(t.fixedCity && !t.regional && !t.id.equals(MinasBakery.CITY) && !t.cityCache && s.getTickCount()%100==0 && CityStores.place(level,r,t)) {
                    t.cityCache=true; d.setDirty();
                }
                add(actors,"merchant_"+t.id,localType(t,"smith"),"Купец · "+t.name,cx+3,cz,"town_"+t.id);
                if(t.fixedCity) add(actors,"leader_"+t.id,guardType(t.ruler),"Наместник · "+t.name,cx-3,cz,"town_"+t.id);
                for(Resident v:t.residents) {
                    if(selected!=null&&Restoration.managed(v)&&!selected.containsKey(v))continue;
                    if(millenaire&&CityCourts.assigned(t,v)&&v.employer.isEmpty())continue;
                    int dx=(v.home%4)*3-6, dz=4+(v.home/4)*4;
                    if(r.hour%24>=19 || r.hour%24<6) dz+=5;
                    int x=cx+dx,z=cz+dz;
                    if(v.homeX!=0 && (r.hour%24>=19 || r.hour%24<6)) {
                        x=v.homeX; z=v.homeZ;
                    }
                    if(r.hour%24>=6 && r.hour%24<19 && t.grows() && t.millOperating && t.millX!=0 && v.job.equals("miller")) {
                        x=t.millX; z=t.millZ;
                    }
                    if(millenaire && t.id.equals(MinasBakery.CITY) && v.job.equals("miller") && v.employer.isEmpty()) {
                        if(bakery) {
                            add(actors,"local_"+v.id,residentType(t,v),v.name+" · пекарь",
                                    MinasBakery.STATION.getX(),MinasBakery.STATION.getZ(),"town_"+t.id);
                            if(Routine.plan(v,Profession.BAKER,Routine.clock(r.hour,level.getDayTime()))==Routine.FREE&&MinasBakery.work(level,t,r.hour,v)) d.setDirty();
                        }
                        continue;
                    }
                    if(t.grows() && v.employer.isEmpty() && r.hour%24>=6 && r.hour%24<19){
                        if(v.job.equals("builder") && t.villageProject!=null && t.warehouseY!=Integer.MIN_VALUE){
                            x=t.warehouseX+1; z=t.warehouseZ-5;
                        }else if(v.job.equals("innkeeper") || r.hour%24>=16){
                            x=cx+3+v.home%3; z=cz+2;
                        }
                    }
                    if(!v.employer.isEmpty()) {
                        var owner=r.citizens.get(v.employer);
                        if(owner!=null) for(Plot p:owner.plots) if(p.worker.equals(v.id)) { x=p.x; z=p.z; }
                    }
                    String title=role(t,v);
                    if(v.minor()){
                        boolean apprentice=r.hour/24-v.born>=Lineage.APPRENTICE;
                        title=apprentice?"ученик":"ребёнок";
                        if(apprentice&&localHour%24>=9&&localHour%24<15){
                            for(var adult:t.residents)if(Lineage.parentOf(adult,v)&&adult.job.equals(v.apprenticeship)
                                    &&adult.workplace!=null&&adult.employer.isEmpty()){
                                x=adult.workplace.x();z=adult.workplace.z();break;
                            }
                        }else if(v.lodging!=null&&localHour%24>=17){
                            x=v.lodging.entrance().x();z=v.lodging.entrance().z();
                        }
                    }
                    add(actors,"local_"+v.id,residentType(t,v),v.name+" · "+title,x,z,"town_"+t.id);
                }
                if(!military)for(int i=0;i<Math.min(4,(t.guards+2)/3);i++) add(actors,"guard_"+t.id+i,guardType(t.ruler),
                        "Стража · "+t.ruler,cx+5+i*2,cz-3,"town_"+t.id);
                if(t.beaconUntil>r.hour) {
                    BlockPos at=surface(level,t.x,t.z);
                    if(at!=null) level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,at.getX()+.5,at.getY()+1,at.getZ()+.5,4,.1,.3,.1,.04);
                }
            }
            for(Trip j:r.trips) {
                int[] pos=position(r,j,fraction); int x=pos[0],z=pos[1];
                if(!near(level,x,z,88)) continue;
                String group="trip_"+j.id;
                boolean army=j.kind==Passage.ARMY || j.kind==Passage.RELIEF;
                if(RiverPorts.crossing(r,j)){
                    if(!RiverPorts.atPier(j,r.hour+fraction))continue;
                    RiverPorts.boat(level,actors,j,x,z);
                }else{
                add(actors,group+"_driver",army?guardType(j.faction):localType(r.towns.get(j.from),"driver"),j.driver,x,z,group);
                if(j.kind==Passage.RIVER) add(actors,group+"_boat","minecraft:chest_boat","Баржа · "+j.good.label,x+1,z,group);
                if(j.kind==Passage.ROAD) add(actors,group+"_pony","minecraft:donkey","Вьючный пони · "+j.good.label+" ×"+j.load,x+2,z,group);
                for(int i=0;i<Math.min(j.guards,4);i++) add(actors,group+"_guard"+i,guardType(j.faction),"Дружинник",x-2-i,z+1,group);
                }
                if(!j.escort.isEmpty()) {
                    var p=s.getPlayerList().getPlayer(UUID.fromString(j.escort));
                    if(p!=null && p.serverLevel()==level && Math.hypot(p.getX()-x,p.getZ()-z)<72) {
                        if(!j.escorted && j.progress(r.hour+fraction)>.3) { j.escorted=true; d.setDirty(); }
                        if(j.progress(r.hour+fraction)>.75 && r.citizen(j.escort).sorties!=j.id) {
                            r.citizen(j.escort).sorties=j.id; d.setDirty();
                        }
                    }
                }
            }
            for(ServerPlayer p:level.players()) {
                if(StaticMap.middleEarth(level)) cityCrowd(level,p,actors);
                Citizen c=r.citizens.get(p.getStringUUID());
                if(c!=null && !c.companion.isEmpty()) {
                    add(actors,"companion_"+p.getStringUUID(),c.companion.equals("Орри")?"lotr:dwarf_warrior":"lotr:bree_guard",
                            c.companion+" · спутник",p.getBlockX()-2,p.getBlockZ()+1,"companion");
                }
            }
            LoadProfile.record(LoadProfile.RESIDENTS,residentsStart);
            long dutyStart=LoadProfile.now();
            var duties=Workplaces.prepare(level,d,actors,millenaire);
            var city=r.towns.get(MinasBakery.CITY);
            if(millenaire&&city!=null&&StaticMap.middleEarth(level)){
                if(s.getTickCount()%100==0)MinasHomes.assign(level,d,city);
                for(var v:city.residents){
                    if(Restoration.managed(v)&&!selected.containsKey(v))continue;
                    if(CityCourts.MINAS.sites.containsKey(v.id)&&v.employer.isEmpty()){
                        CityCourts.MINAS.schedule(level,d,city,v,localHour,actors,duties);
                        continue;
                    }
                    var job=Profession.of(city,v);
                    if(MinasHomes.home(v)==null||Routine.plan(v,job,localHour)!=Routine.SLEEP)continue;
                    // Do not spawn a second copy at the market while the household is out of range.
                    actors.remove("mar_local_"+v.id);
                    duties.remove("mar_local_"+v.id);
                    var at=Workplaces.pos(v.lodging.entrance());
                    if(!Workplaces.safe(level,at)||!level.hasChunkAt(Workplaces.pos(v.lodging.rest())))continue;
                    add(actors,"local_"+v.id,residentType(city,v),v.name+" · "+role(city,v),at.getX(),at.getZ(),"town_"+city.id);
                    duties.put("mar_local_"+v.id,new Workplaces.Duty(d,city,v,job,at,Routine.SLEEP));
                }
            }
            var edoras=r.towns.get(Edoras.CITY);
            if(millenaire&&edoras!=null&&StaticMap.middleEarth(level)){
                var courts=CityCourts.EDORAS;
                if(s.getTickCount()%100==0)for(var site:courts.sites.values())MinasHomes.releaseEmptyBed(level,site.bed());
                for(var v:edoras.residents)if(courts.sites.containsKey(v.id)&&v.employer.isEmpty())
                    courts.schedule(level,d,edoras,v,localHour,actors,duties);
            }
            if(millenaire&&StaticMap.middleEarth(level))DeepHalls.populate(level,d,actors,duties,localHour);
            if(selected!=null){
                Restoration.residents(level,d,localHour,actors,duties,selected);
                People.schedule(level,d,localHour,actors,duties,selected);
                trimCrowd(level,actors,selected);
            }
            LoadProfile.record(LoadProfile.DUTIES,dutyStart);
            LoadProfile.count(actors.size());
            long actorsStart=LoadProfile.now();
            reconcile(level,actors,duties,r);
            LoadProfile.record(LoadProfile.ACTORS,actorsStart);
        }
    }
    static int[] position(Realm r,Trip j,double fraction) {
        var a=r.towns.get(j.from); var b=r.towns.get(j.to);
        double f=j.progress(r.hour+fraction);
        if(RiverPorts.crossing(r,j))return RiverPorts.position(j,f);
        if(j.kind==Passage.ROAD&&RoadNet.active!=null&&"lotr:middle_earth".equals(r.dimension)){
            var pos=RoadNet.active.position(j.from,j.to,f);
            if(pos!=null)return new int[]{pos.x(),pos.z()};
        }
        if(j.kind==Passage.ROAD && j.to.equals(MinasBakery.CITY)) {
            var gate=MinasBakery.GATE;
            if(f>=0.98) return new int[]{gate.getX()+(int)Math.round(64*(1-f)/0.02),gate.getZ()};
            double approach=f/0.98;
            return new int[]{(int)Math.round(a.x+(gate.getX()+64-a.x)*approach),(int)Math.round(a.z+(gate.getZ()-a.z)*approach)};
        }
        int bend=j.end-j.start>8?24:(j.kind==Passage.RIVER?-12:0);
        return new int[]{(int)Math.round(a.x+(b.x-a.x)*f),(int)Math.round(a.z+(b.z-a.z)*f+Math.sin(Math.PI*f)*bend)};
    }
    static String role(Town town,Resident resident) {
        Profession job=Profession.of(town,resident);
        return job==null?"комендант":job.title;
    }
    static String residentType(Town t,Resident v){
        String specific=switch(t.culture){
            case "rohan" -> switch(v.job){
                case "farmer" -> (v.outfit&1)==0?"rohan_farmer":"rohan_farmhand";
                case "builder" -> (v.outfit&1)==0?"rohan_builder":"rohan_lumberman";
                case "miller","cook" -> "rohan_baker"; case "innkeeper" -> "rohan_meadhost"; default -> null;
            };
            case "gondor" -> switch(v.job){
                case "builder" -> t.fixedCity?"gondor_mason":"gondor_lumberman";
                case "cook" -> "gondor_baker";case "innkeeper" -> "gondor_bartender";default -> null;
            };
            case "shire" -> switch(v.job){
                case "grower" -> "hobbit_orcharder";case "innkeeper" -> "hobbit_bartender";case "builder" -> "hobbit_farmhand";
                case "miller" -> "hobbit_orcharder";default -> null;
            };
            case "east" -> switch(v.job){
                case "builder" -> "easterling_mason";case "miller","cook" -> "easterling_baker";
                case "innkeeper" -> "easterling_bartender";default -> null;
            };
            case "harad" -> switch(v.job){
                case "miller","cook" -> "near_harad_food_trader";case "innkeeper" -> "near_harad_drinks_trader";default -> null;
            };
            case "jungle" -> v.job.equals("builder")?"tauredain_farmhand":null;
            case "bree" -> switch(v.job){
                case "brewer" -> "bree_brewer";case "builder" -> "bree_mason";case "miller" -> "bree_baker";case "innkeeper" -> "bree_innkeeper";default -> null;
            };
            default -> null;
        };
        return specific!=null&&BuiltInRegistries.ENTITY_TYPE.containsKey(ResourceLocation.parse("lotr:"+specific))
            ?"lotr:"+specific:localType(t,v.job);
    }
    private static void dress(Mob mob,Resident v){
        if(v.outfit<0||mob.getTags().contains("marches_attire"))return;
        int[] dyes={0x764534,0x465e47,0x446580,0x885135,0x553953,0x446965,0x9b783b,0x4b5361};
        var slot=v.outfit%3==0?EquipmentSlot.LEGS:EquipmentSlot.CHEST;
        if(!mob.getItemBySlot(slot).isEmpty())return;
        var garment=new net.minecraft.world.item.ItemStack(slot==EquipmentSlot.CHEST?
            net.minecraft.world.item.Items.LEATHER_CHESTPLATE:net.minecraft.world.item.Items.LEATHER_LEGGINGS);
        garment.set(net.minecraft.core.component.DataComponents.DYED_COLOR,
            new net.minecraft.world.item.component.DyedItemColor(dyes[v.outfit%dyes.length],false));
        garment.set(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
        mob.setItemSlot(slot,garment);mob.setDropChance(slot,0);mob.addTag("marches_attire");
    }
    private static String localType(Town t,String job) {
        if(job.equals("captain")) return guardType(t.ruler);

        if(t.id.equals("thranduil_halls"))return job.equals("smith")?"lotr:wood_elf_smith":"lotr:wood_elf";
        if(t.id.equals("erebor"))return job.equals("smith")?"lotr:dwarf_smith":"lotr:dwarf_miner";
        if(t.id.equals("dale_city")||t.id.equals("long_lake"))return job.equals("smith")?"lotr:dale_blacksmith":"lotr:dale_man";
        return switch(t.culture) {
            case "snow"->"lotr:ranger_north";
            case "shire"->"lotr:hobbit_farmer"; case "dwarves"->job.equals("smith")?"lotr:blue_dwarf_smith":"lotr:blue_dwarf_miner";
            case "mordor"->"lotr:mordor_orc"; case "gondor"->switch(job){case "smith"->"lotr:gondor_blacksmith";case "farmer"->"lotr:gondor_farmer";case "builder"->"lotr:gondor_lumberman";case "miller"->"lotr:gondor_baker";default->"lotr:gondor_man";};
            case "rohan"->job.equals("smith")?"lotr:rohan_blacksmith":"lotr:rohan_farmer";
            case "elven"->job.equals("smith")?"lotr:high_elf_smith":"lotr:high_elf";
            case "east"->job.equals("smith")?"lotr:easterling_blacksmith":"lotr:easterling_farmer";
            case "harad"->job.equals("smith")?"lotr:near_harad_blacksmith":"lotr:near_haradrim";
            case "jungle"->job.equals("smith")?"lotr:tauredain":"lotr:tauredain_farmer";
            default->job.equals("smith")?"lotr:bree_blacksmith":"lotr:bree_farmer";
        };
    }
    static String guardType(String faction) {
        return switch(faction) {
            case "gondor"->"lotr:gondor_soldier"; case "mordor"->"lotr:mordor_orc"; case "dwarves"->"lotr:blue_dwarf_warrior";
            case "rohan"->"lotr:rohirrim"; case "elven"->"lotr:high_elf_warrior"; case "east"->"lotr:easterling_warrior";
            case "harad"->"lotr:near_haradrim_warrior"; case "jungle"->"lotr:tauredain_warrior"; default->"lotr:bree_guard";
        };
    }
    static BlockPos surface(ServerLevel level,int x,int z) {
        if(!level.hasChunk(x>>4,z>>4)) return null;
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(x,0,z));
    }
    private static boolean near(ServerLevel level,int x,int z,int distance) {
        return level.players().stream().anyMatch(p->Math.hypot(p.getX()-x,p.getZ()-z)<distance);
    }
    private static void add(Map<String,Actor> map,String key,String type,String name,int x,int z,String group) {
        map.put("mar_"+key,new Actor("mar_"+key,type,name,x,z,"marches_"+group,null));
    }
    // Prefer named residents to anonymous extras. Keep guards and the special Moria floors.
    private static void trimCrowd(ServerLevel l,Map<String,Actor> actors,Map<Resident,Restoration.Local> selected){
        if(selected.isEmpty())return;
        var extras=actors.values().stream().filter(a->a.key.startsWith("mar_crowd_")&&a.anchor==null
                &&a.name.equals("Горожанин")).toList();
        var keep=new HashSet<String>();
        for(var player:l.players()){
            var at=player.blockPosition();
            long locals=selected.values().stream().filter(v->v.at().distSqr(at)<=64*64).count();
            extras.stream().filter(a->Math.hypot(a.x-at.getX(),a.z-at.getZ())<=60)
                .sorted(Comparator.<Actor>comparingDouble(a->Math.hypot(a.x-at.getX(),a.z-at.getZ())).thenComparing(Actor::key))
                .limit(Math.max(0,Restoration.STREET_BUDGET-locals)).forEach(a->keep.add(a.key));
        }
        for(var a:extras)if(!keep.contains(a.key))actors.remove(a.key);
    }
    private static void cityCrowd(ServerLevel level,ServerPlayer player,Map<String,Actor> actors) {
        int px=player.getBlockX(),pz=player.getBlockZ();
        for(int gx=Math.floorDiv(px-55,20);gx<=Math.floorDiv(px+55,20);gx++)
            for(int gz=Math.floorDiv(pz-55,20);gz<=Math.floorDiv(pz+55,20);gz++) {
                int x=gx*20+8,z=gz*20+8;
                if(!level.hasChunk(x>>4,z>>4) || Math.hypot(x-px,z-pz)>58)continue;
                boolean minas=lotr.modern.world.l.R(x>>4,z>>4) && lotr.modern.world.a.B(x,z)>=1;
                var nativeSite=lotr.modern.world.genst.b.V(x>>4,z>>4);
                var nearby=SettlementAtlas.index().byChunk().getOrDefault(net.minecraft.world.level.ChunkPos.asLong(x>>4,z>>4),List.of());
                var site=nearby.stream().filter(t->t.plan()==SettlementAtlas.Plan.CITY || t.plan()==SettlementAtlas.Plan.PORT).findFirst();
                if(!minas && (nativeSite==null || nativeSite.afb.equals("hobbiton")) && site.isEmpty())continue;
                String district=minas?"minas_tirith":site.map(SettlementAtlas.Site::id).orElseGet(()->nativeSite.afb);
                if(district.equals("moria")){
                    var floor=Moria.street(level,x,z,player.getBlockY());
                    if(floor!=null){
                        String key="mar_crowd_moria_"+gx+"_"+gz+"_"+floor.getY();
                        actors.put(key,new Actor(key,civilianType(district),"Горожанин Мории",floor.getX(),floor.getZ(),"marches_town_moria",floor));
                    }
                    continue;
                }
                boolean guard=minas && Math.floorMod(gx+gz,4)==0;
                String type=guard?"lotr:gondor_soldier":civilianType(district);
                add(actors,"crowd_"+district+"_"+gx+"_"+gz,type,guard?"Дозор":"Горожанин",
                        x,z,"town_"+district);
            }
    }
    static String civilianType(String district) {

        String marker=switch(district) {
            case "helm_s_deep" -> "helms_deep";
            case "moria" -> "west_gate";
            case "gundabad" -> "mount_gundabad";
            case "kirith_ungol" -> "cirith_ungol";
            case "osgiliath", "argonath" -> "osgiliath_east";
            default -> district;
        };
        var site=SettlementAtlas.index().byId().get(marker);
        if(marker.equals("thranduil_halls"))return "lotr:wood_elf";
        if(marker.equals("erebor"))return "lotr:dwarf_miner";
        if(marker.equals("dale_city")||marker.equals("long_lake"))return "lotr:dale_man";
        if(site==null) return "lotr:bree_man";
        return switch(site.style()) {
            case SNOW -> "lotr:ranger_north";
            case ROHAN -> "lotr:rohan_man";
            case GONDOR -> "lotr:gondor_man";
            case SHIRE -> "lotr:hobbit_farmer";
            case DWARVEN -> "lotr:blue_dwarf_miner";
            case ELVEN -> "lotr:high_elf";
            case SHADOW -> "lotr:mordor_orc";
            case EAST -> "lotr:easterling_farmer";
            case HARAD -> "lotr:near_haradrim";
            case JUNGLE -> "lotr:tauredain_farmer";
            default -> "lotr:bree_man";
        };
    }
    private static BlockPos cityStreet(ServerLevel level,int x,int z) {
        ServerPlayer player=level.players().stream().min(Comparator.comparingDouble(p->Math.hypot(p.getX()-x,p.getZ()-z))).orElse(null);
        if(player==null)return null;
        var pos=new BlockPos.MutableBlockPos();
        for(int dy=0;dy<=12;dy++)for(int sign:dy==0?new int[]{0}:new int[]{-1,1})
            for(int offset:new int[]{0,-3,3,-6,6}) {
                int y=player.getBlockY()+dy*sign;
                pos.set(x+offset,y-1,z);
                if(!level.hasChunkAt(pos))continue;
                var floor=level.getBlockState(pos);
                if((!floor.isFaceSturdy(level,pos,net.minecraft.core.Direction.UP)&&!floor.is(Blocks.DIRT_PATH)) || floor.is(net.minecraft.tags.BlockTags.LEAVES)
                        || floor.is(net.minecraft.tags.BlockTags.LOGS) || floor.is(net.minecraft.tags.BlockTags.STAIRS))continue;
                pos.move(0,1,0);
                if(level.getBlockState(pos).isAir() && level.getBlockState(pos.above()).isAir())return pos.immutable();
            }
        return null;
    }
    static UUID residentId(String town,String key){
        return UUID.nameUUIDFromBytes(("marches:"+town+"/resident/"+key).getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    // An actor may arrive from a neighbouring chunk after the district
    // has already materialised its resident. Do not change persistent IDs.
    private static final Map<ServerLevel,Map<UUID,java.lang.ref.WeakReference<Entity>>> live=new WeakHashMap<>();
    private static boolean citizenActor(Entity e){
        if(!e.getTags().contains("marches_actor"))return false;
        for(var key:e.getTags())if(key.startsWith("mar_local_")||key.startsWith("mar_watch_"))return true;
        return false;
    }
    static void joining(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel level)||event.isCanceled())return;
        var e=event.getEntity();
        if(!citizenActor(e))return;
        var id=e.getUUID();
        var index=live.computeIfAbsent(level,x->new HashMap<>());
        var previous=level.getEntity(id);
        if(previous==null&&index.containsKey(id))previous=index.get(id).get();
        if(previous!=null&&previous!=e&&!previous.isRemoved()){
            event.setCanceled(true);
            return;
        }
        index.put(id,new java.lang.ref.WeakReference<>(e));
    }
    static void leaving(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event){
        if(!(event.getLevel() instanceof ServerLevel level))return;
        var index=live.get(level);
        if(index==null)return;
        var e=event.getEntity();
        var ref=index.get(e.getUUID());
        if(ref!=null&&ref.get()==e)index.remove(e.getUUID());
    }
    static void unloading(net.neoforged.neoforge.event.level.LevelEvent.Unload event){
        if(event.getLevel() instanceof ServerLevel level)live.remove(level);
    }
    private static void reconcile(ServerLevel level,Map<String,Actor> desired,Map<String,Workplaces.Duty> duties,Realm realm) {
        Set<Entity> visible=new HashSet<>();
        for(ServerPlayer p:level.players()) visible.addAll(level.getEntities((Entity)null,p.getBoundingBox().inflate(112,300,112),e->e.getTags().contains("marches_actor")));
        Map<String,Entity> existing=new HashMap<>();
        for(Entity e:visible) {
            String id=e.getTags().stream().filter(t->t.startsWith("mar_")).findFirst().orElse("");
            if(!desired.containsKey(id) || existing.putIfAbsent(id,e)!=null){
                if(e instanceof Mob mob&&id.startsWith("mar_local_"))Households.leave(mob,Routine.FREE);
                e.discard();
            }
        }
        int spawnBudget=8;
        for(Actor a:desired.values()) {
            var duty=duties.get(a.key);
            boolean baker=duty==null&&a.group.equals("marches_town_"+MinasBakery.CITY) && a.x==MinasBakery.STATION.getX() && a.z==MinasBakery.STATION.getZ();
            if(!near(level,a.x,a.z,92))continue;
            String town=a.group.startsWith("marches_town_")?a.group.substring("marches_town_".length()):"";
            boolean street=a.key.startsWith("mar_crowd_")||a.key.startsWith("mar_local_")
                    ||town.equals("helms_deep")||town.equals("thranduil_halls")||town.equals("erebor");
            BlockPos at=duty!=null?duty.at():a.anchor!=null?a.anchor:baker?MinasBakery.workplace(level):street?cityStreet(level,a.x,a.z):surface(level,a.x,a.z);
            if(at==null&&a.key.startsWith("mar_local_")&&duty==null&&a.anchor==null){
                // Off-shift villagers can have no street at their home offset on steep terrain.
                var settlement=realm.towns.get(town);
                if(settlement!=null&&settlement.meeting!=null){
                    var center=Workplaces.pos(settlement.meeting);
                    if(level.hasChunkAt(center)&&level.players().stream().anyMatch(p->p.distanceToSqr(center.getCenter())<92*92))
                        at=MarketSites.nearby(level,realm,center);
                }
            }
            if(at==null)continue;
            boolean guide=a.key.startsWith("mar_guide_");
            boolean sentry=a.key.startsWith(Hornburg.PREFIX);
            boolean quay=a.key.startsWith("mar_local_wharf_");
            boolean vessel=a.key.startsWith("mar_trip_")&&a.key.endsWith("_boat");
            if(!a.key.startsWith("mar_watch_")&&!vessel&&!quay&&!sentry&&duty==null&&a.anchor!=null&&!a.key.startsWith("mar_guide_in_")){
                // Local children use a surveyed play tile on a Gondorian floor.
                boolean local=town.equals(MinasBakery.CITY)&&a.key.startsWith("mar_local_");
                if(!(local?Workplaces.safe(level,at):Moria.floor(level,at)))continue;
            }
            Entity e=existing.get(a.key);
            var type=BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(a.type)).orElse(null);
            if(type==null) continue;
            UUID residentId=!town.isEmpty()&&(a.key.startsWith("mar_local_")||a.key.startsWith("mar_watch_"))?residentId(town,a.key):null;
            if(residentId!=null&&e==null){
                e=level.getEntity(residentId);
                // Old saves may still be loading the original actor in a neighbouring chunk.
                if(e==null){
                    if(!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(at)))continue;
                    var index=live.get(level);
                    var ref=index==null?null:index.get(residentId);
                    var pending=ref==null?null:ref.get();
                    if(pending!=null&&!pending.isRemoved())continue;
                }
            }
            if(e!=null && residentId!=null && residentId.equals(e.getUUID()) && e.getType()!=type) {
                // Release the old pilot actor's UUID before recreating it on the next update.
                if(e instanceof Mob old)Households.leave(old,Routine.FREE);
                e.discard();
                continue;
            }
            if(e==null || e.getType()!=type || (residentId!=null && !residentId.equals(e.getUUID()))) {
                if(spawnBudget==0) continue;
                Entity previous=e;
                e=type.create(level); if(e==null) continue;
                if(residentId!=null) e.setUUID(residentId);
                e.addTag(a.key); e.addTag(a.group); e.addTag("marches_actor");
                e.setCustomName(Component.literal(a.name)); e.setCustomNameVisible(true); e.setInvulnerable(true);
                if(e instanceof Mob mob) { mob.setPersistenceRequired(); }
                if(e instanceof AbstractChestedHorse horse) horse.setChest(true);
                var spawn=at;
                if(duty!=null&&duty.plan()==Routine.DELIVER&&duty.person().workplace!=null){
                    spawn=Workplaces.pos(duty.person().workplace);
                    if(!Workplaces.safe(level,spawn))spawn=at;
                }
                e.moveTo(spawn.getX()+.5,spawn.getY(),spawn.getZ()+.5,0,0); if(!level.addFreshEntity(e)) continue;
                if(previous!=null) previous.discard();
                spawnBudget--;
            }
            if((residentId!=null||a.anchor!=null)&&!a.name.equals(e.getName().getString()))e.setCustomName(Component.literal(a.name));
            if(a.anchor!=null){
                boolean show=a.key.startsWith("mar_watch_")||quay||vessel||guide||a.key.startsWith("mar_merchant_");
                if(e.isCustomNameVisible()!=show)e.setCustomNameVisible(show);
            }
            if(e instanceof Mob mob) {
                if(a.key.startsWith("mar_watch_")||a.key.startsWith("mar_guard_")
                    ||(a.key.startsWith("mar_street_")&&a.name.startsWith("Дозор · "))){
                    Watch.enlist(mob,town,at,a.key.hashCode());
                    continue;
                }
                if(quay){
                    mob.setNoAi(true);
                    if(mob.blockPosition().distSqr(at)>1)mob.teleportTo(at.getX()+.5,at.getY(),at.getZ()+.5);
                    continue;
                }
                if(sentry){Hornburg.duty(level,mob,a);continue;}
                if(residentId!=null){
                    if(!mob.getTags().contains("marches_attire")||mob.getTags().contains("marches_young")){
                        var home=Marches.ledger(level.getServer()).realm.towns.get(town);
                        if(home!=null)for(var v:home.residents)if(a.key.equals("mar_local_"+v.id)){
                            dress(mob,v);
                            var scale=mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
                            if(scale!=null&&v.minor()){
                                if(mob.addTag("marches_young"))mob.getPersistentData().putDouble("marches_adult_scale",scale.getBaseValue());
                                double size=Marches.ledger(level.getServer()).realm.hour/24-v.born<Lineage.APPRENTICE?.62:.82;
                                scale.setBaseValue(mob.getPersistentData().getDouble("marches_adult_scale")*size);
                            }else if(scale!=null&&mob.removeTag("marches_young")){
                                scale.setBaseValue(mob.getPersistentData().getDouble("marches_adult_scale"));
                                mob.getPersistentData().remove("marches_adult_scale");
                            }
                            break;
                        }
                    }
                    Households.leave(mob,duty==null?Routine.FREE:duty.plan());
                    boolean visibleName=a.anchor==null&&!mob.isSleeping()&&!mob.getTags().contains("marches_inn");
                    if(mob.isCustomNameVisible()!=visibleName)mob.setCustomNameVisible(visibleName);
                }
                if(a.anchor==null&&mob.isNoAi()&&!mob.isSleeping()) mob.setNoAi(false); // Residents loaded from 0.2.0.
                if(duty!=null){duty.perform(level,mob);continue;}
                if(town.equals("moria")){
                    if(mob.isNoAi())mob.setNoAi(false);
                    if(Math.abs(mob.getY()-at.getY())>3 || mob.blockPosition().distSqr(at)>18*18)
                        mob.teleportTo(at.getX()+.5,at.getY(),at.getZ()+.5);
                    if(mob.getNavigation().isDone()){
                        int phase=Math.floorMod((int)(level.getGameTime()/120)+a.key.hashCode(),4);
                        var dest=at.relative(Direction.from2DDataValue(phase),4);
                        if(Moria.floor(level,dest))Moria.schedule(mob,dest);
                    }
                    continue;
                }
                if(a.anchor!=null){
                    boolean stay=guide||a.key.startsWith("mar_merchant_")||a.key.startsWith("mar_leader_");
                    if(mob.blockPosition().distSqr(at)>24*24||Math.abs(mob.getY()-at.getY())>3)
                        mob.teleportTo(at.getX()+.5,at.getY(),at.getZ()+.5);
                    if(stay){
                        if(!mob.isNoAi())mob.setNoAi(true);
                        if(mob.distanceToSqr(at.getX()+.5,at.getY(),at.getZ()+.5)>1)
                            mob.teleportTo(at.getX()+.5,at.getY(),at.getZ()+.5);
                        var visitor=level.getNearestPlayer(mob,10);
                        if(visitor!=null){
                            float yaw=(float)Math.toDegrees(Math.atan2(visitor.getZ()-mob.getZ(),visitor.getX()-mob.getX()))-90;
                            mob.setYRot(yaw);mob.setYHeadRot(yaw);mob.setYBodyRot(yaw);
                        }
                    }else{
                        if(mob.isNoAi())mob.setNoAi(false);
                        if(town.equals(MinasBakery.CITY)&&a.key.startsWith("mar_local_")){
                            if(mob.getTarget()==null&&mob.getNavigation().isDone()&&mob.blockPosition().distSqr(at)>4)
                                mob.getNavigation().moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,1);
                            continue;
                        }
                        var route=Moria.of(town);
                        int step=((level.getGameTime()/120+a.key.hashCode())&1)==0?0:4;
                        BlockPos dest=at.offset(route.dx*step,0,route.dz*step);
                        Moria.schedule(mob,dest);
                    }
                    continue;
                }
                if(mob.getTarget()!=null) continue;
                boolean local=a.group.startsWith("marches_town_");
                int limit=baker?2:a.key.startsWith("mar_local_")?8:local?28:12;
                if(mob.blockPosition().distSqr(at)>limit*limit) {
                    if(!local && mob.blockPosition().distSqr(at)>48*48)
                        mob.teleportTo(at.getX()+.5,at.getY(),at.getZ()+.5);
                    else mob.getNavigation().moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,1);
                } else if(local && !baker && mob.getNavigation().isDone()) {
                    int phase=(int)(level.getGameTime()/100)+a.key.hashCode();
                    int dx=switch(Math.floorMod(phase,4)){case 0->6;case 2->-6;default->0;};
                    int dz=switch(Math.floorMod(phase,4)){case 1->6;case 3->-6;default->0;};
                    BlockPos to=street?cityStreet(level,a.x+dx,a.z+dz):surface(level,a.x+dx,a.z+dz);
                    if(to!=null && mob.blockPosition().distSqr(to)>4 && level.getFluidState(to.below()).isEmpty())
                        mob.getNavigation().moveTo(to.getX()+.5,to.getY(),to.getZ()+.5,.85);
                }
            } else if(e.distanceToSqr(at.getX()+.5,at.getY(),at.getZ()+.5)>1.2)
                e.teleportTo(at.getX()+.5,at.getY(),at.getZ()+.5);
        }
    }
    private static void banner(ServerLevel l,Town t) {
        BlockPos pos=surface(l,t.x-3,t.z-4); if(pos==null) return;
        pos=new BlockPos(pos.getX(),t.bannerY==Integer.MIN_VALUE?pos.getY():t.bannerY,pos.getZ());
        Block b=switch(t.ruler) { case "mordor"->Blocks.BLACK_BANNER; case "gondor"->Blocks.WHITE_BANNER; case "dwarves"->Blocks.BLUE_BANNER; default->Blocks.GREEN_BANNER; };
        var old=l.getBlockState(pos);
        if(old.is(b)) return;
        if((old.isAir() || old.getBlock() instanceof AbstractBannerBlock) && l.getBlockState(pos.below()).isSolidRender(l,pos.below())) {
            l.setBlockAndUpdate(pos,b.defaultBlockState()); t.bannerY=pos.getY();
        }
    }
    private static boolean build(ServerLevel l,Realm r,Town t) {
        if(t.fixedCity || t.external) return false;
        if(StaticMap.middleEarth(l) && StaticMap.nearCity(t.x-65,t.z-65,t.x+65,t.z+65,300))return false;
        int margin=SettlementAtlas.index().byId().containsKey(t.id)?42:14;
        for(int attempt=0;attempt<24;attempt++) {
            int side=attempt%4, spread=10+(attempt/4)*7;
            int dx=side==0?margin:side==2?-margin:spread;
            int dz=side==1?margin:side==3?-margin:spread;
            BlockPos pos=surface(l,t.x+dx,t.z+dz);
            if(pos==null || !near(l,pos.getX(),pos.getZ(),96) || !buildable(l,r,pos)) continue;
            Block wall=switch(t.culture) {
                case "dwarves","mordor" -> Blocks.DEEPSLATE_BRICKS;
                case "gondor" -> Blocks.STONE_BRICKS;
                case "harad" -> Blocks.CUT_SANDSTONE;
                case "rohan" -> Blocks.STRIPPED_SPRUCE_WOOD;
                case "shire" -> Blocks.BRICKS;
                case "elven" -> Blocks.BIRCH_PLANKS;
                case "snow" -> Blocks.SPRUCE_PLANKS;
                case "east" -> Blocks.RED_TERRACOTTA;
                case "jungle" -> Blocks.JUNGLE_PLANKS;
                default -> Blocks.OAK_PLANKS;
            };
            for(int x=0;x<5;x++) for(int z=0;z<6;z++) {
                var at=pos.offset(x,0,z);
                for(int y=-2;y<0;y++) if(l.getBlockState(at.above(y)).canBeReplaced()) l.setBlockAndUpdate(at.above(y),Blocks.COBBLESTONE.defaultBlockState());
                l.setBlockAndUpdate(at.below(),Blocks.SPRUCE_PLANKS.defaultBlockState());
                boolean edge=x==0 || x==4 || z==0 || z==5;
                for(int y=0;y<3;y++) {
                    Block block=edge?wall:Blocks.AIR;
                    if(z==0 && x==2 && y<2) block=Blocks.AIR;
                    if(y==1 && (x==0||x==4) && z==3) block=Blocks.GLASS_PANE;
                    l.setBlockAndUpdate(at.above(y),block.defaultBlockState());
                }
                int ridge=3+Math.min(x,4-x);
                if(z==0 || z==5) for(int y=3;y<ridge;y++)l.setBlockAndUpdate(at.above(y),wall.defaultBlockState());
                l.setBlockAndUpdate(at.above(ridge),Blocks.SPRUCE_SLAB.defaultBlockState());
            }
            Block station=switch(t.built%4) {
                case 0->Blocks.BARREL; case 1->Blocks.GRINDSTONE; case 2->Blocks.SMITHING_TABLE; default->Blocks.LOOM;
            };
            if(t.villageProject!=null) station=switch(t.villageProject.use) {
                case MILL -> Blocks.GRINDSTONE;
                case GRANARY -> Blocks.BARREL;
                case HOUSE -> Blocks.CRAFTING_TABLE;
            };
            if(t.villageProject!=null && t.villageProject.use==BuildingUse.HOUSE) {
                t.villageProject.doorX=pos.getX()+2;
                t.villageProject.doorZ=pos.getZ()-1;
                var bed=Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING,net.minecraft.core.Direction.SOUTH);
                for(int x=1;x<=3;x++) {
                    l.setBlock(pos.offset(x,0,1),bed,2);
                    l.setBlock(pos.offset(x,0,2),bed.setValue(BedBlock.PART,net.minecraft.world.level.block.state.properties.BedPart.HEAD),2);
                }
            }
            if(t.villageProject!=null && t.villageProject.use==BuildingUse.MILL) {
                t.millX=pos.getX()+2; t.millZ=pos.getZ()-1;
            }
            t.newWorkshopBed=null;
            if(t.villageProject==null||t.villageProject.use==BuildingUse.MILL){
                var bed=Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING,net.minecraft.core.Direction.SOUTH);
                var head=pos.offset(3,0,2);
                l.setBlock(head.north(),bed,2);
                l.setBlock(head,bed.setValue(BedBlock.PART,net.minecraft.world.level.block.state.properties.BedPart.HEAD),2);
                if(Households.head(l,head)){
                    t.newWorkshopBed=new Lodging(Workplaces.place(pos.offset(2,0,1)),Workplaces.place(head),true);
                    t.villageBeds.add(t.newWorkshopBed.rest());
                }
            }
            l.setBlockAndUpdate(pos.offset(3,0,4),station.defaultBlockState());
            boolean house=t.villageProject!=null&&t.villageProject.use==BuildingUse.HOUSE;
            if(t.villageProject!=null){
                BlockPos stationPos=house?pos.offset(2,0,2):pos.offset(3,0,4);
                t.completedSites.put(t.villageProject.use,new Place(stationPos.getX(),stationPos.getY(),stationPos.getZ()));
            }
            if(t.warehouseY==Integer.MIN_VALUE) {
                BlockPos store=pos.offset(1,0,house?4:2);
                l.setBlockAndUpdate(store,Blocks.CHEST.defaultBlockState());
                t.warehouseX=store.getX(); t.warehouseY=store.getY(); t.warehouseZ=store.getZ();
            }
            return true;
        }
        return false;
    }
    private static boolean buildable(ServerLevel level,Realm realm,BlockPos origin) {
        for(int x=0;x<5;x++) for(int z=0;z<6;z++) {
            var pos=origin.offset(x,0,z);
            if(!level.hasChunkAt(pos) || claimed(realm,pos,null)) return false;
            var ground=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos).below();
            if(Math.abs(ground.getY()-origin.getY()+1)>1) return false;
            var state=level.getBlockState(ground);
            if(!state.is(net.minecraft.tags.BlockTags.DIRT) && !state.is(Blocks.STONE)
                    && !state.is(Blocks.SAND) && !state.is(Blocks.GRAVEL)) return false;
            for(int y=ground.getY()+1;y<=origin.getY()+5;y++) {
                var above=level.getBlockState(new BlockPos(pos.getX(),y,pos.getZ()));
                if(!above.canBeReplaced() || !above.getFluidState().isEmpty()) return false;
            }
        }
        return true;
    }
    static boolean claimed(Realm r,BlockPos pos,String except) {
        for(var entry:r.citizens.entrySet()) if(!entry.getKey().equals(except)) for(var p:entry.getValue().plots)
            if(Math.abs(pos.getX()-p.x)<=6 && Math.abs(pos.getZ()-p.z)<=6) return true;
        return false;
    }
    static void breakBlock(BlockEvent.BreakEvent e) {
        if(e.getPlayer() instanceof ServerPlayer p && protectedAt(p,e.getPos())) e.setCanceled(true);
    }
    static void placeBlock(BlockEvent.EntityPlaceEvent e) {
        if(e.getEntity() instanceof ServerPlayer p && protectedAt(p,e.getPos())) e.setCanceled(true);
    }
    static boolean protectedAt(ServerPlayer p,BlockPos pos) {
        Realm r=Marches.ledger(p.server).realm;
        return MarketCommands.here(p,r)&&Lords.denied(r,p.getStringUUID(),pos,Domain.Use.BUILD);
    }
}
