package ru.middleearth.marches;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class MarchesTitle extends TitleScreen {
    private static final ResourceLocation SKY=ResourceLocation.parse("marches:textures/gui/dusk.png");
    private final List<Entry> entries=new ArrayList<>();
    private int center,top,span;
    private float scale;

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void open(ScreenEvent.Opening event) {
        var screen=event.getNewScreen();
        if(screen!=null && (screen.getClass()==TitleScreen.class || screen instanceof lotr.modern.client.gui.LotrTitleScreen)
                && !Minecraft.getInstance().isDemo()) event.setNewScreen(new MarchesTitle());
    }

    @Override protected void init() {
        // Keep the game's account checks, multiplayer warning and NeoForge actions.
        super.init();
        List<Button> actions=new ArrayList<>();
        for(var child:children()) if(child instanceof Button b && !key(b).equals("title.credits")) actions.add(b);
        clearWidgets();
        entries.clear();
        actions.sort(Comparator.comparingInt(b->switch(key(b)){
            case "menu.singleplayer" -> 0;
            case "menu.multiplayer" -> 1;
            case "menu.online" -> 2;
            case "menu.options" -> 4;
            case "options.language","narrator.button.language" -> 5;
            case "options.accessibility","narrator.button.accessibility" -> 6;
            case "menu.quit" -> 7;
            default -> 3;
        }));
        span=Math.min(width-12,Math.max(148,width*38/100));
        center=Math.min(width-span/2-6,width*76/100);
        int count=actions.size()+1;
        int step=Math.min(28,(height-66)/count);
        top=(height-step*count)/2+15;
        scale=Math.min(1.55f,Math.min(step/15f,span/155f));
        addEntry(Component.translatable("marches.title.new"),step,()->CreateWorldScreen.openFresh(minecraft,this));
        for(Button b:actions){
            Component label=switch(key(b)){
                case "menu.singleplayer" -> Component.translatable("marches.title.load");
                case "menu.online" -> Component.literal("Realms");
                case "narrator.button.language" -> Component.translatable("options.language");
                case "narrator.button.accessibility" -> Component.translatable("options.accessibility");
                default -> b.getMessage();
            };
            Entry entry=addEntry(label,step,b::onPress);
            entry.active=b.active;
            entry.setTooltip(b.getTooltip());
        }
    }
    private static String key(Button b){
        return b.getMessage().getContents() instanceof TranslatableContents t?t.getKey():"";
    }
    private Entry addEntry(Component label,int step,Runnable action){
        Entry e=new Entry(center-span/2,top+entries.size()*step,span,step,label,action);
        entries.add(addRenderableWidget(e));
        return e;
    }
    private void text(GuiGraphics g,String s,int y,float size,int color){
        size=Math.min(size,(span-18f)/Math.max(1,font.width(s)));
        g.pose().pushPose();
        g.pose().translate(center,y,0);
        g.pose().scale(size,size,1);
        g.drawCenteredString(font,s,0,-4,color);
        g.pose().popPose();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        int w=Math.min(width,Math.round(height*1.78f));
        int h=Math.round(w*941f/1672f);
        g.fill(0,0,width,height,0xff060e11);
        int offset=(height-h)/2;
        g.blit(SKY,0,offset,w,h,0,0,1672,941,1672,941);
        int fade=Math.min(34,offset);
        for(int i=0;i<fade;i++){
            int tint=(((fade-i)*255/fade)<<24)|0x060e11;
            g.fill(0,offset+i,width,offset+i+1,tint);
            g.fill(0,offset+h-i-1,width,offset+h-i,tint);
        }
        if(w<width)for(int i=0;i<40;i++)g.fill(w-40+i,0,w-39+i,height,((i*255/39)<<24)|0x060e11);
        double time=System.nanoTime()/1e9;
        for(int i=0;i<38;i++){
            double phase=(time*(.018+.003*(i%5))+i*.618)%1;
            int x=(int)(w*((i*.373)% .59)+4*Math.sin(time*.4+i)),y=(int)(height*(1-phase));
            g.fill(x,y,x+1,y+1,((int)(155*Math.sin(phase*Math.PI))<<24)|0xffce78);
        }
        text(g,Component.translatable("marches.title.name").getString(),top-29,scale*1.6f,0xffebce91);
        int y=top-12;
        for(int side:new int[]{-1,1}){
            int x=center+side*span/3;
            g.fill(center+side*6,y,x,y+1,0xff947946);
        }
        diamond(g,center,y,0xffedcd88);
        for(var entry:entries)entry.render(g,mx,my,delta);
    }
    private static void diamond(GuiGraphics g,int x,int y,int color){
        for(int i=-3;i<=3;i++)g.fill(x-3+Math.abs(i),y+i,x+4-Math.abs(i),y+i+1,color);
    }
    private final class Entry extends Button {
        Entry(int x,int y,int w,int h,Component label,Runnable action){
            super(x,y,w,h,label,b->action.run(),DEFAULT_NARRATION);
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
            boolean hot=active && isHoveredOrFocused();
            int y=getY()+getHeight()/2;
            if(hot){
                diamond(g,getX()+5,y,0xffe5bd74);
                diamond(g,getX()+getWidth()-5,y,0xffe5bd74);
            }
            text(g,getMessage().getString(),y,scale*(hot?1.08f:1),!active?0xff8a9291:hot?0xffffda86:0xffe0e1dc);
        }
    }
}
