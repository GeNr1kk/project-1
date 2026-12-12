package ru.middleearth.marches;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.millenaire.village.Village;
import org.millenaire.village.VillageSavedData;
import org.millenaire.building.BuildingInventory;
import static ru.middleearth.marches.Realm.*;

/** Loaded only when Millénaire is present. Stock moves across the two ledgers once per settlement hour. */
final class MillenaireTrade {
    static void discover(ServerPlayer p,Marches.Ledger d) {
        Village v=VillageSavedData.get(p.serverLevel()).getVillageManager().findNearestVillageExcludingLoneBuildings(p.blockPosition(),96);
        if(v!=null && !AtlasVillages.managed(v.getId()) && v.getTownhall()!=null) register(v,d);
    }
    private static void register(Village v,Marches.Ledger d) {
        Realm r=d.realm;
        BlockPos center=v.getCenter();
        String key="mill_"+center.getX()+"_"+center.getZ();
        if(r.towns.containsKey(key)) return;
        Town nearest=r.nearest(center.getX(),center.getZ());
        Town t=new Town(key,"Деревня "+v.getCultureId().getPath()+" у "+center.getX()+", "+center.getZ(),nearest.culture,center.getX(),center.getZ(),false);
        t.goods.clear(); t.external=true; t.guards=2; r.towns.put(key,t);
        r.report("К торговому пути присоединилась "+t.name+"."); d.setDirty();
    }
    static void found(ServerPlayer p,Marches.Ledger data) {
        var level=p.serverLevel();
        var manager=VillageSavedData.get(level).getVillageManager();
        require(manager.findNearestVillageExcludingLoneBuildings(p.blockPosition(),256)==null,"Рядом уже есть деревня Millénaire.");
        var type=org.millenaire.culture.ModCultures.getVillageType(ResourceLocation.parse("millenaire:norman/controlled"));
        require(type!=null,"Не загружен план деревни Millénaire.");
        var error=org.millenaire.world.VillageSpawner.spawnVillage(level,p.blockPosition(),type,0,null,null,p);
        if(error!=null) throw new IllegalArgumentException(error.getString());
        var village=manager.findNearestVillageExcludingLoneBuildings(p.blockPosition(),128);
        require(village!=null && village.isControlledBy(p.getUUID()),"Не удалось подтвердить владельца деревни.");
        register(village,data);
        var center=village.getCenter();
        data.realm.citizen(p.getStringUUID()).founded="mill_"+center.getX()+"_"+center.getZ();
        data.setDirty();
    }
    static void localWarehouse(ServerLevel level,Town town,int hour) {
        BlockPos pos=new BlockPos(town.warehouseX,town.warehouseY,town.warehouseZ);
        if(!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity)) return;
        var village=town.linked?VillageSavedData.get(level).getVillageManager().getVillage(AtlasVillages.id(town.id)):null;
        var hall=village==null?null:village.getTownhall();
        var inventory=hall==null?null:hall.getInventory();
        balance(level,town,inventory==null?new BuildingInventory(List.of(pos)):inventory);
        if(village!=null)village.markDirty();
        town.lastExchange=hour;
    }
    static void exchange(ServerLevel level,Realm r,Town t) {
        if(!level.hasChunk(t.x>>4,t.z>>4) || t.lastExchange>=r.hour) return;
        Village v=VillageSavedData.get(level).getVillageManager().findNearestVillageExcludingLoneBuildings(new BlockPos(t.x,level.getSeaLevel(),t.z),128);
        if(v==null || v.getCenter().getX()!=t.x || v.getCenter().getZ()!=t.z || v.getTownhall()==null) return;
        BuildingInventory inventory=v.getTownhall().getInventory(); if(inventory==null) return;
        balance(level,t,inventory);
        t.lastExchange=r.hour; v.markDirty();
    }
    static void balance(ServerLevel level,Town t,BuildingInventory inventory) {
        for(Good g:List.of(Good.GRAIN,Good.BREAD,Good.STONE,Good.WOOD,Good.WOOL,Good.ORE,Good.FLOUR,Good.TOOLS)) {
            var item=Marches.item(g.item); int held=inventory.getCount(level,item);
            int forBuilding=0;
            if(t.villageProject!=null && t.villageProject.wood==0) {
                forBuilding=switch(g) {case WOOD -> 12; case STONE -> 8; case BREAD -> 4; default -> 0;};
            }
            if(t.get(g)<forBuilding && held>0) {
                int drawn=inventory.remove(level,item,Math.min(held,forBuilding-t.get(g)));
                t.add(g,drawn);
                held-=drawn;
            }
            int surplus=t.get(g)-forBuilding;
            // Only couriers stock the new lines. Keep enough on the market for the next shift.
            if(g==Good.FLOUR||g==Good.TOOLS){
                if(!t.external&&held>0&&t.get(g)<8)t.add(g,inventory.remove(level,item,Math.min(held,8-t.get(g))));
                continue;
            }
            if(held<16 && surplus>0) t.add(g,-inventory.add(level,item,Math.min(surplus,16-held)));
            if(held>24 && t.get(g)<32) t.add(g,inventory.remove(level,item,Math.min(held-24,32-t.get(g))));
        }
    }
}


