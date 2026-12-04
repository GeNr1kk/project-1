package ru.middleearth.marches;

import com.google.gson.JsonParser;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.resources.ResourceLocation;

/** Bounds are inclusive and measured from the outside wall, including the full native blueprints. */
public final class StaticMap {
    public static final long SEED=817933L;
    private static final ResourceLocation DIMENSION=ResourceLocation.parse("lotr:middle_earth");
    public static boolean middleEarth(Level level){return DIMENSION.equals(level.dimension().location());}
    record Area(int x0,int z0,int x1,int z1) {
        boolean near(int ax,int az,int bx,int bz,int margin) {
            int dx=Math.max(0,Math.max(x0-bx,ax-x1)),dz=Math.max(0,Math.max(z0-bz,az-z1));
            return (long)dx*dx+(long)dz*dz <= (long)margin*margin;
        }
    }
    private static class Bounds {
        static final List<Area> cities=load();
        static List<Area> load() {
            List<Area> cities=new ArrayList<>();
            try(var reader=new InputStreamReader(Objects.requireNonNull(lotr.modern.world.l.class.getResourceAsStream("/data/lotr/genst/cities.json")),StandardCharsets.UTF_8)) {
                for(var entry:JsonParser.parseReader(reader).getAsJsonObject().entrySet()) {
                    if(entry.getKey().equals("hobbiton"))continue;
                    var r=entry.getValue().getAsJsonObject();
                    cities.add(new Area(r.get("minChunkX").getAsInt()*16,r.get("minChunkZ").getAsInt()*16,
                            r.get("maxChunkX").getAsInt()*16+15,r.get("maxChunkZ").getAsInt()*16+15));
                }
            } catch(IOException e){throw new UncheckedIOException(e);}
            cities.add(new Area(77552,65760,78639,66703));
            for(var site:SettlementAtlas.index().byId().values()) if(SettlementAtlas.fixed(site) && site.plan()!=SettlementAtlas.Plan.RUIN) {
                int r=site.plan().radius;
                cities.add(new Area(site.x()-r,site.z()-r,site.x()+r,site.z()+r));
            }
            return List.copyOf(cities);
        }
    }
    public static boolean nearCity(int x0,int z0,int x1,int z1,int distance) {
        for(var city:Bounds.cities) if(city.near(x0,z0,x1,z1,distance))return true;
        return false;
    }
    static boolean villageAllowed(SettlementAtlas.Site site) {
        if(site.plan()!=SettlementAtlas.Plan.VILLAGE)return true;
        int x=site.x(),z=site.z(),r=65; // Includes later workshops.
        return !nearCity(x-r,z-r,x+r,z+r,300) && (site.id().equals("bywater") || Math.floorMod(site.id().hashCode(),3)==0);
    }
    public static boolean protectedChunk(int cx,int cz) {
        if(lotr.modern.world.l.R(cx,cz) || SettlementAtlas.nativeChunk(cx,cz))return true;
        var sites=SettlementAtlas.index().byChunk().get(ChunkPos.asLong(cx,cz));
        return sites!=null && sites.stream().anyMatch(StaticMap::villageAllowed);
    }
    public static boolean sparse(int x,int z) {
        return Math.floorMod(net.minecraft.util.Mth.getSeed(x,17,z),4)==0;
    }
}
