package ru.middleearth.marches.mixin;

import java.util.function.Predicate;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.*;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.middleearth.marches.StaticMap;

@Mixin(Structure.class)
abstract class SettlementSpacing {
    @Inject(method="generate",at=@At("RETURN"),cancellable=true)
    private void checkFootprint(RegistryAccess registries,ChunkGenerator generator,BiomeSource biomes,RandomState random,
            StructureTemplateManager templates,long seed,ChunkPos pos,int refs,LevelHeightAccessor height,
            Predicate<Holder<Biome>> allowed,CallbackInfoReturnable<StructureStart> result) {
        var start=result.getReturnValue();
        if(!start.isValid() || !biomes.getClass().getName().equals("lotr.modern.world.j"))return;
        var key=registries.registryOrThrow(Registries.STRUCTURE).getKey((Structure)(Object)this);
        if(key==null || !key.getNamespace().equals("lotr") || key.getPath().equals("landmark") || key.getPath().equals("fangorn_grove"))return;
        var box=start.getBoundingBox();
        if(StaticMap.nearCity(box.minX(),box.minZ(),box.maxX(),box.maxZ(),300)
                || !StaticMap.sparse(pos.x,pos.z))result.setReturnValue(StructureStart.INVALID_START);
    }
}
