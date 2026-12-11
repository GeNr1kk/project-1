package ru.middleearth.marches.mixin;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import org.millenaire.building.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.middleearth.marches.*;

@Pseudo @Mixin(targets="org.millenaire.building.BuildingInstance",remap=false)
abstract class HistoricalBuilding implements HistoricalRoom {
    @Shadow private List<SpecialPoint> resolvedPoints;
    @Shadow private Map<String,List<SpecialPoint>> pointsByTypeCache;
    @Shadow private Map<String,List<net.minecraft.core.BlockPos>> positionsByTypeCache;
    @Shadow public abstract BuildingId getId();
    @Override public void marchesBind(List<SpecialPoint> points) {
        resolvedPoints=List.copyOf(points);
        pointsByTypeCache=null;
        positionsByTypeCache=null;
    }
    @Inject(method="startUpgrade",at=@At("HEAD"),cancellable=true)
    private void noUpgrade(ResourceLocation plan,int level,CallbackInfo ci) {if(AtlasVillages.bound(getId())) ci.cancel();}
    @Inject(method="setConstructionTask",at=@At("HEAD"),cancellable=true)
    private void noTask(ConstructionTask task,CallbackInfo ci) {if(task!=null && AtlasVillages.bound(getId())) ci.cancel();}
    @Inject(method="markUnderConstruction",at=@At("HEAD"),cancellable=true)
    private void noConstruction(CallbackInfo ci) {if(AtlasVillages.bound(getId())) ci.cancel();}
}
