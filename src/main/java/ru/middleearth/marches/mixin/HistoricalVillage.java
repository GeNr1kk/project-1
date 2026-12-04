package ru.middleearth.marches.mixin;
import java.util.Set;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.millenaire.village.*;
import org.millenaire.building.BuildingInstance;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import ru.middleearth.marches.MinasCity;

@Pseudo @Mixin(targets="org.millenaire.village.Village",remap=false)
abstract class HistoricalVillage {
    @Shadow public abstract VillageId getId();
    @Shadow public abstract BuildingInstance getBuilding(org.millenaire.building.BuildingId id);
    @Inject(method={"tick","backgroundTick"},at=@At("HEAD"),cancellable=true)
    private void fixedLayout(ServerLevel level,CallbackInfo ci) {if(MinasCity.ID.equals(getId())) ci.cancel();}
    @Inject(method="computeVillageChunks",at=@At("HEAD"),cancellable=true)
    private void localChunksOnly(CallbackInfoReturnable<Set<ChunkPos>> ci) {if(MinasCity.ID.equals(getId())) ci.setReturnValue(Set.of());}
    @Inject(method="addBuilding",at=@At("HEAD"),cancellable=true)
    private void fixedRooms(BuildingInstance b,CallbackInfo ci) {
        if(MinasCity.ID.equals(getId()) && (!MinasCity.fixed(b.getId()) || getBuilding(b.getId())!=null)) ci.cancel();
    }
    @Inject(method="enqueueControlledProject",at=@At("HEAD"),cancellable=true)
    private void noQueue(ControlledQueuedProject p,CallbackInfoReturnable<Boolean> ci) {if(MinasCity.ID.equals(getId())) ci.setReturnValue(false);}
    @Inject(method="setPendingProject",at=@At("HEAD"),cancellable=true)
    private void noPlan(Village.PendingProject p,CallbackInfo ci) {if(p!=null && MinasCity.ID.equals(getId())) ci.cancel();}
    @Inject(method="setTerraformProject",at=@At("HEAD"),cancellable=true)
    private void noTerrain(TerraformProject p,CallbackInfo ci) {if(p!=null && MinasCity.ID.equals(getId())) ci.cancel();}
}
