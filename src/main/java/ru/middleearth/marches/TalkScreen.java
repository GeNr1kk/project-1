package ru.middleearth.marches;

import java.util.ArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class TalkScreen extends Screen {
    static final ResourceLocation BOOK=ResourceLocation.parse("marches:book");
    private final ChestMenu menu;
    private final Reply[] choices=new Reply[3];
    private boolean more,details;
    private int actor=-1;
    @SubscribeEvent public static void open(ScreenEvent.Opening e){
        if(e.getNewScreen() instanceof ContainerScreen s&&s.getTitle().getContents() instanceof TranslatableContents t
            &&t.getKey().equals("marches.screen.talk"))e.setNewScreen(new TalkScreen(s.getMenu()));
    }
    @SubscribeEvent public static void hideSpeaker(RenderLivingEvent.Pre<?,?> e){
        if(Minecraft.getInstance().screen instanceof TalkScreen talk&&talk.actor==e.getEntity().getId())e.setCanceled(true);
    }
    private TalkScreen(ChestMenu m){super(Component.literal("Разговор"));menu=m;}
    private String line(int n){var item=menu.getSlot(n).getItem();return item.isEmpty()?"":item.getHoverName().getString();}
    private Component styled(String s){return Component.literal(s).withStyle(st->st.withFont(BOOK));}
    private void send(int slot){
        if(minecraft.player!=null&&minecraft.gameMode!=null&&minecraft.player.containerMenu==menu)
            minecraft.gameMode.handleInventoryMouseClick(menu.containerId,slot,0,ClickType.PICKUP,minecraft.player);
    }
    private boolean previousHud;
    @Override public void added(){
        super.added();
        var settings=Minecraft.getInstance().options;
        previousHud=settings.hideGui;settings.hideGui=true;
    }
    @Override public void removed(){
        Minecraft.getInstance().options.hideGui=previousHud;
        super.removed();
    }
    @Override protected void init(){
        int small=width/8,foot=height*96/100;
        extra=addRenderableWidget(new Reply(width-small-3,foot,small,height-foot,()->{if(more)send(49);else if(line(33).isEmpty()&&line(34).isEmpty())send(49);else more=true;}));
        again=addRenderableWidget(new Reply(3,foot,small,height-foot,()->send(22)));again.setMessage(Component.literal("Ещё слово"));
        info=addRenderableWidget(new Reply(small+5,foot,small,height-foot,()->details=true));info.setMessage(Component.literal("О жителе"));
        int step=width*25/100,h=Math.max(13,height/13);
        for(int i=0;i<3;i++){
            int n=i;
            choices[i]=addRenderableWidget(new Reply(width/2+(i-1)*step-step/2,height*91/100-h/2,step,h,()->answer(n)));
        }
    }
    private boolean guide(){return !line(20).isEmpty();}
    private void answer(int n){
        if(details){details=false;return;}
        if(more){
            if(n==2)more=false;
            else if(n==0){if(!line(33).isEmpty())send(33);else send(49);}
            else if(!line(34).isEmpty())send(34);else send(49);
            return;
        }
        if(n==2){onClose();return;}
        if(guide()){send(n==0?24:22);return;}
        send(n==0?25:24);
    }
    private void text(GuiGraphics g,String s,int x,int y,int max,float size,int tint){
        var label=styled(s);
        int w=font.width(label);float k=Math.min(size,max/(float)Math.max(1,w));
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(k,k,1);
        g.drawString(font,label,-w/2,-4,tint,false);g.pose().popPose();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        if(line(4).isEmpty())return;
        if(actor<0&&!line(48).isEmpty())try{actor=Integer.parseInt(line(48));}catch(NumberFormatException ignored){}
        int mid=width/2,y=height*72/100;
        g.fillGradient(0,0,width,y,0x18081220,0x44061018);
        g.fillGradient(0,y,width,height,0xcd080f18,0xf305080e);
        g.fill(width/22,y,width-width/22,y+1,0xffa8b6c2);
        int w=width*32/100;
        MenuArt.plaque(g,2,mid-w/2,y-height/28,w,height/14);
        text(g,line(4),mid,y,w*79/100,height*.0045f,0xfff3ebda);
        String say=line(53).isEmpty()?line(guide()?20:22):line(53);
        if(details){
            var facts=new ArrayList<String>();
            for(int n:new int[]{1,10,12,14,19,28,37})if(!line(n).isEmpty())facts.add(line(n));
            say=String.join(" · ",facts);
        }
        float size=height*.0051f;
        var parts=font.split(styled(say),(int)(width*.86/size));
        while(parts.size()*size*11>height*.098&&size>.28f){size*=.92f;parts=font.split(styled(say),(int)(width*.86/size));}
        float cy=height*.81f-(parts.size()-1)*size*5.5f;
        for(var part:parts){
            g.pose().pushPose();g.pose().translate(mid,cy,0);g.pose().scale(size,size,1);
            g.drawString(font,part,-font.width(part)/2,-4,0xfff7f0e2,false);g.pose().popPose();cy+=11*size;
        }
        String[] labels=details?new String[]{"","Назад",""}:more?new String[]{line(33),line(34).isEmpty()?line(49):line(34),"Назад"}:
            guide()?new String[]{line(24),line(22),"Уйти"}:new String[]{"Слухи и поручения","О дороге · d20","Уйти"};
        for(int i=0;i<3;i++){choices[i].visible=!labels[i].isEmpty();choices[i].setMessage(Component.literal(labels[i]));}
        extra.setMessage(Component.literal(more||line(33).isEmpty()&&line(34).isEmpty()?"Город":"Ещё"));
        extra.visible=!details;again.visible=!details&&!guide();info.visible=!details&&!line(12).isEmpty();
        super.render(g,mx,my,partial);
    }
    private Reply extra,again,info;
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft.player!=null)minecraft.player.closeContainer();}
    private final class Reply extends Button {
        Reply(int x,int y,int w,int h,Runnable a){super(x,y,w,h,Component.empty(),b->a.run(),DEFAULT_NARRATION);}
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
            boolean hot=isHoveredOrFocused();
            MenuArt.plaque(g,hot?3:2,getX()+1,getY(),width-2,height);
            text(g,getMessage().getString(),getX()+width/2,getY()+height/2,width*79/100,height*.057f,hot?0xffffffff:0xffe6e2d9);
        }
    }
}