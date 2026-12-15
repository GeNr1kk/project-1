package ru.middleearth.marches;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.ChestMenu;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import static java.lang.Math.*;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class BookScreen extends Screen {
    private static final int INK=0xffe1d8c6,RED=0xffd6af79,CREAM=0xfffff0d2,GOLD=0xffc39c69;
    private static final ResourceLocation PAPER=ResourceLocation.parse("marches:textures/gui/red_book.png");
    static final ResourceLocation FONT=ResourceLocation.parse("marches:book");
    final ChestMenu menu;
    float scale,x0,y0;
    @SubscribeEvent public static void open(ScreenEvent.Opening e){
        if(e.getNewScreen() instanceof ContainerScreen screen&&screen.getTitle().getContents() instanceof TranslatableContents t
                &&t.getKey().equals("marches.red_book"))e.setNewScreen(new BookScreen(screen.getMenu()));
    }
    BookScreen(ChestMenu menu){super(Component.literal("Алая книга"));this.menu=menu;}
    @Override protected void init(){
        scale=min(width/1280f,height/720f);x0=width*.5f-640*scale;y0=height*.5f-360*scale;
    }
    private String line(int n){
        var item=menu.getSlot(n).getItem();return item.isEmpty()?"":item.getHoverName().getString();
    }
    private int num(int n){try{return Integer.parseInt(line(n));}catch(NumberFormatException e){return 0;}}
    private void text(GuiGraphics g,String s,float x,float y,float w,float size,int color){
        if(s.isEmpty())return;
        var msg=Component.literal(s).withStyle(a->a.withFont(FONT));
        int length=font.width(msg);float f=min(size/10,w/max(length,1));
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(f,f,1);
        g.drawString(font,msg,-length/2,-4,color,false);g.pose().popPose();
    }
    private int buttonX(int index){
        int count=0,position=0;
        for(int i=0;i<3;i++)if(!line(18+i).isEmpty()){
            count++;if(i<index)position++;
        }
        return 926+(position*2-count+1)*71;
    }
    private int hit(double x,double y){
        x=(x-x0)/scale;y=(y-y0)/scale;
        if(abs(x-1207)<23&&abs(y-62)<22)return 40;
        for(int i=0;i<4;i++)if(abs(x-(337+i*202))<98&&abs(y-42)<24)return i;
        for(int i=0;i<7;i++)if(abs(x-355)<211&&abs(y-(211+i*48))<23)return 4+i;
        for(int i=0;i<3;i++)if(!line(18+i).isEmpty()&&abs(x-buttonX(i))<68&&abs(y-532)<23)return 18+i;
        if(abs(y-551)<22){
            if(abs(x-218)<59)return 21;
            if(abs(x-492)<59)return 22;
        }
        return -1;
    }
    private void send(int n){
        if(n>=0&&!line(n).isEmpty()&&minecraft.gameMode!=null&&minecraft.player!=null&&minecraft.player.containerMenu==menu)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,n);
    }
    @Override public boolean mouseClicked(double x,double y,int b){
        int n=hit(x,y);
        if(b==1||n==40)onClose();else if(b==0)send(n);
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(vertical!=0)send(vertical>0?21:22);
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==256||key==69||TreeKeys.BOOK.matches(key,scan)){onClose();return true;}
        if(key==263||key==262){send((num(23)+(key==263?3:1))%4);return true;}
        if(key==265||key==264){send(Math.clamp(num(24)+(key==265?3:5),4,10));return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public void onClose(){if(minecraft.player!=null)minecraft.player.closeContainer();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){}
    private void paragraph(GuiGraphics g,String s){
        var msg=Component.literal(s).withStyle(a->a.withFont(FONT));
        var lines=font.split(msg,227);
        float size=min(1.83f,6.9f/max(lines.size(),1));
        float y=310-(lines.size()-1)*6*size;
        for(var line:lines){
            g.pose().pushPose();g.pose().translate(926,y,0);g.pose().scale(size,size,1);
            g.drawString(font,line,-font.width(line)/2,-4,INK,false);g.pose().popPose();
            y+=12*size;
        }
    }
    private void rule(AstralCanvas a,int x,int y,int w){
        a.line(x-w,y,x+w,y,1,0x998e7052);
        a.star(x,y,7,RED);a.star(x-w,y,4,RED);a.star(x+w,y,4,RED);
    }
    private void seal(AstralCanvas a,int code){
        int story=code/10000-1,shade=code%10000/10,found=code%10;
        int jewel=switch(story){case 0->0xffb2ded2;case 1->0xffe2b27b;case 2->0xff97bde1;default->GOLD;};
        a.disk(926,191,49,0xff16131a,0x00050406);
        a.disk(926,191,38,0xff0a0c14,0xee231922);
        a.orbit(926,191,36,36,1,0xff916740);
        a.orbit(926,191,28,28,3,0xffbf8843);
        a.orbit(926,191,26,26,1,0xffffdf9d);
        for(int i=0;i<24;i++){
            double angle=Math.PI*i/12;
            float x=(float)Math.cos(angle),y=(float)Math.sin(angle);
            a.line(926+30*x,191+30*y,926+34*x,191+34*y,1.8f,i*100<24*shade?0xffe24736:GOLD);
        }
        for(int i=0;i<3;i++){
            int x=926+(i-1)*13;
            a.star(x,191,i==1?13:6,i<found?jewel:0xff715947);
        }
        for(int side:new int[]{-1,1}){
            a.line(926+side*40,191,926+side*122,191,1,GOLD);
            for(int n=0;n<3;n++)a.star(926+side*(54+26*n),191,7-n,iColor(found,n,jewel));
        }
    }
    private int iColor(int found,int n,int jewel){return n<found?jewel:0xff725335;}
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        int hover=hit(mx,my),tab=num(23),chosen=num(24);
        g.fill(0,0,width,height,0xff07070b);
        g.pose().pushPose();g.pose().translate(x0,y0,0);g.pose().scale(scale,scale,1);
        g.blit(PAPER,0,0,1280,720,0,0,2560,1440,2560,1440);
        var a=new AstralCanvas(g,false);a.begin();
        for(int i=0;i<4;i++){
            int x=337+i*202;
            a.panel(x,42,197,45,10,GOLD,i==tab?0xff531721:i==hover?0xff41202a:0xff161419);
            a.star(x-78,42,i==tab?9:4,GOLD);a.star(x+78,42,i==tab?9:4,GOLD);
        }
        a.disk(1207,62,19,0xff70212d,0xff260e14);
        a.line(1200,55,1214,69,2,CREAM);a.line(1200,69,1214,55,2,CREAM);
        if(num(36)>0)seal(a,num(36));
        rule(a,355,174,173);rule(a,355,572,168);
        if(num(37)>0){
            a.panel(926,290,400,290,12,0xff866744,0xff12131a);
            a.disk(926,290,143,0xff36333a,0xff12131a);
            a.orbit(926,290,128,128,1,0xff655139);
            a.orbit(926,290,122,122,1,0xff514432);
            for(int i=0;i<16;i++)a.star(926+128*(float)cos(i*PI/8),290+128*(float)sin(i*PI/8),i%4==0?6:3,GOLD);
        }else{rule(a,926,360,184);rule(a,926,442,184);}
        for(int i=0;i<7;i++){
            if(line(4+i).isEmpty())break;
            int y=211+48*i;
            if(i==chosen||i+4==hover)a.panel(355,y,418,44,10,0xff996c48,i==chosen?0xff531925:0x465c4241);
            a.star(167,y,7,i==chosen?GOLD:RED);
            a.line(162,y+24,548,y+24,1,0x547a685b);
        }
        for(int i=0;i<3;i++)if(!line(18+i).isEmpty())
            a.panel(buttonX(i),532,136,44,9,0xff94714b,hover==18+i?0xff81303b:i==0?0xff581d28:0xff231d24);
        a.end();
        for(int i=0;i<4;i++)text(g,line(i),337+i*202,42,142,21,i==tab?CREAM:GOLD);
        text(g,"Алая книга",355,129,355,36,RED);
        text(g,line(32),355,156,340,16,INK);
        for(int i=0;i<7;i++){
            text(g,line(i+4),297,211+i*48,230,20,i==chosen?CREAM:INK);
            text(g,line(i+11),484,211+i*48,116,16,i==chosen?GOLD:RED);
        }
        text(g,line(21),218,551,110,18,RED);text(g,line(22),492,551,110,18,RED);
        text(g,line(33),355,551,90,17,INK);
        text(g,line(35).isEmpty()?"Путевые записи":("Осталось   "+line(35)),355,596,323,17,RED);
        text(g,line(25),926,122,365,29,RED);
        if(num(37)>0){
            LegendFigures.preview(g,num(37)-1);
            text(g,line(27),926,454,414,18,INK);
        }else{text(g,line(26),926,255,398,20,RED);paragraph(g,line(27));}
        text(g,line(28),926,386,410,22,RED);text(g,line(29),926,416,416,19,INK);
        text(g,line(30),926,476,405,19,INK);
        for(int i=0;i<3;i++)text(g,line(18+i),buttonX(i),532,122,17,CREAM);
        text(g,line(31),926,575,386,17,INK);
        text(g,line(34),926,600,393,18,RED);
        g.pose().popPose();
    }
}
