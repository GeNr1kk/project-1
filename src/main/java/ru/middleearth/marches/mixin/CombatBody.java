package ru.middleearth.marches.mixin;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.middleearth.marches.steel.CombatPose;

@Mixin(HumanoidModel.class)
abstract class CombatBody {
    @Inject(method="setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",at=@At("TAIL"))
    private void marchesCombat(LivingEntity actor,float walk,float amount,float age,float yaw,float pitch,CallbackInfo ci){
        CombatPose.apply((HumanoidModel<?>)(Object)this,actor,age);
    }
}
