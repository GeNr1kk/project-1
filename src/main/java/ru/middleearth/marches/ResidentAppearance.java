package ru.middleearth.marches;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

/** Keep offers, memories, UUIDs and quest references on villagers placed by other mods or old saves. */
@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class ResidentAppearance {
    private static final Map<LivingEntity,Mob> models=new WeakHashMap<>();

    @SubscribeEvent public static void logout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        models.clear();
    }

    private static Mob model(LivingEntity original) {
        var pos=original.blockPosition();
        int x=pos.getX(),z=pos.getZ();
        var nativeSite=lotr.modern.world.genst.b.V(x>>4,z>>4);
        String district;
        if(lotr.modern.world.l.R(x>>4,z>>4)) district="minas_tirith";
        else if(nativeSite!=null) district=nativeSite.afb;
        else district=SettlementAtlas.index().byId().values().stream()
                .min(Comparator.comparingDouble(s->Math.hypot(x-s.x(),z-s.z())))
                .map(SettlementAtlas.Site::id).orElse("bree");
        var type=BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(Scenery.civilianType(district)));
        if(type.isEmpty() || !(type.get().create(original.level()) instanceof Mob mob)) return null;
        mob.setUUID(original.getUUID());
        return mob;
    }

    @SubscribeEvent public static void render(RenderLivingEvent.Pre<?,?> event) {
        var source=event.getEntity();
        if ((source.getType()!=EntityType.VILLAGER && source.getType()!=EntityType.WANDERING_TRADER)
                || !StaticMap.middleEarth(source.level())) return;
        var proxy=models.computeIfAbsent(source,ResidentAppearance::model);
        if(proxy==null) return;
        proxy.setPos(source.position());
        proxy.yBodyRot=source.yBodyRot; proxy.yBodyRotO=source.yBodyRotO;
        proxy.yHeadRot=source.yHeadRot; proxy.yHeadRotO=source.yHeadRotO;
        proxy.setXRot(source.getXRot()); proxy.xRotO=source.xRotO;
        proxy.setPose(source.getPose()); proxy.setInvisible(source.isInvisible());
        proxy.setBaby(source.isBaby());
        proxy.setCustomName(source.getCustomName()); proxy.setCustomNameVisible(source.isCustomNameVisible());
        if(proxy.tickCount!=source.tickCount) {
            proxy.tickCount=source.tickCount;
            proxy.walkAnimation.update(source.walkAnimation.speed(),1);
        }
        event.setCanceled(true);
        Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(proxy).render(proxy,source.getYRot(),
                event.getPartialTick(),event.getPoseStack(),event.getMultiBufferSource(),event.getPackedLight());
    }
}
