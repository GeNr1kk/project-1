package ru.middleearth.marches;

import net.minecraft.world.phys.AABB;

/** Include sections reachable by moving bosses, keeping the original narrow-phase predicate. */
public final class SpiritAreas {
    private static final AABB[] areas=java.util.stream.IntStream.range(0,10).mapToObj(n->{
        var b=n==7?MoonRite.CENTER.above():Sanctum.pos(n,0,3,0);
        return new AABB(b).inflate(10,1,10);
    }).toArray(AABB[]::new);
    public static AABB expand(AABB query){
        for(var area:areas)if(query.intersects(area.minX-8,area.minY-2,area.minZ-8,area.maxX+8,area.maxY+11,area.maxZ+8))
            return query.minmax(area);
        return query;
    }
}
