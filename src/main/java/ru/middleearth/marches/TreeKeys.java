package ru.middleearth.marches;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class TreeKeys {
    private static final String CATEGORY="key.categories.marches";
    static final KeyMapping TALENTS=new KeyMapping("key.marches.talents",InputConstants.Type.KEYSYM,'H',CATEGORY);
    static final KeyMapping MAGIC=new KeyMapping("key.marches.magic",InputConstants.Type.KEYSYM,'J',CATEGORY);

    @SubscribeEvent public static void register(RegisterKeyMappingsEvent event){
        event.register(TALENTS);
        event.register(MAGIC);
    }
    static void request(boolean paths){
        PacketDistributor.sendToServer(new Spellcraft.OpenTree(paths));
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        boolean talents=false,magic=false;
        while(TALENTS.consumeClick())talents=true;
        while(MAGIC.consumeClick())magic=true;
        if(!talents&&!magic)return;
        var game=Minecraft.getInstance();
        if(game.screen!=null||game.getOverlay()!=null||game.player==null||game.player.isSpectator()
                ||!game.player.isAlive()||game.player.isSleeping()||game.player.containerMenu!=game.player.inventoryMenu)return;
        request(talents);
    }
}
