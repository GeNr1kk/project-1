package ru.middleearth.marches.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.Component;
import org.millenaire.culture.VillageType;
import org.millenaire.village.VillageId;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.middleearth.marches.StaticMap;

@Pseudo
@Mixin(targets="org.millenaire.world.VillageSpawner",remap=false)
abstract class VillageSpacing {
    @Inject(method="spawnVillage(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lorg/millenaire/culture/VillageType;ILjava/lang/String;Lorg/millenaire/village/VillageId;Lnet/minecraft/server/level/ServerPlayer;)Lnet/minecraft/network/chat/Component;",at=@At("HEAD"),cancellable=true)
    private static void allowSite(ServerLevel level,BlockPos pos,VillageType type,int padding,String name,VillageId parent,ServerPlayer owner,CallbackInfoReturnable<Component> result) {
        if(!StaticMap.middleEarth(level))return;
        int r=Math.max(96,type.radius()+64),x=pos.getX(),z=pos.getZ();
        if(StaticMap.nearCity(x-r,z-r,x+r,z+r,300)) result.setReturnValue(Component.literal("До городской границы должно быть не менее 300 блоков."));
        else if(owner==null && !StaticMap.sparse(x>>4,z>>4)) result.setReturnValue(Component.literal("Участок вне зоны поселения."));
    }
}
