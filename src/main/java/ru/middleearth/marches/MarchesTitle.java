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
    private static final ResourceLocation DESK=ResourceLocation.parse("marches:textures/gui/dusk.png");
    private final List<Entry> entries=new ArrayList<>();
    private static final ResourceLocation BOOK=ResourceLocation.parse("marches:book");
    private int center,top,span,deskWidth;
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
        // Crop the left edge on narrow screens so the page and hitboxes stay aligned.
        deskWidth=Math.max(width,Math.round(height*1672f/941f));
        span=Math.min(width-8,Math.round(deskWidth*.226f));
        center=Math.max(span/2+4,width-Math.round(deskWidth*.167f));
        int count=actions.size()+1;
        int step=Math.round(height*.635f/count);
        top=Math.round(height*.535f)-step*count/2;
        scale=step*.055f;
        addEntry(Component.translatable("marches.title.new"),step,()->CreateWorldScreen.openFresh(minecraft,this));
        for(Button b:actions){
            Component label=switch(key(b)){
                case "menu.singleplayer" -> Component.translatable("marches.title.load");
                case "menu.online" -> Component.literal("Realms");
                case "narrator.button.language" -> Component.translatable("options.language");
                case "narrator.button.accessibility","options.accessibility" -> Component.translatable("marches.title.access");
                default -> b.getMessage();
            };
            if(label.getString().equals(Component.translatable("options.accessibility").getString()))
                label=Component.translatable("marches.title.access");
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
        var title=Component.literal(s).withStyle(style->style.withFont(BOOK));
        int length=font.width(title);
        size=Math.min(size,(span-14f)/Math.max(1,length));
        g.pose().pushPose();
        g.pose().translate(center,y,0);
        g.pose().scale(size,size,1);
        g.drawString(font,title,-length/2,-4,color,false);
        g.pose().popPose();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        g.blit(DESK,width-deskWidth,0,deskWidth,height,0,0,1672,941,1672,941);
        text(g,Component.translatable("marches.title.name").getString(),Math.round(height*.144f),height*.008f,0xff682616);
        int y=Math.round(height*.199f);
        for(int side:new int[]{-1,1}){
            int x=center+side*span/3;
            g.fill(center+side*6,y,x,y+1,0xff946231);
        }
        diamond(g,center,y,0xff823616);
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
                diamond(g,getX()+5,y,0xff94280f);
                diamond(g,getX()+getWidth()-5,y,0xff94280f);
            }
            text(g,getMessage().getString(),y,scale*(hot?1.08f:1),!active?0xff846c56:hot?0xff9a230c:0xff372012);
        }
    }
}
