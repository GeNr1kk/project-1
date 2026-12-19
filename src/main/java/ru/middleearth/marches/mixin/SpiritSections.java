package ru.middleearth.marches.mixin;

import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The section index assumes two blocks of horizontal overhang. Include the
 * moving guardian's possible sections for rays that only touch an extremity. The caller's
 * predicate still tests the original query box, including for non-boss mobs.
 */
@Mixin(EntitySectionStorage.class)
abstract class SpiritSections {
    @ModifyVariable(method="forEachAccessibleNonEmptySection",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private AABB marchesIncludeAnchor(AABB query){
        return ru.middleearth.marches.SpiritAreas.expand(query);
    }
}
