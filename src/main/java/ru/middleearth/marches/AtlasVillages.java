package ru.middleearth.marches;

import java.util.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import org.millenaire.building.*;
import org.millenaire.village.*;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.MinasCity.point;

/** Millénaire records for LOTR settlements. Marches alone places blocks and spawns their actors. */
public final class AtlasVillages {
    public interface Anchor {
        void marchesCenter(BlockPos position);
    }
    private static UUID key(String town,String part){
        return UUID.nameUUIDFromBytes(("marches:"+town+"/"+part).getBytes(StandardCharsets.UTF_8));
    }
    static VillageId id(String town){return new VillageId(key(town,"city"));}
    static BuildingId room(String town,String kind){return new BuildingId(key(town,"building/"+kind));}
    private static final List<String> KINDS=List.of("market","house","mill","granary","inn","warehouse","housing","workshop");
    private static final class Registry {
        static final Map<VillageId,Set<BuildingId>> rooms=new HashMap<>();
        static final Set<BuildingId> all=new HashSet<>();
        static {
            register(Delving.CITY);
            for(String town:SettlementAtlas.index().byId().keySet())register(town);
        }
        static void register(String town){
            if(rooms.containsKey(id(town)))return;
            Set<BuildingId> ids=new HashSet<>();
            for(var house:Residences.houses(town))ids.add(house.id());
            for(String kind:KINDS)ids.add(room(town,kind));
            if(FortSupply.CITY.equals(town))for(String kind:Hornburg.ROOMS)ids.add(room(town,kind));
            if(Edoras.CITY.equals(town))for(var kitchen:Edoras.KITCHENS)ids.add(room(town,kitchen.key()));
            if(WestRoad.town(town))for(String kind:WestMarkets.rooms(town))ids.add(room(town,kind));
            if(RiverTrade.port(town))for(String kind:RiverPorts.rooms(town))ids.add(room(town,kind));
            if(NorthTrade.city(town))for(String kind:NorthMarkets.rooms(town))ids.add(room(town,kind));
            if(Delving.CITY.equals(town))for(String kind:DeepHalls.ROOMS)ids.add(room(town,kind));
            if(Edoras.CITY.equals(town))ids.addAll(CityCourts.EDORAS.buildings);
            rooms.put(id(town),ids);
            all.addAll(ids);
        }
    }
    static void include(String town,BuildingId building){
        Registry.rooms.get(id(town)).add(building);
        Registry.all.add(building);
    }
    static void include(String town){Registry.register(town);}
    public static boolean managed(VillageId id){return MinasCity.ID.equals(id)||Registry.rooms.containsKey(id);}
    public static boolean bound(BuildingId id){return MinasCity.fixed(id)||Registry.all.contains(id);}
    public static boolean belongs(VillageId id,BuildingId building){
        return (MinasCity.ID.equals(id)&&MinasCity.fixed(building))||Registry.rooms.getOrDefault(id,Set.of()).contains(building);
    }
    private static BlockPos pos(Place p){return new BlockPos(p.x(),p.y(),p.z());}
    // Catch events away from players, including the opening of the Blue Mountains mine.
    static void reconcile(ServerLevel level,Marches.Ledger data){
        var manager=VillageSavedData.get(level).getVillageManager();
        for(var t:data.realm.towns.values()){
            if(t.external)continue;
            if(!t.regional&&!SettlementAtlas.index().byId().containsKey(t.id)){
                t.regional=true;include(t.id);data.setDirty();
            }
            var v=manager.getVillage(id(t.id));
            if(v!=null&&v.getVillagerRecords().size()==t.residents.size()+Hornburg.count(t)+RiverPorts.count(t)&&
                    (t.linked||t.meeting==null&&!t.id.equals(MinasBakery.CITY)))continue;
            if(t.id.equals(MinasBakery.CITY))MinasCity.register(level,t);
            else sync(level,t);
        }
    }
    static void sync(ServerLevel level,Town t){
        if(t.external||t.id.equals(MinasBakery.CITY)||!Registry.rooms.containsKey(id(t.id)))return;
        var data=VillageSavedData.get(level);
        var manager=data.getVillageManager();
        var village=manager.getVillage(id(t.id));
        boolean fresh=village==null;
        // The atlas anchor never requires a terrain query. Resolve the market on first visit.
        var route=Moria.of(t.id);
        boolean keep=t.id.equals("helms_deep");
        BlockPos center=t.meeting!=null?pos(t.meeting):route!=null?route.market():
            new BlockPos(keep?SettlementAtlas.HORNBURG_X:t.x,level.getSeaLevel(),keep?SettlementAtlas.HORNBURG_Z:t.z);
        if(fresh)village=new Village(id(t.id),ResourceLocation.parse("marches:"+t.culture),
            ResourceLocation.parse("marches:"+t.culture+"/"+t.id),center);
        if(!fresh&&!village.getCenter().equals(center))((Anchor)village).marchesCenter(center);
        village.setVillageName(t.name);
        var market=room(t.id,"market");
        var points=new ArrayList<SpecialPoint>();
        points.add(point(SpecialPoint.SELLING_POS,center));
        points.add(point(SpecialPoint.PATH_START_POS,center));
        MinasCity.bindRoom(village,market,t.id+"/market",center,points);
        districts(village,t,market,null);
        if(WestRoad.town(t.id))WestMarkets.bind(village,t.id);
        if(RiverTrade.port(t.id))RiverPorts.bind(village,t.id);
        if(NorthTrade.city(t.id))NorthMarkets.bind(village,t.id);
        if(Delving.CITY.equals(t.id))DeepHalls.bind(village);
        if(FortSupply.CITY.equals(t.id))Hornburg.bind(village);
        if(Edoras.CITY.equals(t.id))Edoras.bind(village);
        if(fresh)manager.addVillage(village);
        village.markDirty();data.setDirty();t.linked=t.meeting!=null;
    }
    static BuildingInstance warehouse(Village village,Town town){
        return village==null?null:village.getBuilding(room(town.id,"warehouse"));
    }
    static void districts(Village village,Town t,BuildingId market,BlockPos defaultHome){
        Residences.bind(village,t);
        if(t.warehouseY!=Integer.MIN_VALUE){
            var chest=new BlockPos(t.warehouseX,t.warehouseY,t.warehouseZ);
            MinasCity.bindRoom(village,room(t.id,"warehouse"),t.id+"/warehouse",chest,List.of(point(SpecialPoint.CHEST,chest)));
        }
        if(t.inn!=null)MinasCity.bindRoom(village,room(t.id,"inn"),t.id+"/inn",
            pos(t.innDoor==null?t.inn:t.innDoor),List.of(point(SpecialPoint.SELLING_POS,pos(t.inn))));
        var beds=new LinkedHashSet<BlockPos>();
        var benches=new LinkedHashSet<BlockPos>();
        BlockPos door=defaultHome;
        for(var v:t.residents){
            if(Delving.CITY.equals(t.id)||CityCourts.assigned(t,v))continue;
            if(v.lodging!=null&&v.homeX==0&&!Residences.indexed(t,v.lodging.rest())){
                beds.add(pos(v.lodging.rest()));
                if(door==null)door=pos(v.lodging.entrance());
            }
            if(v.workplace!=null&&v.employer.isEmpty()&&!t.completedSites.containsValue(v.workplace)
                    &&!(t.id.equals(MinasBakery.CITY)&&MinasBakery.STATION.equals(pos(v.workplace))))
                benches.add(pos(v.workplace));
        }
        if(beds.isEmpty()&&defaultHome!=null)beds.add(defaultHome);
        if(door!=null&&defaultHome==null)MinasCity.bindRoom(village,room(t.id,"housing"),t.id+"/housing",door,
            beds.stream().map(p->point(SpecialPoint.SLEEPING_POS,p)).toList());
        if(!benches.isEmpty())MinasCity.bindRoom(village,room(t.id,"workshop"),t.id+"/workshop",benches.getFirst(),
            benches.stream().map(p->point(SpecialPoint.CRAFTING_POS,p)).toList());
        for(var entry:t.completedSites.entrySet()){
            String kind=entry.getKey().name().toLowerCase(Locale.ROOT);
            BlockPos station=pos(entry.getValue());
            var use=entry.getKey()==BuildingUse.HOUSE?SpecialPoint.SLEEPING_POS:SpecialPoint.CRAFTING_POS;
            var sites=new ArrayList<SpecialPoint>();
            if(entry.getKey()==BuildingUse.HOUSE)for(var v:t.residents)
                if(v.homeX!=0&&v.lodging!=null)sites.add(point(use,pos(v.lodging.rest())));
            if(sites.isEmpty())sites.add(point(use,station));
            MinasCity.bindRoom(village,room(t.id,kind),t.id+"/"+kind,station,sites);
        }
        Set<UUID> current=new HashSet<>();
        for(var person:t.residents){
            var uuid=Scenery.residentId(t.id,"mar_local_"+person.id);
            current.add(uuid);
            var home=person.homeX!=0&&t.completedSites.containsKey(BuildingUse.HOUSE)?room(t.id,"house"):
                door!=null&&(person.lodging!=null||defaultHome!=null)?room(t.id,"housing"):market;
            if(person.homeX==0)home=Residences.home(t,person,home);
            if(defaultHome!=null&&MinasHomes.home(person)!=null)home=room(t.id,MinasHomes.home(person).key());
            if(CityCourts.assigned(t,person))
                home=room(t.id,CityCourts.of(t.id).sites.get(person.id).key()+"_home");
            if(Delving.CITY.equals(t.id)&&person.id.startsWith("kd_"))home=room(t.id,DeepHalls.home(person.home));
            var type=ResourceLocation.parse("marches:"+person.job);
            var record=village.getVillagerRecord(uuid);
            if(record==null)village.addVillager(uuid,type,home);
            else {
                if(!type.equals(record.getVillagerTypeId()))record.setVillagerTypeId(type);
                if(!home.equals(record.getHomeBuilding()))record.setHomeBuilding(home);
            }
        }
        Hornburg.roster(village,t,current);
        RiverPorts.roster(village,t,current);
        for(var uuid:List.copyOf(village.getVillagerRecords().keySet()))
            if(!current.contains(uuid))village.removeVillagerRecord(uuid);
    }
    static String audit(ServerLevel level,Realm realm){
        var manager=VillageSavedData.get(level).getVillageManager();
        int total=0,registered=0,resolved=0,buildings=0,stores=0,errors=0,regional=0;
        for(var t:realm.towns.values()){
            if(t.external)continue;
            total++;
            if(t.regional)regional++;
            var v=manager.getVillage(id(t.id));
            if(v==null){errors++;continue;}
            registered++;
            if(t.linked)resolved++;
            buildings+=v.getBuildings().size();
            if(!v.getCultureId().equals(ResourceLocation.parse("marches:"+t.culture))||v.getTownhall()==null
                    ||v.getVillagerRecords().size()!=t.residents.size()+Hornburg.count(t)+RiverPorts.count(t))errors++;
            if(t.warehouseY!=Integer.MIN_VALUE){
                var b=warehouse(v,t);
                if(b!=null&&b.getInventory()!=null&&b.getInventory().getChestPositions()
                        .contains(new BlockPos(t.warehouseX,t.warehouseY,t.warehouseZ)))stores++;
                else errors++;
            }
        }
        return "Millénaire · поселения "+registered+"/"+total+" · региональные "+regional+
            " · уточнено на месте "+resolved+" · здания "+buildings+" · склады "+stores+" · расхождения "+errors;
    }
}
