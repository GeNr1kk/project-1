package ru.middleearth.marches.mixin;

import lotr.modern.client.CharacterClient;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value=CharacterClient.class,remap=false)
public interface CharacterView {
    @Invoker("a")
    static CompoundTag marchesCharacter(AbstractClientPlayer player) { throw new AssertionError(); }
}
