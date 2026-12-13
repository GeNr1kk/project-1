package ru.middleearth.marches;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;
import org.millenaire.building.*;
import org.millenaire.village.*;

/** Adapter for pre-built rooms. Only the city ledger owns trade, payroll and council decisions. */
public final class MinasCity {
    public static final VillageId ID=new VillageId(uuid("city"));
    public static final BlockPos GATE=MinasBakery.GATE;
    private static final BlockPos HALL=new BlockPos(78016,153,66240);
    private static final BlockPos HOME=new BlockPos(78007,195,66124);
    private static final BuildingId BAKERY=building("bakery");
    private static final BuildingId HOUSING=building("housing");
    private static final BuildingId COUNCIL=building("council");
    private static final BuildingId DEPOT=building("gate");

    private static UUID uuid(String part) {
        return UUID.nameUUIDFromBytes(("marches:minas_tirith/"+part).getBytes(StandardCharsets.UTF_8));
    }
    static BuildingId building(String part) {return new BuildingId(uuid("building/"+part));}
    private static final java.util.Set<BuildingId> HOMES=java.util.Set.of(building("gate_homes"),building("north_homes"),
        building("south_homes"),building("artisan_homes"));
    public static boolean fixed(BuildingId id) {
        return COUNCIL.equals(id) || DEPOT.equals(id) || BAKERY.equals(id) || HOUSING.equals(id) || HOMES.contains(id) || MinasDistricts.fixed(id) || CityCourts.MINAS.buildings.contains(id);
    }
    static SpecialPoint point(String type,BlockPos pos) {return new SpecialPoint(type,"","",pos);}
    private static void bind(Village city,BuildingId id,String name,BlockPos pos,List<SpecialPoint> points) {
        bindRoom(city,id,"minas_tirith/"+name,pos,points);
    }
    static void bindRoom(Village city,BuildingId id,String path,BlockPos pos,List<SpecialPoint> points) {
        BuildingInstance room=city.getBuilding(id);
        if(room==null) {
            room=new BuildingInstance(id,ResourceLocation.parse("marches:"+path),pos,Rotation.NONE,BuildingInstance.Status.COMPLETE);
            city.addBuilding(room);
        }
        if(!room.getOrigin().equals(pos))room.setOrigin(pos);
        room.setUpgradesAllowed(false);
        ((HistoricalRoom)room).marchesBind(points);
        room.initInventory();
    }
    static void register(ServerLevel level,Realm.Town town) {
        var data=VillageSavedData.get(level);
        var manager=data.getVillageManager();
        Village city=manager.getVillage(ID);
        boolean fresh=city==null;
        if(fresh) city=new Village(ID,ResourceLocation.parse("marches:gondor"),ResourceLocation.parse("marches:gondor/minas_tirith"),HALL);
        city.setVillageName(town.name);
        bind(city,COUNCIL,"council",HALL,List.of(point(SpecialPoint.SELLING_POS,HALL)));
        bind(city,DEPOT,"gate",GATE,List.of(point(SpecialPoint.PATH_START_POS,GATE)));
        bind(city,BAKERY,"bakery",MinasBakery.STATION,List.of(point(SpecialPoint.CHEST,MinasBakery.PANTRY),
                point(SpecialPoint.FURNACE,MinasBakery.OVEN),point(SpecialPoint.CRAFTING_POS,MinasBakery.STATION)));
        MinasDistricts.bind(city);
        CityCourts.MINAS.bind(city);
        AtlasVillages.districts(city,town,COUNCIL,HOME);
        town.linked=true;
        if(fresh) manager.addVillage(city);
        city.markDirty();
        data.setDirty();
    }
    static BuildingInventory pantry(ServerLevel level) {
        Village v=VillageSavedData.get(level).getVillageManager().getVillage(ID);
        BuildingInstance b=v==null?null:v.getBuilding(BAKERY);
        return b==null?null:b.getInventory();
    }
}
