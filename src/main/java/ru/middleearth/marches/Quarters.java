package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Restoration.*;
import static ru.middleearth.marches.Workplaces.*;

/** Static additions to the restored atlas. Never rebuild a completed interior. */
final class Quarters {
    record Fit(String town,BlockPos key,String style,BlockPos door,boolean repaired,
               Map<BlockPos,BlockState> blocks,BlockPos station){}
    static final Map<BlockPos,Fit> plans=new LinkedHashMap<>();
    static final Map<Long,List<Fit>> chunks=new HashMap<>();
    static {
        for(String line:file("quarters")){
            var a=line.split(" ");
            var changes=new LinkedHashMap<BlockPos,BlockState>();
            BlockPos station=null;
            for(int i=5;i<a.length;i++){
                String[] pair=a[i].split("=");
                BlockPos p=read(pair[0]);
                String[] spec=pair[1].split("/");
                var state=block("minecraft:"+spec[0]).defaultBlockState();
                if(spec.length==2)state=state.setValue(StairBlock.FACING,Direction.byName(spec[1]));
                if(changes.put(p,state)!=null)throw new IllegalStateException(line);
                if(spec[0].equals(a[2]))station=p;
            }
            var fit=new Fit(a[0],read(a[1]),a[2],read(a[3]),a[4].equals("1"),changes,station);
            if(plans.put(fit.key,fit)!=null)throw new IllegalStateException(line);
            chunks.computeIfAbsent(ChunkPos.asLong(fit.key),k->new ArrayList<>()).add(fit);
        }
    }
    static boolean apply(ServerLevel l,Marches.Ledger data,Fit f){
        var t=data.realm.towns.get(f.town);
        long id=f.key.asLong();
        if(t==null||t.external||!t.fixedCity||t.interiors.contains(id)||f.repaired&&!t.restored.contains(id))return false;
        if(!loaded(l,f.key)||!loaded(l,f.door)||!safe(l,f.door)||protectedAt(l,data.realm,f.door)
                ||protectedAt(l,data.realm,f.key))return false;
        for(var p:f.blocks.keySet()){
            if(!loaded(l,p)||!l.getBlockState(p).isAir()||protectedAt(l,data.realm,p))return false;
            if(!l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,new AABB(p)).isEmpty())return false;
        }
        for(var v:t.residents){
            if(v.workplace!=null&&f.blocks.containsKey(pos(v.workplace)))return false;
            if(v.lodging!=null&&f.blocks.containsKey(pos(v.lodging.entrance())))return false;
        }
        var old=new LinkedHashMap<BlockPos,BlockState>();
        for(var e:f.blocks.entrySet()){
            var p=e.getKey();
            old.put(p,l.getBlockState(p));
            if(!l.setBlock(p,e.getValue(),2|16|32)){
                old.forEach((q,state)->l.setBlock(q,state,2|16|32));
                return false;
            }
        }
        t.interiors.add(id);
        data.setDirty();
        return true;
    }
    static void visit(ServerLevel l,Marches.Ledger data,Set<Long> nearby){
        int budget=12;
        for(long k:nearby)for(Fit f:chunks.getOrDefault(k,List.of()))
            if(apply(l,data,f)&&(--budget==0||f.blocks.size()>60))return;
    }
    static String trade(Fit f){
        return switch(f.style){
            case "smithing_table" -> "smith";
            case "stonecutter" -> "builder";
            case "smoker" -> "cook";
            default -> null;
        };
    }
}
