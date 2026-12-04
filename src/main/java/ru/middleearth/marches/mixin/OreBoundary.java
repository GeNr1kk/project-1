package ru.middleearth.marches.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.chunk.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.middleearth.marches.DistrictWriteGuard;

@Mixin(BulkSectionAccess.class)
abstract class OreBoundary {
    @Shadow @Final private LevelAccessor level;
    @Inject(method="getSection",at=@At("HEAD"),cancellable=true)
    private void keepDistrict(BlockPos pos,CallbackInfoReturnable<LevelChunkSection> result) {
        if(level instanceof DistrictWriteGuard bounds && bounds.marches$protectedNeighbour(pos))result.setReturnValue(null);
    }
}
