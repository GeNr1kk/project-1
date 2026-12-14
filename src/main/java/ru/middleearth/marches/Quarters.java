package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Restoration.*;
import static ru.middleearth.marches.Workplaces.*;

/** Static additions to the restored atlas. Never rebuild a completed interior. */
final class Quarters {
    record Fit(String town,BlockPos key,String style,BlockPos door,boolean repaired,
               Map<BlockPos,BlockState> blocks,BlockPos station,BlockPos bed){
        boolean cityRoom(){return style.startsWith("city_");}
        boolean terrace(){return style.startsWith("terrace_");}
    }
    static BlockState parse(String[] spec){
        var state=block("minecraft:"+spec[0]).defaultBlockState();
        if(spec.length==2)state=state.setValue(StairBlock.FACING,Direction.byName(spec[1]));
        if(state.getBlock() instanceof BedBlock){
            var part=BedPart.valueOf(spec[2].toUpperCase(Locale.ROOT));
            state=state.setValue(BedBlock.FACING,Direction.byName(spec[1])).setValue(BedBlock.PART,part);
        }
        if(state.getBlock() instanceof DoorBlock)
            state=state.setValue(DoorBlock.FACING,Direction.byName(spec[1]))
                .setValue(DoorBlock.HALF,DoubleBlockHalf.valueOf(spec[2].toUpperCase(Locale.ROOT)));
        return state;
    }
    private static final Map<String,Integer> addedRooms=new HashMap<>();
    static int capacity(String town){
        int limit=town.equals(MinasBakery.CITY)?240:120;
        return 40+Math.min(limit,addedRooms.getOrDefault(town,0))+(town.equals(MinasBakery.CITY)?Apartments.beds:0);
    }
    static final Map<BlockPos,Fit> plans=new LinkedHashMap<>();
    static final Map<Long,List<Fit>> chunks=new HashMap<>();
    static {
        for(String line:file("quarters")){
            var a=line.split(" ");
            var changes=new LinkedHashMap<BlockPos,BlockState>();
            BlockPos station=null,bed=null;
            for(int i=5;i<a.length;i++){
                String[] pair=a[i].split("=");
                BlockPos p=read(pair[0]);
                String[] spec=pair[1].split("/");
                var state=parse(spec);
                if(state.getBlock() instanceof BedBlock&&state.getValue(BedBlock.PART)==BedPart.HEAD)bed=p;
                if(changes.put(p,state)!=null)throw new IllegalStateException(line);
                if(("city_"+spec[0]).equals(a[2])||spec[0].equals(a[2])||("terrace_"+spec[0]).equals(a[2]))station=p;
            }
            var fit=new Fit(a[0],read(a[1]),a[2],read(a[3]),a[4].equals("1"),changes,station,bed);
            if(plans.put(fit.key,fit)!=null)throw new IllegalStateException(line);
            if(fit.cityRoom()){
                if(station==null||trade(fit)==null)throw new IllegalStateException(line);
                addedRooms.merge(fit.town,1,Integer::sum);
            }
            chunks.computeIfAbsent(ChunkPos.asLong(fit.key),k->new ArrayList<>()).add(fit);
        }
    }
    static boolean apply(ServerLevel l,Marches.Ledger data,Fit f){
        return apply(l,data,f,false);
    }
    static boolean apply(ServerLevel l,Marches.Ledger data,Fit f,boolean upgrade){
        var t=data.realm.towns.get(f.town);
        long id=f.key.asLong();
        if(t==null)return false;
        var completed=f.style.equals("citadel")?t.citadel:upgrade?t.apartments:t.interiors;
        if(t.external||!t.fixedCity||completed.contains(id)||f.repaired&&!t.restored.contains(id))return false;
        if(!loaded(l,f.key)||!loaded(l,f.door)||!safe(l,f.door)||protectedAt(l,data.realm,f.door)
                ||Households.reserved(l,data.realm,f.key))return false;
        // A surveyed furnace identifies the room. It is never a placement
        // target. Keep the ordinary block-entity guard for every actual edit.
        if(protectedAt(l,data.realm,f.key)&&!(f.cityRoom()&&f.bed!=null
                &&l.getBlockState(f.key).is(Blocks.FURNACE)&&!f.blocks.containsKey(f.key)))return false;
        for(var p:f.blocks.keySet()){
            if(!loaded(l,p)||protectedAt(l,data.realm,p))return false;
            var before=l.getBlockState(p);
            var after=f.blocks.get(p);
            if(after.is(Blocks.OAK_DOOR)&&f.terrace()){
                // Only align the mismatched upper leaf. Preserve open state and hinge below.
                var lower=l.getBlockState(p.below());
                if(!before.is(Blocks.OAK_DOOR)||!lower.is(Blocks.OAK_DOOR)
                        ||before.getValue(DoorBlock.HALF)!=DoubleBlockHalf.UPPER
                        ||lower.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER
                        ||lower.getValue(DoorBlock.FACING)!=after.getValue(DoorBlock.FACING)
                        ||before.getValue(DoorBlock.POWERED)||lower.getValue(DoorBlock.POWERED)
                        ||protectedAt(l,data.realm,p.below()))return false;
            }else if(after.getBlock() instanceof DoorBlock){
                if(!before.is(Blocks.DARK_OAK_FENCE_GATE)||before.getValue(FenceGateBlock.POWERED)
                        ||before.getValue(FenceGateBlock.OPEN))return false;
                if(after.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER&&!after.canSurvive(l,p))return false;
            }else if(!before.isAir())return false;
            if(upgrade&&p.getY()==f.key.getY()&&!safe(l,p))return false;
            if((f.terrace()||f.cityRoom())&&(p.equals(f.station)||after.is(Blocks.BARREL)||after.is(Blocks.BOOKSHELF))
                    &&!safe(l,p))return false;
            // Indoor plants require the planned cabinet underneath, checked again after placement.
            boolean shelfPlant=after.getBlock() instanceof FlowerPotBlock&&f.blocks.containsKey(p.below());
            if(!upgrade&&f.bed!=null&&!shelfPlant&&!(after.getBlock() instanceof DoorBlock)&&!after.is(Blocks.LANTERN)
                    &&!safe(l,p))return false;
            if(!l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,new AABB(p)).isEmpty())return false;
        }
        for(var v:t.residents){
            if(v.workplace!=null&&f.blocks.containsKey(pos(v.workplace)))return false;
            if(v.lodging!=null&&f.blocks.containsKey(pos(v.lodging.entrance())))return false;
        }
        var old=new LinkedHashMap<BlockPos,BlockState>();
        for(var e:f.blocks.entrySet()){
            var p=e.getKey();
            var target=e.getValue();
            if(target.is(Blocks.OAK_DOOR)&&f.terrace()){
                target=l.getBlockState(p.below()).setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER);
                if(l.getBlockState(p).equals(target))continue;
            }
            old.put(p,l.getBlockState(p));
            if(!l.setBlock(p,target,2|16|32)){
                old.forEach((q,state)->l.setBlock(q,state,2|16|32));
                return false;
            }
        }
        if((upgrade||f.terrace()||f.cityRoom())&&f.blocks.keySet().stream().anyMatch(p->!l.getBlockState(p).canSurvive(l,p))){
            old.forEach((q,state)->l.setBlock(q,state,2|16|32));
            return false;
        }
        if(f.bed!=null){
            t.boundHouses=null;
            t.linked=false;
            t.nextSurvey=0;
        }
        completed.add(id);
        data.setDirty();
        return true;
    }
    static void visit(ServerLevel l,Marches.Ledger data,Set<Long> nearby){
        int budget=12;
        for(long k:nearby)for(Fit f:chunks.getOrDefault(k,List.of())){
            if(apply(l,data,f)&&(--budget==0||f.blocks.size()>60))return;
            var suite=Apartments.suites.get(f.key);
            if(suite!=null&&Apartments.install(l,data,suite)&&--budget==0)return;
            var room=Citadel.rooms.get(f.key);
            if(room!=null&&Citadel.visit(l,data,room)&&(--budget==0||room.fit().blocks().size()>60))return;
        }
    }
    static String trade(Fit f){
        return switch(f.cityRoom()||f.terrace()?f.style.substring(f.style.indexOf('_')+1):f.style){
            case "smithing_table" -> "smith";
            case "stonecutter" -> "builder";
            case "smoker" -> "cook";
            default -> null;
        };
    }
}
