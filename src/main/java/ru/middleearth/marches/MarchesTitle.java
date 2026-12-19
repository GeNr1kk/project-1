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
    private static final ResourceLocation DESK=ResourceLocation.parse("marches:textures/gui/westfall.png");
    private final List<Entry> entries=new ArrayList<>();
    private static final ResourceLocation BOOK=ResourceLocation.parse("marches:book");
    private int center,top,span;
    private float scale;

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public static void open(ScreenEvent.Opening event) {
        var screen=event.getNewScreen();
        if(screen!=null && (screen.getClass()==TitleScreen.class || screen instanceof lotr.modern.client.gui.LotrTitleScreen)
                && !Minecraft.getInstance().isDemo()) event.setNewScreen(new MarchesTitle());
    }

    private boolean more;
    @Override protected void init() {
        super.init();
        List<Button> actions=new ArrayList<>();
        for(var child:children())if(child instanceof Button b&&!key(b).equals("title.credits"))actions.add(b);
        clearWidgets();entries.clear();
        center=width/2;
        span=Math.round(Math.min(width*.67f,height*.83f));
        var play=actions.stream().filter(b->key(b).equals("menu.singleplayer")).findFirst();
        var quit=actions.stream().filter(b->key(b).equals("menu.quit")).findFirst();
        if(!more){
            int step=Math.max(12,Math.round(height*.088f));
            top=Math.round(height*.56f);
            scale=step*.066f;
            addEntry(Component.literal("Продолжить"),step,()->play.ifPresent(Button::onPress)).active=play.isPresent()&&play.get().active;
            addEntry(Component.literal("Новая игра"),step,()->CreateWorldScreen.openFresh(minecraft,this));
            addEntry(Component.literal("Настройки"),step,()->{more=true;rebuildWidgets();});
            addEntry(Component.literal("Выход"),step,()->quit.ifPresentOrElse(Button::onPress,minecraft::stop));
            return;
        }
        actions.removeIf(b->key(b).equals("menu.singleplayer")||key(b).equals("menu.quit"));
        actions.sort(Comparator.comparingInt(b->key(b).equals("menu.options")?0:1));
        int step=Math.max(10,Math.round(height*.72f/(actions.size()+1)));
        top=(height-step*(actions.size()+1))/2;
        scale=step*.062f;
        for(Button b:actions){
            Component label=switch(key(b)){
                case "menu.online" -> Component.literal("Realms");
                case "narrator.button.language" -> Component.translatable("options.language");
                case "narrator.button.accessibility","options.accessibility" -> Component.translatable("marches.title.access");
                default -> b.getMessage();
            };
            Entry entry=addEntry(label,step,b::onPress);
            entry.active=b.active;entry.setTooltip(b.getTooltip());
        }
        addEntry(Component.literal("Назад"),step,this::back);
    }
    private void back(){more=false;rebuildWidgets();}
    @Override public boolean keyPressed(int k,int scan,int mods){
        if(more&&k==256){back();return true;}
        return super.keyPressed(k,scan,mods);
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
        g.blit(DESK,0,0,width,height,0,0,1672,941,1672,941);
        if(more)g.fill(0,0,width,height,0xa008090e);
        for(var entry:entries)entry.render(g,mx,my,delta);
    }
    private final class Entry extends Button {
        Entry(int x,int y,int w,int h,Component label,Runnable action){
            super(x,y,w,h,label,b->action.run(),DEFAULT_NARRATION);
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
            boolean hot=active&&(isHoveredOrFocused()||(!more&&entries.getFirst()==this&&entries.stream().noneMatch(Entry::isHoveredOrFocused)));
            int w=hot?span:span*88/100;
            MenuArt.plaque(g,hot?1:0,center-w/2,getY()+1,w,getHeight()-2);
            text(g,getMessage().getString(),getY()+getHeight()/2,scale*(hot?1.05f:1),!active?0xff918576:hot?0xffffebc1:0xffecca8d);
        }
    }
}
