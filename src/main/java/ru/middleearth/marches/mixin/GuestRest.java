package ru.middleearth.marches.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A LOTR+ guest can sleep on a sheltered floor without placing a bed in a static city. */
@Mixin(LivingEntity.class)
abstract class GuestRest {
    @Inject(method="checkBedExists",at=@At("HEAD"),cancellable=true)
    private void marchesGuestPlace(CallbackInfoReturnable<Boolean> result){
        if((Object)this instanceof Mob mob&&mob.getTags().contains("marches_bedroll")
                &&mob.getTags().contains("marches_actor")&&mob.getSleepingPos().filter(p->
                    mob.level().hasChunkAt(p)&&mob.level().getBlockState(p).isAir()
                    &&mob.level().getBlockState(p.below()).isFaceSturdy(mob.level(),p.below(),net.minecraft.core.Direction.UP)
                ).isPresent())result.setReturnValue(true);
    }
}
