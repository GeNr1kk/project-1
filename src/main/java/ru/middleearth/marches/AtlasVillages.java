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
    private static UUID key(String town,String part){
        return UUID.nameUUIDFromBytes(("marches:"+town+"/"+part).getBytes(StandardCharsets.UTF_8));
    }
    static VillageId id(String town){return new VillageId(key(town,"city"));}
    private static BuildingId room(String town,String kind){return new BuildingId(key(town,"building/"+kind));}
    // Only IDs derived from the bundled atlas are managed, never third-party villages.
    private static final class Registry {
        static final Map<VillageId,Set<BuildingId>> rooms=new HashMap<>();
        static final Set<BuildingId> all=new HashSet<>();
        static {
            for(String town:SettlementAtlas.index().byId().keySet()){
                if(town.equals(MinasBakery.CITY))continue;
                Set<BuildingId> ids=new HashSet<>();
                for(String kind:List.of("market","house","mill","granary"))ids.add(room(town,kind));
                rooms.put(id(town),ids);
                all.addAll(ids);
            }
        }
    }
    static void include(String town){
        if(Registry.rooms.containsKey(id(town)))return;
        Set<BuildingId> ids=new HashSet<>();
        for(String kind:List.of("market","house","mill","granary"))ids.add(room(town,kind));
        Registry.rooms.put(id(town),ids);Registry.all.addAll(ids);
    }
    public static boolean managed(VillageId id){return MinasCity.ID.equals(id)||Registry.rooms.containsKey(id);}
    public static boolean bound(BuildingId id){return MinasCity.fixed(id)||Registry.all.contains(id);}
    public static boolean belongs(VillageId id,BuildingId building){
        return MinasCity.ID.equals(id)?MinasCity.fixed(building):Registry.rooms.getOrDefault(id,Set.of()).contains(building);
    }
    private static BlockPos pos(Place p){return new BlockPos(p.x(),p.y(),p.z());}
    static void sync(ServerLevel level,Town t){
        if(t.external||t.meeting==null||t.id.equals(MinasBakery.CITY)||!Registry.rooms.containsKey(id(t.id)))return;
        var data=VillageSavedData.get(level);
        var manager=data.getVillageManager();
        var village=manager.getVillage(id(t.id));
        boolean fresh=village==null;
        BlockPos center=pos(t.meeting);
        if(fresh)village=new Village(id(t.id),ResourceLocation.parse("marches:"+t.culture),
            ResourceLocation.parse("marches:"+t.culture+"/"+t.id),center);
        village.setVillageName(t.name);
        var market=room(t.id,"market");
        var points=new ArrayList<SpecialPoint>();
        points.add(point(SpecialPoint.SELLING_POS,center));
        points.add(point(SpecialPoint.PATH_START_POS,center));
        if(t.warehouseY!=Integer.MIN_VALUE)
            points.add(point(SpecialPoint.CHEST,new BlockPos(t.warehouseX,t.warehouseY,t.warehouseZ)));
        for(var worker:t.residents)if(worker.workplace!=null&&worker.employer.isEmpty())
            points.add(point(SpecialPoint.CRAFTING_POS,pos(worker.workplace)));
        if(t.inn!=null)points.add(point(SpecialPoint.SELLING_POS,pos(t.inn)));
        for(var v:t.residents)if(v.lodging!=null&&v.homeX==0)
            points.add(point(SpecialPoint.SLEEPING_POS,pos(v.lodging.rest())));
        MinasCity.bindRoom(village,market,t.id+"/market",center,points);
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
        for(var person:t.residents){
            var uuid=Scenery.residentId(t.id,"mar_local_"+person.id);
            var home=person.homeX!=0&&t.completedSites.containsKey(BuildingUse.HOUSE)?room(t.id,"house"):market;
            var type=ResourceLocation.parse("marches:"+person.job);
            var record=village.getVillagerRecord(uuid);
            if(record==null)village.addVillager(uuid,type,home);
            else if(!type.equals(record.getVillagerTypeId()))record.setVillagerTypeId(type);
        }
        if(fresh)manager.addVillage(village);
        village.markDirty();data.setDirty();t.linked=true;
    }
}
