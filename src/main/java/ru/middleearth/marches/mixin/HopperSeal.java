package ru.middleearth.marches.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.middleearth.marches.Wards;

@Mixin(HopperBlockEntity.class)
abstract class HopperSeal {
    @Inject(method="suckInItems",at=@At("HEAD"),cancellable=true)
    private static void marchesSeal(Level level,Hopper hopper,CallbackInfoReturnable<Boolean> result){
        if(Wards.secured(level,BlockPos.containing(hopper.getLevelX(),hopper.getLevelY()+1,hopper.getLevelZ())))
            result.setReturnValue(false);
    }
}
