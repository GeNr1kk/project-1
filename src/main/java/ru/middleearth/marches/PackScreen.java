package ru.middleearth.marches;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import com.mojang.blaze3d.systems.RenderSystem;

/** Keep the native layout, recipe book, slot events and character rendering. */
@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class PackScreen extends InventoryScreen {
    private static final ResourceLocation IRON=ResourceLocation.parse("marches:textures/gui/iron.png");
    private static final ResourceLocation FIT=ResourceLocation.parse("marches:textures/gui/fittings.png");
    private PackScreen(Player p){super(p);}

    @SubscribeEvent
    public static void open(ScreenEvent.Opening event){
        var mc=Minecraft.getInstance();
        if(event.getNewScreen()!=null&&event.getNewScreen().getClass()==InventoryScreen.class
            &&mc.player!=null&&mc.gameMode!=null&&!mc.gameMode.hasInfiniteItems())
            event.setNewScreen(new PackScreen(mc.player));
    }
    @Override protected void renderLabels(GuiGraphics g,int mx,int my){
        g.drawString(font,title,98,7,0xffefcf98,false);
    }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my){
        int x=leftPos,y=topPos;
        g.pose().pushPose();g.pose().translate(x,y,0);
        g.fill(-2,-2,imageWidth+2,imageHeight+2,0xee0c0909);
        for(int i=0;i<imageWidth;i+=64)for(int j=0;j<imageHeight;j+=64){
            int w=Math.min(64,imageWidth-i),h=Math.min(64,imageHeight-j);
            g.blit(IRON,i,j,w,h,0,0,w,h,64,64);
        }
        g.renderOutline(0,0,imageWidth,imageHeight,0xffb89460);
        g.renderOutline(2,2,imageWidth-4,imageHeight-4,0xff614533);
        g.fillGradient(26,8,75,78,0xff100e14,0xff4f2323);
        g.renderOutline(25,7,51,72,0xff987047);
        g.fill(8,81,168,82,0xff805936);
        g.fill(8,141,168,142,0xff805936);
        RenderSystem.enableBlend();
        for(int n=0;n<4;n++){
            g.pose().pushPose();
            g.pose().translate((n&1)==0?0:imageWidth,n<2?0:imageHeight,0);
            g.pose().scale((n&1)==0?1:-1,n<2?1:-1,1);
            g.blit(FIT,0,0,15,15,16,40,15,15,64,64);
            g.pose().popPose();
        }
        for(var slot:menu.slots){
            int i=slot.index;
            int style=i==0?3:i<5?2:i<=8||i==45?4:i>=36?1:0;
            if(i==0)g.renderOutline(slot.x-3,slot.y-3,22,22,0xffc69658);
            g.blit(FIT,slot.x-1,slot.y-1,18,18,20*(style%3),20*(style/3),18,18,64,64);
        }
        g.blit(FIT,79,16,15,15,0,40,15,15,64,64);
        g.fill(137,36,146,38,0xffcda564);
        for(int k=0;k<4;k++)g.fill(142+k,33+k,143+k,41-k,0xffffde99);
        g.fill(124,65,165,66,0xff805936);
        g.fill(143,64,146,67,0xffd2ac71);
        RenderSystem.disableBlend();
        g.pose().popPose();
        renderEntityInInventoryFollowsMouse(g,x+26,y+8,x+75,y+78,30,.0625f,mx,my,minecraft.player);
    }
}