package ru.middleearth.marches;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.systems.RenderSystem;

final class MenuArt {
    private static final ResourceLocation SHEET=ResourceLocation.parse("marches:textures/gui/frames.png");
    static void plaque(GuiGraphics g,int kind,int x,int y,int w,int h){
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(SHEET,x,y,w,h,0,kind*10,64,10,64,64);
        RenderSystem.disableBlend();
    }
}