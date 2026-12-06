package ru.middleearth.marches;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** One-time, bounded repairs for the static Halls snapshot, including existing worlds. */
final class HallsRepair extends SavedData {
    private record Patch(int x,int y,int z,int radius,Block expected) {}
    private static final Map<Long,List<Patch>> PLAN=loadPlan();
    private final Set<Long> done=new HashSet<>();
    private final Deque<Long> pending=new ArrayDeque<>();
    private int offset;

    private static Map<Long,List<Patch>> loadPlan(){
        Map<Long,List<Patch>> plan=new LinkedHashMap<>();
        try(var in=new BufferedReader(new InputStreamReader(Objects.requireNonNull(
                HallsRepair.class.getResourceAsStream("/marches/halls.tsv")), StandardCharsets.US_ASCII))){
            for(String line;(line=in.readLine())!=null;){
                String[] a=line.split(" ");
                int x=Integer.parseInt(a[0]),y=Integer.parseInt(a[1]),z=Integer.parseInt(a[2]);
                int r=a[3].contains(":")?0:Integer.parseInt(a[3]);
                Patch p=new Patch(x,y,z,r,r==0?BuiltInRegistries.BLOCK.get(ResourceLocation.parse(a[3])):Blocks.AIR);
                for(int i=(x-r)>>4;i<=(x+r)>>4;i++)for(int j=(z-r)>>4;j<=(z+r)>>4;j++)
                    plan.computeIfAbsent(ChunkPos.asLong(i,j),k->new ArrayList<>()).add(p);
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
        return plan;
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){
        tag.putLongArray("chunks",done.stream().mapToLong(Long::longValue).toArray());
        return tag;
    }
    private static HallsRepair read(CompoundTag tag,HolderLookup.Provider lookup){
        var data=new HallsRepair();
        for(long key:tag.getLongArray("chunks"))data.done.add(key);
        return data;
    }
    static void tick(ServerTickEvent.Post event){
        for(ServerLevel level:event.getServer().getAllLevels())if(StaticMap.middleEarth(level)){
            var data=level.getDataStorage().computeIfAbsent(new Factory<>(HallsRepair::new,HallsRepair::read),"marches_halls_1");
            data.update(level);
        }
    }
    private void update(ServerLevel level){
        var source=level.getChunkSource();
        if(pending.isEmpty()){
            if(level.getServer().getTickCount()%20!=0)return;
            for(long key:PLAN.keySet())if(!done.contains(key)&&source.getChunkNow(ChunkPos.getX(key),ChunkPos.getZ(key))!=null)
                pending.add(key);
        }
        if(pending.isEmpty())return;
        var leaf=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("lotr:green_oak_leaves")).defaultBlockState();
        if(!leaf.hasProperty(LeavesBlock.PERSISTENT))return;
        leaf=leaf.setValue(LeavesBlock.PERSISTENT,true);
        int budget=320;
        var pos=new BlockPos.MutableBlockPos();
        while(!pending.isEmpty()&&budget>0){
            long key=pending.peek();
            int cx=ChunkPos.getX(key),cz=ChunkPos.getZ(key);
            var chunk=source.getChunkNow(cx,cz);
            if(chunk==null){pending.remove();offset=0;continue;}
            var patches=PLAN.get(key);
            while(offset<patches.size()&&budget>0){
                var p=patches.get(offset++);
                if(p.radius==0){
                    pos.set(p.x,p.y,p.z);
                    if(chunk.getBlockState(pos).is(p.expected)&&level.setBlock(pos,Blocks.AIR.defaultBlockState(),2))budget--;
                    continue;
                }
                int r=p.radius;
                for(int x=Math.max(cx*16,p.x-r);x<=Math.min(cx*16+15,p.x+r);x++)
                    for(int z=Math.max(cz*16,p.z-r);z<=Math.min(cz*16+15,p.z+r);z++)
                        for(int y=p.y-1;y<=p.y+3;y++){
                            int dx=x-p.x,dz=z-p.z,dy=y-p.y-1;
                            if(dx*dx+dz*dz+dy*dy*4>r*r-Math.floorMod(x*31+y*17+z*13,4))continue;
                            pos.set(x,y,z);
                            if(chunk.getBlockState(pos).isAir()&&level.setBlock(pos,leaf,2))budget--;
                        }
            }
            if(offset==patches.size()){
                done.add(pending.remove());offset=0;setDirty();
            }
        }
    }
}
