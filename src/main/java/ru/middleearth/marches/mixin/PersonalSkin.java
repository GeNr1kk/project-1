package ru.middleearth.marches.mixin;

import lotr.modern.client.CharacterClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Keep both the normal skin renderer and its first-person arms. LOTR still syncs race and scale. */
@Mixin(value=CharacterClient.class, remap=false)
abstract class PersonalSkin {
    @Inject(method={"render","arm"},at=@At("HEAD"),cancellable=true)
    private static void useProfileRenderer(CallbackInfo callback) { callback.cancel(); }
}
