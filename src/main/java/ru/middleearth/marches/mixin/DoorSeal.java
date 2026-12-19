package ru.middleearth.marches.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.middleearth.marches.Wards;

@Mixin(DoorBlock.class)
abstract class DoorSeal {
    @Inject(method="setOpen",at=@At("HEAD"),cancellable=true)
    private void marchesDoorAI(net.minecraft.world.entity.Entity actor,Level level,BlockState state,
                               BlockPos pos,boolean open,CallbackInfo ci){
        if(open&&!(actor instanceof net.minecraft.world.entity.player.Player)&&Wards.secured(level,pos))ci.cancel();
    }
    @Inject(method="neighborChanged",at=@At("HEAD"),cancellable=true)
    private void marchesManualDoor(BlockState state,Level level,BlockPos pos,Block source,BlockPos from,boolean moving,CallbackInfo ci){
        if(Wards.secured(level,pos))ci.cancel();
    }
}
