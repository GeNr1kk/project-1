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
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class OriginScreen extends Screen {
    private static final List<String> PEOPLES=List.of("Человек","Хоббит","Гном","Эльф","Орк");
    private static final ResourceLocation PAGES=ResourceLocation.parse("marches:textures/gui/origin.png");
    private static final ResourceLocation BOOK=ResourceLocation.parse("marches:book");
    private final ChestMenu menu;
    private int race,selected=-1,left,right,span,step;
    private static final int WINE=0xff832111,INK=0xff362012,GOLD=0xff946231;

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
        left=Math.round(width*.32f);
        right=width-left;
        span=Math.round(width*.28f);
        step=Math.round(height*.087f);
        int top=Math.round(height*.233f);
        for(int i=0;i<PEOPLES.size();i++){
            int index=i;
            addRenderableWidget(new Tile(left,top+i*step,span,PEOPLES.get(i),race==i,()->{
                if(race!=index){race=index;selected=-1;rebuildWidgets();}
            }));
        }
        int row=0;
        for(int i=0;i<Origins.ALL.size();i++){
            var choice=Origins.ALL.get(i);
            if(!choice.race().equals(PEOPLES.get(race)))continue;
            int slot=i;
            addRenderableWidget(new Tile(right,top+step*row++,span,choice.label(),selected==slot,()->{
                selected=slot;rebuildWidgets();
            }));
        }
        Button start=addRenderableWidget(new Tile(right,Math.round(height*.752f),span*3/4,"Начать путь",true,()->{
            if(selected>=0 && minecraft.gameMode!=null && minecraft.player!=null && minecraft.player.containerMenu==menu)
                minecraft.gameMode.handleInventoryMouseClick(menu.containerId,selected,0,ClickType.PICKUP,minecraft.player);
        }));
        start.active=selected>=0;
    }
    private void ink(GuiGraphics g,String label,int x,int y,int limit,float scale,int color){
        var text=Component.literal(label).withStyle(style->style.withFont(BOOK));
        int length=font.width(text);
        scale=Math.min(scale,limit/(float)Math.max(1,length));
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale,scale,1);
        g.drawString(font,text,-length/2,-4,color,false);
        g.pose().popPose();
    }
    private void rule(GuiGraphics g,int x,int y){
        for(int d:new int[]{-1,1})g.fill(x+d*5,y,x+d*span/3,y+1,GOLD);
        for(int j=-2;j<=2;j++)g.fill(x-2+Math.abs(j),y+j,x+3-Math.abs(j),y+j+1,WINE);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        g.blit(PAGES,0,0,width,height,0,0,1672,941,1672,941);
        for(int x:new int[]{left,right}){
            ink(g,x==left?"Народ":"Фракция",x,Math.round(height*.146f),span*3/4,height*.0069f,WINE);
            rule(g,x,Math.round(height*.202f));
            rule(g,x,Math.round(height*.704f));
        }
        String place="Выберите фракцию";
        if(selected>=0){
            var lore=menu.getSlot(selected).getItem().get(DataComponents.LORE);
            place=lore!=null&&!lore.lines().isEmpty()?lore.lines().getFirst().getString():Origins.ALL.get(selected).label();
        }
        ink(g,"Место старта",left,Math.round(height*.758f),span,height*.0035f,GOLD);
        ink(g,place,left,Math.round(height*.814f),span*4/5,height*.0046f,INK);
        super.render(g,mx,my,delta);
        var error=menu.getSlot(53).getItem();
        if(!error.isEmpty()){
            int y=height/2;
            g.fill(width/8,y-15,width*7/8,y+15,0xff492016);
            g.drawWordWrap(font,error.getHoverName(),width/8+6,y-10,width*3/4-12,0xffffe4bc);
        }
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft.player!=null)minecraft.player.closeContainer();}

    private final class Tile extends Button {
        private final boolean chosen;
        Tile(int center,int y,int w,String label,boolean chosen,Runnable action){
            super(center-w/2,y,w,OriginScreen.this.step,Component.literal(label),b->action.run(),DEFAULT_NARRATION);
            this.chosen=chosen;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
            int x=getX(),y=getY(),w=getWidth(),h=getHeight();
            boolean hot=active&&isHoveredOrFocused();
            boolean start=y>OriginScreen.this.height*.7f;
            if(start||chosen||hot){
                int fill=start?(active?(hot?0xff982e18:0xff702213):0x26734a27):chosen?0x28a04613:0x148b511c;
                g.fill(x,y+1,x+w,y+h-1,fill);
                g.renderOutline(x,y+1,w,h-2,start&&active?0xffbe8e46:0x99845521);
            }
            ink(g,getMessage().getString(),x+w/2,y+h/2,w-8,h*.055f,
                !active?0xff795c40:start?0xffffe4ac:chosen||hot?WINE:INK);
        }
    }
}
