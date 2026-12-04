package ru.middleearth.marches.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.middleearth.marches.StaticMap;
import ru.middleearth.marches.DistrictWriteGuard;

@Mixin(WorldGenRegion.class)
abstract class CityBoundary implements DistrictWriteGuard {
    @org.spongepowered.asm.mixin.Unique private final byte[] marches$footprints=new byte[9];
    @Inject(method="setBlock",at=@At("HEAD"),cancellable=true)
    private void protectBlueprint(BlockPos pos,BlockState state,int flags,int recursion,CallbackInfoReturnable<Boolean> result) {
        if(marches$protectedNeighbour(pos))result.setReturnValue(false);
    }
    @Override public boolean marches$protectedNeighbour(BlockPos pos) {
        var region=(WorldGenRegion)(Object)this;
        int cx=pos.getX()>>4,cz=pos.getZ()>>4;
        int dx=cx-region.getCenter().x,dz=cz-region.getCenter().z;
        if(dx==0 && dz==0 || !StaticMap.middleEarth(region.getLevel()))return false;
        if(Math.abs(dx)>1 || Math.abs(dz)>1)return false;
        int index=4+3*dz+dx;
        if(marches$footprints[index]==0)marches$footprints[index]=(byte)(StaticMap.protectedChunk(cx,cz)?1:2);
        return marches$footprints[index]==1;
    }
}

