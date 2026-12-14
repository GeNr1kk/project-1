package ru.middleearth.marches.mixin;

import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The city ledger owns these actors. A second snapshot in a distant chunk would reuse their UUID. */
@Mixin(Entity.class)
abstract class MinasResidents {
    @Inject(method="save",at=@At("HEAD"),cancellable=true)
    private void marchesCityResident(net.minecraft.nbt.CompoundTag tag,CallbackInfoReturnable<Boolean> result){
        var entity=(Entity)(Object)this;
        var tags=entity.getTags();
        if(tags.contains("marches_actor")&&(tags.contains("marches_town_minas_tirith")
                ||tags.stream().anyMatch(k->k.startsWith("mar_local_settled_"))
                ||tags.stream().anyMatch(k->k.startsWith("mar_local_wharf_"))
                ||tags.contains("marches_town_khazad_dum")
                ||tags.contains("marches_town_helms_deep")&&tags.stream().anyMatch(k->k.startsWith("mar_local_horn_"))
                ||tags.contains("marches_town_edoras")&&tags.stream().anyMatch(k->k.startsWith("mar_local_ed_court_")))
                &&tags.stream().anyMatch(k->k.startsWith("mar_local_"))&&!entity.isVehicle()&&!entity.isPassenger())
            result.setReturnValue(false);
    }
}
