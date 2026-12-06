package ru.middleearth.marches;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.millenaire.building.BuildingInventory;
import static ru.middleearth.marches.Realm.*;

final class MinasBakery {
    static final String CITY="minas_tirith";
    static final BlockPos GATE=new BlockPos(78320,68,66240);
    static UUID resident(String actorKey) {return UUID.nameUUIDFromBytes(("marches:minas_tirith/resident/"+actorKey).getBytes(StandardCharsets.UTF_8));}
    static final BlockPos STATION=new BlockPos(78004,189,66128);
    static final BlockPos OVEN=STATION.south(), PANTRY=new BlockPos(78002,189,66129);

    static boolean near(ServerLevel level) {
        return level.players().stream().anyMatch(p->STATION.distToCenterSqr(p.getX(),p.getY(),p.getZ())<80*80);
    }

    static BlockPos workplace(ServerLevel level) {
        if(!level.hasChunkAt(STATION) || !level.getBlockState(OVEN).is(Blocks.FURNACE)
                || !level.getBlockState(STATION).isAir() || !level.getBlockState(STATION.above()).isAir()) return null;
        return STATION;
    }

    static boolean work(ServerLevel level,Town city,int hour,Resident baker) {
        if(hour%3!=0 || city.lastBakeryHour==hour || workplace(level)==null
                || !level.hasChunkAt(PANTRY) || !level.getBlockState(PANTRY).is(Blocks.CHEST)) return false;
        if(level.getEntitiesOfClass(Mob.class,new AABB(STATION).inflate(3),
                mob->mob.getTags().contains("mar_local_"+baker.id)).isEmpty()) return false;
        BuildingInventory pantry=MinasCity.pantry(level);
        if(pantry==null) return false;
        int wheat=pantry.getCount(level,Items.WHEAT);
        int requested=Math.min(city.get(Good.GRAIN),Math.max(0,12-wheat));
        int drawn=pantry.add(level,Items.WHEAT,requested);
        if(drawn>0) city.add(Good.GRAIN,-drawn);
        int loaves=Math.min(4,pantry.getCount(level,Items.WHEAT)/3);
        if(loaves>0) {
            int used=pantry.remove(level,Items.WHEAT,3*loaves);
            city.add(Good.BREAD,used/3);
            city.lastBatch=new Batch(hour,drawn,used,used/3);
        }
        city.lastBakeryHour=hour;
        return true;
    }
}
