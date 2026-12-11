package ru.middleearth.marches.mixin;
import net.minecraft.server.level.ServerLevel;
import org.millenaire.village.Village;
import org.millenaire.village.VillageGrowthManager;
import org.millenaire.world.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import ru.middleearth.marches.AtlasVillages;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

@Pseudo @Mixin(targets="org.millenaire.village.VillageGrowthManager",remap=false)
abstract class HistoricalGrowth {
    @Inject(method="evaluateGrowth",at=@At("HEAD"),cancellable=true)
    private static void noGrowth(ServerLevel level,Village v,CallbackInfo ci) {if(AtlasVillages.managed(v.getId())) ci.cancel();}
    @Inject(method="rushOneProject(Lnet/minecraft/server/level/ServerLevel;Lorg/millenaire/village/Village;Lorg/millenaire/world/VillageTerrainMap;Ljava/util/Set;Lorg/millenaire/world/TerrainReachability;Lorg/millenaire/village/VillageGrowthManager$RushDispersion;)Z",at=@At("HEAD"),cancellable=true)
    private static void noRush(ServerLevel level,Village v,VillageTerrainMap map,Set<ResourceLocation> plans,TerrainReachability reach,VillageGrowthManager.RushDispersion dispersion,CallbackInfoReturnable<Boolean> ci) {if(AtlasVillages.managed(v.getId())) ci.setReturnValue(false);}
}
