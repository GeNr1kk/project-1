package ru.middleearth.marches;

import java.util.UUID;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

public final class GuardianHealth {
    private GuardianHealth(){}
    private static int slot(UUID id){
        if(Bell.ID.equals(id))return 0;
        if(MoonRite.ID.equals(id))return 7;
        int n=Sanctum.IDS.indexOf(id);
        return n==0||n==7?-1:n;
    }

    // The vanilla attribute clamps its computed value to 1024. setHealth also
    // consults getMaxHealth while reading NBT, before the entity joins a level.
    public static int maximum(UUID id){
        int n=slot(id);
        return n<0?0:EncounterBalance.of(n).health();
    }

    static void join(EntityJoinLevelEvent event){
        if(event.getLevel().isClientSide()||!(event.getEntity() instanceof IronGolem mob)||!mob.isAlive())return;
        int target=maximum(mob.getUUID());
        if(target==0)return;
        var attribute=mob.getAttribute(Attributes.MAX_HEALTH);
        double old=attribute.getBaseValue();
        if(old<=0||old==target)return;
        float remaining=(float)Math.min(1,mob.getHealth()/old);
        attribute.setBaseValue(target);
        mob.setHealth(remaining*target);
    }
}
