package ru.middleearth.marches.mixin;
import net.minecraft.world.level.*;
import net.minecraft.world.level.chunk.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.middleearth.marches.*;

@Mixin(ChunkGenerator.class)
abstract class CityFinish {
    @Inject(method="applyBiomeDecoration",at=@At("TAIL"))
    private void restoreBlueprint(WorldGenLevel level,ChunkAccess chunk,StructureManager structures,CallbackInfo ci) {
        if(StaticMap.middleEarth(level.getLevel()))NativeDistrict.finish(level,chunk.getPos().x,chunk.getPos().z);
    }
}
