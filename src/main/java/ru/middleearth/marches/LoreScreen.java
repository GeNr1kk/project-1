package ru.middleearth.marches;

import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class LoreScreen {
    @SubscribeEvent public static void open(ScreenEvent.Opening e){
        if(e.getNewScreen() instanceof ContainerScreen s&&s.getTitle().getContents() instanceof TranslatableContents t
            && (t.getKey().equals("marches.lore")||t.getKey().equals("marches.paths")))
            e.setNewScreen(new DestinyScreen(s.getMenu(),t.getKey().equals("marches.lore")));
    }
}
