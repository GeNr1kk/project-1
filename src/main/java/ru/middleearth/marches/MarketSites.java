package ru.middleearth.marches;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Workplaces.*;

/** Market and outdoor work positions surveyed on the shipped map. No tickets or chunk loads. */
final class MarketSites {
    private static final Map<String,List<Place>> sites=load();
    private static Map<String,List<Place>> load(){
        Map<String,List<Place>> rows=new HashMap<>();
        try(var in=MarketSites.class.getResourceAsStream("/marches/markets.tsv");
            var reader=new BufferedReader(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8))){
            for(var line:reader.lines().toList()){
                if(line.isBlank()||line.startsWith("#"))continue;
                var a=line.split(" ");
                List<Place> points=new ArrayList<>();
                for(int i=1;i<a.length;i+=3)points.add(new Place(Integer.parseInt(a[i]),Integer.parseInt(a[i+1]),Integer.parseInt(a[i+2])));
                if(points.size()!=5||new HashSet<>(points).size()!=5||rows.putIfAbsent(a[0],List.copyOf(points))!=null)
                    throw new IllegalArgumentException("Invalid market "+a[0]);
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
        return Map.copyOf(rows);
    }
    static boolean seed(Town t){
        var points=sites.get(t.id);
        if(points==null||t.external)return false;
        boolean changed=false;
        if(t.meeting==null){t.meeting=points.getFirst();changed=true;}
        if(!t.meeting.equals(points.getFirst()))return false;
        var used=new HashSet<Place>();
        for(var v:t.residents)if(v.workplace!=null)used.add(v.workplace);
        for(var v:t.residents){
            if(v.workplace!=null||!v.employer.isEmpty()||CityCourts.assigned(t,v))continue;
            int i=switch(v.job){case "farmer"->1;case "builder"->2;case "miller"->3;case "smith"->4;default->0;};
            if(i>0&&used.add(points.get(i))){
                v.workplace=points.get(i);changed=true;
            }
        }
        return changed;
    }
    static BlockPos nearby(ServerLevel l,Realm r,BlockPos start){
        for(int radius=0;radius<=8;radius++)for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=radius)continue;
            for(int dy:new int[]{0,1,-1,2,-2}){
                var p=start.offset(x,dy,z);
                if(safe(l,p)&&!Scenery.claimed(r,p,null))return p;
            }
        }
        return null;
    }
}
