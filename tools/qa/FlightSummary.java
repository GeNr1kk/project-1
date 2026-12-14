import java.nio.file.Path;
import java.util.*;
import jdk.jfr.consumer.*;

/** Aggregate JFR locally. Never export stack traces, endpoints or command lines. */
public class FlightSummary {
    private static String category(RecordedStackTrace trace){
        if(trace==null)return "unknown";
        for(var frame:trace.getFrames()){
            var method=frame.getMethod();
            String type=method.getType().getName();
            String name=method.getName();
            if(type.startsWith("org.millenaire."))return "millenaire";
            if(type.startsWith("ru.middleearth.marches.")){
                if(type.endsWith(".WorldEconomy")||type.endsWith(".Realm"))return "economy";
                if(type.contains("Millenaire")||type.endsWith("AtlasVillages"))return "millenaire_bridge";
                if(type.endsWith(".Scenery")||type.contains("Workplaces")||type.contains("Households")
                        ||type.endsWith("Restoration"))return "residents";
                if(type.endsWith("LoadProfile"))return "tracing";
            }
            if(type.contains("RegionFile")||type.contains("ChunkStorage")||type.contains("DimensionDataStorage")
                    ||name.startsWith("save")&&type.startsWith("net.minecraft."))return "save_or_region_io";
            if(type.startsWith("io.netty.")||type.startsWith("net.minecraft.network."))return "network";
            if(type.startsWith("net.minecraft.world.entity."))return "entities";
            if(type.contains("ChunkMap")||type.contains("ChunkHolder")||type.contains("ServerChunkCache")
                    ||type.startsWith("net.minecraft.world.level.levelgen."))return "chunks";
        }
        return "other";
    }
    public static void main(String[] args)throws Exception{
        long from=Long.parseLong(args[1]),to=Long.parseLong(args[2]);
        var samples=new TreeMap<String,Integer>();
        var main=new TreeMap<String,Integer>();
        var duration=new TreeMap<String,Long>();
        var counts=new TreeMap<String,Integer>();
        long networkRead=0,networkWrite=0,heap=0,peakPause=0;
        try(var input=new RecordingFile(Path.of(args[0]))){
            while(input.hasMoreEvents()){
                var event=input.readEvent();
                long ms=event.getStartTime().toEpochMilli();
                if(ms<from||ms>=to)continue;
                String type=event.getEventType().getName();
                switch(type){
                    case "jdk.ExecutionSample" -> {
                        String group=category(event.getStackTrace());
                        samples.merge(group,1,Integer::sum);
                        RecordedThread thread=event.getThread("sampledThread");
                        if(thread!=null&&"Server thread".equals(thread.getJavaName()))main.merge(group,1,Integer::sum);
                    }
                    case "jdk.GCHeapSummary" -> {
                        if("After GC".equals(event.getString("when")))heap=Math.max(heap,event.getLong("heapUsed"));
                    }
                    case "jdk.GCPhasePause","jdk.FileRead","jdk.FileWrite","jdk.SocketRead","jdk.SocketWrite" -> {
                        counts.merge(type,1,Integer::sum);
                        duration.merge(type,event.getDuration().toNanos(),Long::sum);
                        if(type.equals("jdk.GCPhasePause"))peakPause=Math.max(peakPause,event.getDuration().toNanos());
                    }
                    case "minecraft.PacketSent" -> networkWrite+=event.getLong("bytes");
                    case "minecraft.PacketReceived" -> networkRead+=event.getLong("bytes");
                }
            }
        }
        System.out.println("All execution samples "+samples);
        System.out.println("Server thread samples "+main);
        System.out.println("Recorded events (thresholded) "+counts);
        System.out.println("Recorded event durations, ns "+duration);
        System.out.println("Peak GC pause, ns "+peakPause+" max heap after GC, bytes "+heap);
        System.out.println("Minecraft packet bytes (0 if events disabled) in "+networkRead+" out "+networkWrite);
    }
}
