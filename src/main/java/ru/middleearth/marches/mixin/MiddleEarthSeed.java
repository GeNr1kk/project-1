package ru.middleearth.marches.mixin;

import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.middleearth.marches.StaticMap;

@Mixin(ServerLevel.class)
abstract class MiddleEarthSeed {
    @Inject(method="getSeed",at=@At("HEAD"),cancellable=true)
    private void canonicalSeed(CallbackInfoReturnable<Long> result) {
        if(StaticMap.middleEarth((ServerLevel)(Object)this)) result.setReturnValue(StaticMap.SEED);
    }
}
