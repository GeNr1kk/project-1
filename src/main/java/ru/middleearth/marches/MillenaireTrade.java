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
    static Village local(ServerLevel level,Town town){
        for(var v:VillageSavedData.get(level).getVillageManager().getAllVillages()){
            var pos=v.getCenter();
            if(!v.isLoneBuilding()&&pos.getX()==town.x&&pos.getZ()==town.z)return v;
        }
        return null;
    }
    static void discoverAll(ServerLevel level,Marches.Ledger data){
        for(var v:VillageSavedData.get(level).getVillageManager().getAllVillages()){
            if(AtlasVillages.managed(v.getId())||v.isLoneBuilding()||v.getTownhall()==null)continue;
            register(level,v,data);
        }
    }
    private static void register(ServerLevel level,Village v,Marches.Ledger d) {
        Realm r=d.realm;
        BlockPos center=v.getCenter();
        String key="mill_"+center.getX()+"_"+center.getZ();
        Town t=r.towns.get(key);
        boolean loaded=level.hasChunkAt(center);
        if(t==null){
            String culture=Regions.at(level,center);
            String name=v.getVillageName();
            t=new Town(key,name==null||name.isBlank()?"Деревня "+center.getX()+" "+center.getZ():name,culture,center.getX(),center.getZ(),false);
            t.goods.clear();t.external=true;t.guards=2;r.towns.put(key,t);d.setDirty();
        }
        if(loaded){
            String local=Regions.at(level,center);
            if(!local.equals(t.culture)){Regions.assign(t,local);d.setDirty();}
        }
        var records=v.getVillagerRecords();
        if(t.visitors.removeIf(a->!records.containsKey(java.util.UUID.fromString(a.id))))d.setDirty();
        var known=new java.util.HashMap<String,Resident>();
        for(var person:t.visitors)known.put(person.id,person);
        int mouths=0;
        for(var rec:records.values()){
            String id=rec.getUuid().toString();
            var resident=known.get(id);
            if(resident==null){
                resident=new Resident(id,"","local",t.visitors.size());
                t.visitors.add(resident);d.setDirty();
            }
            boolean local=!rec.isKilled()&&!rec.isAwayRaiding()&&!rec.isRaidingVillage()
                &&!rec.isAwayHired()&&rec.getVisitorNbNights()==0;
            if(local)mouths++;
            boolean adult=local&&rec.getChildSize()<0;
            if(resident.councilAdult!=adult){resident.councilAdult=adult;d.setDirty();}
            String name=rec.getFirstName(),family=rec.getFamilyName();
            if(name!=null&&!name.isBlank()&&!resident.name.equals(name)){resident.name=name;d.setDirty();}
            if(resident.name.isEmpty())resident.name="Житель";
            if(family!=null&&!family.isBlank()&&!family.equals(resident.surname)){
                resident.familyId=key+"/"+family;resident.surname=family;d.setDirty();
            }else if(resident.familyId.isEmpty()){resident.familyId=id;resident.surname="Род неизвестен";}
        }
        if(t.estate.mouths!=mouths){t.estate.mouths=mouths;d.setDirty();}
        if(Society.seed(t))d.setDirty();
        int hour=Routine.clock(r.hour,level.getDayTime());
        if(loaded&&hour%24>=18&&t.socialDay<hour/24){
            var nearby=new java.util.ArrayList<Resident>();
            for(var resident:t.visitors){
                var entity=level.getEntity(java.util.UUID.fromString(resident.id));
                if(entity==null)continue;
                for(var other:nearby){
                    var friend=level.getEntity(java.util.UUID.fromString(other.id));
                    if(friend!=null&&friend.distanceToSqr(entity)<=36)Society.meet(resident,other,false);
                }
                nearby.add(resident);
            }
            if(!nearby.isEmpty()){t.socialDay=hour/24;d.setDirty();}
        }
    }
    static void found(ServerPlayer p,Marches.Ledger data) {
        var level=p.serverLevel();
        var manager=VillageSavedData.get(level).getVillageManager();
        var origin=p.blockPosition();
        require(level.getBlockState(origin.below()).isFaceSturdy(level,origin.below(),net.minecraft.core.Direction.UP)
                &&level.getFluidState(origin).isEmpty(),"Встаньте на твёрдую сухую землю.");
        for(var existing:manager.getAllVillages())if(!existing.isLoneBuilding()){
            var site=existing.getCenter();
            require(Math.hypot(site.getX()-origin.getX(),site.getZ()-origin.getZ())>=256,"Рядом уже есть деревня Millénaire.");
        }
        var type=org.millenaire.culture.ModCultures.getVillageType(ResourceLocation.parse("millenaire:norman/controlled"));
        require(type!=null,"Не загружен план деревни Millénaire.");
        var error=org.millenaire.world.VillageSpawner.spawnVillage(level,p.blockPosition(),type,0,null,null,p);
        if(error!=null) throw new IllegalArgumentException(error.getString());
        // The spawner chooses its own elevation and can relocate the player.
        var village=manager.getAllVillages().stream().filter(v->!v.isLoneBuilding()&&v.isControlledBy(p.getUUID()))
                .filter(v->Math.hypot(v.getCenter().getX()-origin.getX(),v.getCenter().getZ()-origin.getZ())<=128)
                .findFirst().orElseThrow(()->new IllegalArgumentException("Не удалось подтвердить владельца деревни."));
        register(level,village,data);
        var center=village.getCenter();
        String key="mill_"+center.getX()+"_"+center.getZ();
        data.realm.citizen(p.getStringUUID()).founded=key;
        data.realm.towns.get(key).settleUntil=level.getGameTime()+800;
        data.setDirty();
    }
    static void localWarehouse(ServerLevel level,Town town,int hour) {
        BlockPos pos=new BlockPos(town.warehouseX,town.warehouseY,town.warehouseZ);
        if(!level.hasChunkAt(pos) || !(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.ChestBlockEntity)) return;
        var village=town.linked?VillageSavedData.get(level).getVillageManager().getVillage(AtlasVillages.id(town.id)):null;
        var depot=AtlasVillages.warehouse(village,town);
        var inventory=depot==null?null:depot.getInventory();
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
            int reserve=forBuilding;
            if(t.external&&g==Good.BREAD&&!t.estate.built.isEmpty())reserve=Math.max(reserve,4);
            if(!t.external&&g==Good.BREAD)reserve=Math.max(reserve,t.residents.size());
            int surplus=t.get(g)-reserve;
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


