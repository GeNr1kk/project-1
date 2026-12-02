package ru.middleearth.marches;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class OriginScreen extends Screen {
    private record People(String name,Item emblem,int color) {}
    private static final List<People> PEOPLES=List.of(
            new People("Человек",Items.IRON_SWORD,0xffebc675), new People("Хоббит",Items.WHEAT,0xffa6c77b),
            new People("Гном",Items.IRON_PICKAXE,0xffd79a65), new People("Эльф",Items.OAK_SAPLING,0xff81bab1),
            new People("Орк",Items.IRON_AXE,0xffdc8b78));
    private final ChestMenu menu;
    private int race, selected=-1, left, top, span;
    private static final int GOLD=0xffc6ad78, INK=0xffeee8d7;

    private static java.lang.ref.WeakReference<net.minecraft.client.multiplayer.ClientPacketListener> choosingSession=
            new java.lang.ref.WeakReference<>(null);

    @SubscribeEvent
    public static void open(ScreenEvent.Opening event) {
        var connection=Minecraft.getInstance().getConnection();
        if(connection!=null && choosingSession.get()==connection && event.getNewScreen()!=null
                && event.getNewScreen().getTitle().getContents() instanceof TranslatableContents nativeTitle
                && nativeTitle.getKey().equals("lotr.character.title")) {
            event.setCanceled(true);
            return;
        }
        if(event.getNewScreen() instanceof ContainerScreen chest
                && chest.getTitle().getContents() instanceof TranslatableContents text
                && text.getKey().equals("marches.screen.origin")) {
            choosingSession=new java.lang.ref.WeakReference<>(connection);
            event.setNewScreen(new OriginScreen(chest.getMenu(),chest.getTitle()));
        }
    }
    private OriginScreen(ChestMenu menu,Component title) {super(title);this.menu=menu;}

    @Override protected void init() {
        span=Math.min(402,width-16);
        left=(width-span)/2;
        top=(height-210)/2;
        var people=PEOPLES.get(race);
        int half=(span-28)/2;
        for(int i=0;i<PEOPLES.size();i++) {
            int index=i;
            var entry=PEOPLES.get(i);
            addRenderableWidget(new Tile(left+10,top+51+21*i,half,19,entry.name,entry.emblem,
                    race==i,entry.color,()->{race=index;selected=-1;rebuildWidgets();}));
        }
        int row=0;
        for(int i=0;i<Origins.ALL.size();i++) {
            var choice=Origins.ALL.get(i);
            if(!choice.race().equals(people.name)) continue;
            int slot=i;
            addRenderableWidget(new Tile(left+span-10-half,top+51+21*row++,half,19,choice.label(),
                    null,selected==slot,people.color,()->{selected=slot;rebuildWidgets();}));
        }
        Button start=addRenderableWidget(new Tile(left+span-116,top+176,106,24,"Начать путь",null,
                true,people.color,()->{
                    if(selected>=0 && minecraft.gameMode!=null && minecraft.player!=null && minecraft.player.containerMenu==menu)
                        minecraft.gameMode.handleInventoryMouseClick(menu.containerId,selected,0,ClickType.PICKUP,minecraft.player);
                }));
        start.active=selected>=0;
    }

    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float delta) {
        g.fillGradient(0,0,width,height,0xbb101d1c,0xe8131416);
        g.fillGradient(left,top,left+span,top+210,0xff22352f,0xff182823);
        g.renderOutline(left,top,span,210,GOLD);
        g.renderOutline(left+3,top+3,span-6,204,0xff586350);
        int motifWidth=Math.min(96,(span-font.width("Выбор происхождения")-42)/2);
        drawRange(g,left+10,top+29,motifWidth,false);
        drawRange(g,left+span-10-motifWidth,top+29,motifWidth,true);
        g.drawCenteredString(font,"Выбор происхождения",width/2,top+15,0xffffdf99);
        g.fill(left+12,top+32,left+span-12,top+33,0xff697454);
        g.drawString(font,"Народ",left+12,top+39,GOLD,false);
        g.drawString(font,"Фракция",left+span-10-(span-28)/2,top+39,GOLD,false);
        g.fill(left+10,top+163,left+span-10,top+164,0xff697454);
        g.drawString(font,"Место старта",left+12,top+174,GOLD,false);
        String place="Выберите фракцию";
        if(selected>=0) {
            var lore=menu.getSlot(selected).getItem().get(DataComponents.LORE);
            if(lore!=null && !lore.lines().isEmpty()) place=lore.lines().getFirst().getString();
        }
        g.drawString(font,font.plainSubstrByWidth(place,span-140),left+12,top+188,INK,false);
        super.render(g,mouseX,mouseY,delta);
        var error=menu.getSlot(53).getItem();
        if(!error.isEmpty()) {
            int y=top+135;
            g.fill(left+7,y,left+span-7,y+27,0xff3e2928);
            g.drawWordWrap(font,error.getHoverName(),left+12,y+3,span-24,0xffffccb9);
        }
    }
    // Screen.render invokes this after our panel is painted. Keep the lettering crisp.
    @Override public void renderBackground(GuiGraphics graphics,int mouseX,int mouseY,float delta) {}

    private static void drawRange(GuiGraphics g,int x,int baseline,int width,boolean mirror) {
        int[] heights={2,5,3,10,7,14,9,19,13,7,11,6,8,4,2};
        for(int i=0;i<width;i++) {
            double t=(double)i*(heights.length-1)/width;
            int segment=(int)t;
            int peak=(int)Math.round(heights[segment]+(heights[segment+1]-heights[segment])*(t-segment));
            int px=x+(mirror?width-1-i:i);
            g.fill(px,baseline-peak,px+1,baseline,0xff344a40);
            int ridge=heights[segment+1]>heights[segment]?0xffb29b68:0xff697e67;
            g.fill(px,baseline-peak,px+1,baseline-peak+1,ridge);
        }
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft.player!=null) minecraft.player.closeContainer();}

    private static final class Tile extends Button {
        final ItemStack icon;
        final boolean selected;
        final int color;
        Tile(int x,int y,int w,int h,String label,Item item,boolean selected,int color,Runnable action) {
            super(x,y,w,h,Component.literal(label),button->action.run(),DEFAULT_NARRATION);
            this.icon=item==null?ItemStack.EMPTY:new ItemStack(item);
            this.selected=selected;this.color=color;
        }
        @Override protected void renderWidget(GuiGraphics g,int mouseX,int mouseY,float delta) {
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            boolean focus=isHoveredOrFocused() && active;
            g.fill(x,y,x+w,y+h,!active?0xff29342e:focus?0xff496353:selected?0xff365749:0xff293d34);
            g.renderOutline(x,y,w,h,focus?INK:selected && active?color:0xff506456);
            if(selected && active) g.fill(x+1,y+2,x+3,y+h-2,color);
            if(!icon.isEmpty()) g.renderItem(icon,x+5,y+(h-16)/2);
            var font=Minecraft.getInstance().font;
            g.drawString(font,getMessage(),x+(icon.isEmpty()?(w-font.width(getMessage()))/2:25),
                    y+(h-8)/2,active?INK:0xff97a195,false);
        }
    }
}
