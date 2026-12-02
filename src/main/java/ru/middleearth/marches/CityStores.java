package ru.middleearth.marches;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootTable;

final class CityStores {
    static final ResourceKey<LootTable> LOOT=ResourceKey.create(Registries.LOOT_TABLE,ResourceLocation.parse("marches:chests/city_store"));
    static boolean place(ServerLevel level, Realm realm, Realm.Town town) {
        // Only occupy an empty square outside claimed plots. The saved town flag prevents refills.
        for(int dx:new int[]{4,-4,8,-8}) for(int dz:new int[]{4,-4}) {
            BlockPos pos=Scenery.surface(level,town.x+dx,town.z+dz);
            if(pos==null || Scenery.claimed(realm,pos,null) || !level.getBlockState(pos).isAir()
                    || !level.getBlockState(pos.above()).isAir() || !level.getBlockState(pos.below()).isSolidRender(level,pos.below())) continue;
            if(!level.setBlockAndUpdate(pos,Blocks.CHEST.defaultBlockState())) continue;
            RandomizableContainer.setBlockEntityLootTable(level,level.random,pos,LOOT);
            return true;
        }
        return false;
    }
}
