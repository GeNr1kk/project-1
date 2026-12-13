package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import org.millenaire.village.Village;
import org.millenaire.building.SpecialPoint;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Workplaces.*;

final class MinasHomes {
    static void legacyActor(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
        if(!e.loadedFromDisk()||!(e.getLevel() instanceof ServerLevel l))return;
        var mob=e.getEntity();
        var tags=mob.getTags();
        if(tags.contains("marches_town_minas_tirith")&&tags.contains("marches_actor")
                &&tags.stream().anyMatch(k->k.startsWith("mar_local_"))&&l.getEntity(mob.getUUID())!=null)
            e.setCanceled(true);
    }
    static void releaseEmptyBed(ServerLevel l,Bed bed){
        var p=bed.rest;
        if(!l.hasChunkAt(p)||!l.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(p)))return;
        var state=l.getBlockState(p);
        if(!(state.getBlock() instanceof BedBlock)||!state.getValue(BedBlock.OCCUPIED))return;
        if(l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,new net.minecraft.world.phys.AABB(p).inflate(2),
                entity->entity.getSleepingPos().filter(p::equals).isPresent()).isEmpty())
            l.setBlock(p,state.setValue(BedBlock.OCCUPIED,false),3);
    }
    record Bed(BlockPos rest,BlockPos door){
        Bed(int x,int y,int z,int dx){this(new BlockPos(x,y,z),new BlockPos(x+dx,y,z+1));}
        boolean valid(ServerLevel l,Realm r){
            return l.hasChunkAt(rest)&&Households.head(l,rest)&&!Households.reserved(l,r,rest)
                &&safe(l,door)&&!Scenery.claimed(r,door,null);
        }
    }
    record House(String key,String title,List<Bed> beds){}
    static final House UPPER=new House("housing","Над пекарней",List.of(
        new Bed(78001,195,66123,1),new Bed(78005,195,66123,-1),new Bed(78007,195,66123,-1)));
    static final House GATE=new House("gate_homes","У ворот",List.of(
        new Bed(78267,78,66294,1),new Bed(78270,78,66294,-1),new Bed(78272,78,66294,-1)));
    static final House NORTH=new House("north_homes","Север",List.of(new Bed(78284,74,66088,-1)));
    static final House SOUTH=new House("south_homes","Юг",List.of(
        new Bed(78242,78,66307,-1),new Bed(78240,78,66307,-1),new Bed(78237,78,66307,1)));
    static final List<House> ALL=List.of(GATE,SOUTH,NORTH,UPPER);

    static House home(Resident v){
        if(v.lodging!=null&&v.lodging.bed())for(var h:ALL)for(var b:h.beds)
            if(b.rest.equals(pos(v.lodging.rest())))return h;
        return null;
    }
    static void bind(Village city){
        for(var h:ALL){
            var points=h.beds.stream().map(b->MinasCity.point(SpecialPoint.SLEEPING_POS,b.rest)).toList();
            MinasCity.bindRoom(city,MinasCity.building(h.key),"minas_tirith/"+h.key,h.beds.getFirst().rest,points);
        }
    }
    static void assign(ServerLevel l,Marches.Ledger d,Town t){
        for(var house:ALL)for(var b:house.beds)releaseEmptyBed(l,b);
        for(var site:CityCourts.MINAS.sites.values())releaseEmptyBed(l,site.bed());
        var used=new HashSet<BlockPos>();
        var families=new LinkedHashMap<String,List<Resident>>();
        boolean changed=false;
        for(var v:t.residents){
            if(CityCourts.MINAS.sites.containsKey(v.id))continue;
            if(v.lodging!=null&&v.lodging.bed()){
                var rest=pos(v.lodging.rest());
                var house=home(v);
                if(house!=null&&l.hasChunkAt(rest)&&house.beds.stream().noneMatch(b->b.rest.equals(rest)&&b.valid(l,d.realm))){
                    v.lodging=null;changed=true;
                }else used.add(rest);
            }
            families.computeIfAbsent(v.familyId==null||v.familyId.isBlank()?v.id:v.familyId,k->new ArrayList<>()).add(v);
        }
        for(var family:families.values()){
            var need=family.stream().filter(v->v.lodging==null||!v.lodging.bed()).toList();
            if(need.isEmpty())continue;
            var existing=family.stream().map(MinasHomes::home).filter(Objects::nonNull).findFirst();
            boolean baker=family.stream().anyMatch(v->v.job.equals("miller"));
            var options=existing.isPresent()?List.of(existing.get()):baker?List.of(UPPER):
                need.size()==1?List.of(NORTH,GATE,SOUTH):List.of(GATE,SOUTH);
            for(var house:options){
                var beds=house.beds.stream().filter(b->!used.contains(b.rest)&&b.valid(l,d.realm)
                    &&!l.getBlockState(b.rest).getValue(BedBlock.OCCUPIED)).toList();
                if(beds.size()<need.size())continue;
                for(int i=0;i<need.size();i++){
                    var b=beds.get(i);
                    need.get(i).lodging=new Lodging(place(b.door),place(b.rest),true);
                    used.add(b.rest);changed=true;
                }
                break;
            }
        }
        if(changed){MinasCity.register(l,t);d.setDirty();}
    }
}
