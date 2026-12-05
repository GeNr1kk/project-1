package ru.middleearth.marches.mixin;

import lotr.modern.world.w;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/** Put the actual LOTR travel marker on the open 5x5 stone landing inside the fort. */
@Mixin(value=w.class, remap=false)
abstract class HornburgWaypoint {
    @ModifyArgs(method="<clinit>",require=1,allow=1,
        slice=@Slice(from=@At(value="CONSTANT",args="stringValue=helms_deep"),
                     to=@At(value="CONSTANT",args="stringValue=helms_crossroads")),
        at=@At(value="INVOKE",target="Llotr/modern/world/w$a;<init>(Ljava/lang/String;Ljava/lang/String;IILjava/lang/String;I)V"))
    private static void landAtHornburg(Args marker) {
        marker.set(2,40890);
        marker.set(3,49141);
    }
}
