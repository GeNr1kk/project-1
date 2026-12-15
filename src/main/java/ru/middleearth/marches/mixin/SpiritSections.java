package ru.middleearth.marches.mixin;

import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * The section index assumes two blocks of horizontal overhang. Include the
 * anchored actor's section for rays that only touch an extremity. The caller's
 * predicate still tests the original query box, including for non-boss mobs.
 */
@Mixin(EntitySectionStorage.class)
abstract class SpiritSections {
    @ModifyVariable(method="forEachAccessibleNonEmptySection",at=@At("HEAD"),argsOnly=true,ordinal=0)
    private AABB marchesIncludeAnchor(AABB query){
        if(query.intersects(24486,17,-541,24507,31,-517))
            return query.minmax(new AABB(24496,19,-531,24497,20,-527));
        if(query.intersects(78391,73,-12854,78408,88,-12837))
            return query.minmax(new AABB(78399,75,-12846,78400,76,-12845));
        return query;
    }
}
