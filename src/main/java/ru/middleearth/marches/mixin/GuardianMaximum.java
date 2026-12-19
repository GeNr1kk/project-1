package ru.middleearth.marches.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.IronGolem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.middleearth.marches.GuardianHealth;

@Mixin(LivingEntity.class)
abstract class GuardianMaximum {
    @Inject(method="getMaxHealth",at=@At("RETURN"),cancellable=true)
    private void marchesGuardianMaximum(CallbackInfoReturnable<Float> result){
        if((Object)this instanceof IronGolem mob){
            int maximum=GuardianHealth.maximum(mob.getUUID());
            if(maximum>1024)result.setReturnValue((float)maximum);
        }
    }
}
