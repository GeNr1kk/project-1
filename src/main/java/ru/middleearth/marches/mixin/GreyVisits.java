package ru.middleearth.marches.mixin;

import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Disable only the Grey Wanderer event. Keep quest data intact for old profiles. */
@Pseudo @Mixin(targets="lotr.modern.event.GreyWanderer",remap=false)
abstract class GreyVisits {
    @Inject(method={"e(Lnet/minecraft/server/level/ServerLevel;)V","login","respawn","book","command"},
            at=@At("HEAD"),cancellable=true)
    private static void marchesNoVisit(CallbackInfo callback){callback.cancel();}

    @Inject(method="join",at=@At("HEAD"),cancellable=true)
    private static void marchesNoWanderer(EntityJoinLevelEvent event,CallbackInfo callback){
        if(event.getEntity() instanceof lotr.modern.world.c npc&&lotr.modern.event.GreyWanderer.m(npc)){
            event.setCanceled(true);
            callback.cancel();
        }
    }
}
