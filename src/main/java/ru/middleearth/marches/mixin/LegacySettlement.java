package ru.middleearth.marches.mixin;

import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.middleearth.marches.StaticMap;

@Pseudo
@Mixin(targets="lotr.modern.world.structure.d",remap=false)
abstract class LegacySettlement {
    @Inject(method="place",at=@At("HEAD"),cancellable=true)
    private void reserveCity(FeaturePlaceContext<?> ctx,CallbackInfoReturnable<Boolean> result) {
        if(!StaticMap.middleEarth(ctx.level().getLevel()))return;
        int x=ctx.origin().getX()&-16,z=ctx.origin().getZ()&-16;
        if(StaticMap.nearCity(x-16,z-16,x+31,z+31,300) || !StaticMap.sparse(x>>4,z>>4))result.setReturnValue(false);
    }
}
