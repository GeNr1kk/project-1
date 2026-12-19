package ru.middleearth.marches;

import com.mojang.logging.LogUtils;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Optional per-server diagnostic trace. All counters are scoped to the server thread. */
final class LoadProfile {
    static final boolean ON=Boolean.getBoolean("marches.profile");
    static final int MARCHES=0,ECONOMY=1,SCENERY=2,ATLAS=3,HOUSING=4,MILL=5,RESIDENTS=6,DUTIES=7,ACTORS=8;
    private static final long[] spans=new long[9];
    private static BufferedWriter file;
    private static long epoch,start;
    private static boolean failed;
    private static int actors;

    static void register(){
        if(!ON)return;
        NeoForge.EVENT_BUS.addListener(LoadProfile::begin);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,LoadProfile::end);
        NeoForge.EVENT_BUS.addListener(LoadProfile::stop);
    }
    static long now(){return ON?System.nanoTime():0;}
    static void record(int id,long since){
        if(ON)spans[id]+=System.nanoTime()-since;
    }
    static void count(int size){if(ON)actors+=size;}
    private static void begin(ServerTickEvent.Pre event){
        if(failed)return;
        if(file==null){
            try{
                Path dir=Files.createDirectories(Path.of("logs","marches"));
                var path=Files.createTempFile(dir,"ticks-",".csv");
                file=Files.newBufferedWriter(path);
                file.write("tick,elapsed_ns,players,chunks,actors,prior_tick_ns,marches_ns,economy_ns,scenery_ns,atlas_ns,housing_ns,mill_ns,residents_ns,duties_ns,actors_ns,body_ns\n");
                LogUtils.getLogger().info("Marches tick profile {}",path);
                epoch=System.nanoTime();
            }catch(IOException ex){disable(ex);return;}
        }
        java.util.Arrays.fill(spans,0L);
        actors=0;
        start=System.nanoTime();
    }
    private static void end(ServerTickEvent.Post event){
        if(file==null)return;
        long finish=System.nanoTime();
        MinecraftServer s=event.getServer();
        int tick=s.getTickCount(),chunks=0;
        for(var level:s.getAllLevels())chunks+=level.getChunkSource().getLoadedChunksCount();
        long[] times=s.getTickTimesNanos();
        long prior=times[Math.floorMod(tick-1,times.length)];
        var line=new StringBuilder(160).append(tick).append(',').append(finish-epoch)
                .append(',').append(s.getPlayerCount()).append(',').append(chunks)
                .append(',').append(actors).append(',').append(prior);
        for(long value:spans)line.append(',').append(value);
        try{
            file.write(line.append(',').append(finish-start).append('\n').toString());
            if(tick%200==0)file.flush();
        }catch(IOException ex){disable(ex);}
    }
    private static void disable(IOException ex){
        failed=true;
        LogUtils.getLogger().warn("Marches profile disabled",ex);
        close();
    }
    private static void close(){
        if(file!=null)try{file.close();}catch(IOException ex){LogUtils.getLogger().warn("Profile close failed",ex);}
        file=null;
    }
    private static void stop(ServerStoppedEvent event){close();failed=false;}
}
