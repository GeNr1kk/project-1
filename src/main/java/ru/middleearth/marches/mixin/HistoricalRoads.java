package ru.middleearth.marches.mixin;
import net.minecraft.server.level.ServerLevel;
import org.millenaire.village.Village;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.middleearth.marches.AtlasVillages;

@Pseudo @Mixin(targets="org.millenaire.village.path.VillagePathManager",remap=false)
abstract class HistoricalRoads {
    @Inject(method={"tick","nightlyRecheck","startRecalcIfDirty"},at=@At("HEAD"),cancellable=true)
    private void noRoadWork(ServerLevel level,Village city,CallbackInfo ci) {if(AtlasVillages.managed(city.getId())) ci.cancel();}
    @Inject(method="recalculatePaths",at=@At("HEAD"),cancellable=true)
    private void noRoadPlan(ServerLevel level,Village city,boolean force,CallbackInfo ci) {if(AtlasVillages.managed(city.getId())) ci.cancel();}
}
