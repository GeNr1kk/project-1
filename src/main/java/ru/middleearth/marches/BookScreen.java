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
    private static final int INK=0xffe1d8c6,RED=0xffdad5cc,CREAM=0xfff8f5ef,GOLD=0xffb9aa8d;
    private static final ResourceLocation PAPER=ResourceLocation.parse("marches:textures/gui/north_atlas.png");
    static final ResourceLocation FONT=ResourceLocation.parse("marches:book");
    final ChestMenu menu;
    float scale,x0,y0;
    boolean options, expanded;
    private boolean reading(){
        return !expanded && line(43).isEmpty() && num(23)==0 && num(36)==0 && num(37)==0;
    }
    private void page(GuiGraphics g,int hover){
        g.fill(42,76,452,641,0xd0141415);
        text(g,line(25),247,145,366,40,CREAM);
        g.fill(75,179,414,180,0x70928e84);
        var lines=font.split(Component.literal(line(27)).withStyle(a->a.withFont(FONT)),165);
        float f=min(2f,124f/max(1,lines.size()*12));
        float y=200;
        for(var row:lines){
            g.pose().pushPose();g.pose().translate(77,y,0);g.pose().scale(f,f,1);
            g.drawString(font,row,0,0,INK,false);g.pose().popPose();y+=12*f;
        }
        int pos=361;
        for(int n:new int[]{28,29,30,31}){
            if(line(n).isEmpty())continue;
            g.fill(76,pos-7,90,pos+7,INK);g.fill(77,pos-6,89,pos+6,0xff1d1e1f);
            var rows=font.split(Component.literal(line(n)).withStyle(a->a.withFont(FONT)),181);
            float size=min(1.7f,3.25f/max(1,rows.size()));
            float top=pos-(rows.size()-1)*6*size;
            for(var row:rows){
                g.pose().pushPose();g.pose().translate(105,top,0);g.pose().scale(size,size,1);
                g.drawString(font,row,0,-4,n==28?CREAM:INK,false);g.pose().popPose();
                top+=12*size;
            }
            pos+=43;
        }
        for(int i=0;i<3;i++)text(g,line(18+i),123+124*i,552,116,18,hover==18+i?CREAM:GOLD);
        text(g,"Оглавление   ›",247,603,310,21,hover==45?CREAM:INK);
    }
    private static final int[] FOOT={39,41,42,44};
    private static int footX(int i){return 346+196*i;}
    private static int settingX(int i){return i<6?260+152*i:412+152*(i-6);}
    private static int settingY(int i){return i<6?611:561;}
    private void chart(AstralCanvas a){
        var parts=line(38).split(",");
        if(parts.length!=2)return;
        float dx=Float.parseFloat(parts[0]),dz=Float.parseFloat(parts[1]);
        float size=max(1,max(abs(dx)/147f,abs(dz)/71f));
        float x=926+dx/size,y=262+dz/size;
        a.panel(926,262,394,196,14,0xffa18051,0xff12151b);
        for(int i=-4;i<=4;i++)a.line(926+i*40,174,926+i*40,350,1,0x343f696b);
        for(int i=-2;i<=2;i++)a.line(746,262+i*40,1106,262+i*40,1,0x343f696b);
        a.orbit(926,262,68,68,1,0xff61523f);
        a.orbit(926,262,38,38,1,0xff544938);
        for(int i=0;i<12;i++){
            float f=i/12f,h=f+.045f;
            a.line(926+(x-926)*f,262+(y-262)*f,926+(x-926)*h,262+(y-262)*h,2,GOLD);
        }
        a.star(926,262,9,0xff88d7db);a.star(x,y,12,0xffffb558);
        a.star(x,y,5,0xffa52f37);
    }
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
        if(reading()){
            if(abs(y-603)<22&&abs(x-247)<184)return 45;
            for(int i=0;i<3;i++)if(abs(y-552)<20&&abs(x-123-i*124)<61)return 18+i;
            return -1;
        }
        if(abs(y-661)<22)for(int i=0;i<4;i++)if(abs(x-footX(i))<92)return FOOT[i];
        if(options){
            for(int i=0;i<MarchHud.OPTIONS.length;i++)
                if(abs(y-settingY(i))<22&&abs(x-settingX(i))<74)return 50+i;
            if(y>=530&&y<636)return -1;
        }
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
        if(b==1||n==40){if(options)options=false;else if(!line(42).isEmpty()&&n!=40)send(42);else onClose();}
        else if(b==0){
            if(n==45)expanded=true;
            else if(n==44)options=!options;
            else if(n>=50)MarchHud.cycle(n-50);
            else{options=false;send(n);if(n>=4&&n<=10&&line(43).isEmpty()&&num(23)==0)expanded=false;}
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(vertical!=0)send(vertical>0?21:22);
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(key==256&&expanded&&!options&&line(43).isEmpty()&&num(23)==0){expanded=false;return true;}
        if(key==256&&options){options=false;return true;}
        if(key==259&&!line(42).isEmpty()){send(42);return true;}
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
        if(reading()){page(g,hover);g.pose().popPose();return;}
        g.fill(127,92,582,628,0xdf131416);
        g.fill(696,92,1154,628,0xdf131416);
        var a=new AstralCanvas(g,false);a.begin();
        for(int i=0;i<4;i++){
            int x=337+i*202;
            a.panel(x,42,197,45,10,GOLD,i==tab?0xff3b3b39:i==hover?0xff3d4043:0xff161419);
            a.star(x-78,42,i==tab?9:4,GOLD);a.star(x+78,42,i==tab?9:4,GOLD);
        }
        a.disk(1207,62,19,0xff343538,0xff260e14);
        a.line(1200,55,1214,69,2,CREAM);a.line(1200,69,1214,55,2,CREAM);
        if(num(36)>0)seal(a,num(36));
        boolean map=!line(38).isEmpty();
        if(map)chart(a);
        for(int i=0;i<4;i++)if(i==3||!line(FOOT[i]).isEmpty()){
            int x=footX(i);
            a.panel(x,661,186,40,8,GOLD,hover==FOOT[i]?0xff424546:0xff1c151a);
            a.star(x-76,661,6,GOLD);a.star(x+76,661,6,GOLD);
        }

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
            if(i==chosen||i+4==hover)a.panel(355,y,418,44,10,0xff996c48,i==chosen?0xff454440:0x465c4241);
            a.star(167,y,7,i==chosen?GOLD:RED);
            a.line(162,y+24,548,y+24,1,0x547a685b);
        }
        for(int i=0;i<3;i++)if(!line(18+i).isEmpty())
            a.panel(buttonX(i),532,136,44,9,0xff94714b,hover==18+i?0xff484849:i==0?0xff37393b:0xff231d24);
        a.end();
        for(int i=0;i<4;i++)text(g,line(i),337+i*202,42,142,21,i==tab?CREAM:GOLD);
        for(int i=0;i<4;i++)text(g,i==3?"Интерфейс":line(FOOT[i]),footX(i),661,137,19,CREAM);
        text(g,line(43).isEmpty()?"Алая книга":line(43),355,129,355,36,RED);
        text(g,line(32),355,156,340,16,INK);
        for(int i=0;i<7;i++){
            text(g,line(i+4),297,211+i*48,230,20,i==chosen?CREAM:INK);
            text(g,line(i+11),484,211+i*48,116,16,i==chosen?GOLD:RED);
        }
        text(g,line(21),218,551,110,18,RED);text(g,line(22),492,551,110,18,RED);
        text(g,line(33),355,551,90,17,INK);
        if(!options)text(g,line(35).isEmpty()?"Путевые записи":("Осталось   "+line(35)),355,596,323,17,RED);
        text(g,line(25),926,122,365,29,RED);
        if(map){
            text(g,"С",926,178,22,15,CREAM);text(g,"Ю",926,346,22,15,GOLD);
            text(g,"З",744,262,22,15,GOLD);text(g,"В",1108,262,22,15,GOLD);
        }else if(num(37)>0){
            LegendFigures.preview(g,num(37)-1);
            text(g,line(27),926,454,414,18,INK);
        }else{text(g,line(26),926,255,398,20,RED);paragraph(g,line(27));}
        text(g,line(28),926,386,410,22,RED);text(g,line(29),926,416,416,19,INK);
        text(g,line(30),926,476,405,19,INK);
        for(int i=0;i<3;i++)text(g,line(18+i),buttonX(i),532,122,17,CREAM);
        text(g,line(31),926,575,386,17,INK);
        if(!options)text(g,line(34),926,600,393,18,RED);
        else {
            g.fill(132,506,1148,636,0xff151619);
            text(g,"Атмосфера",640,521,240,18,GOLD);
            for(int i=0;i<MarchHud.OPTIONS.length;i++){
            int y=settingY(i);
            g.fill(settingX(i)-73,y-22,settingX(i)+73,y+22,hover==50+i?0xff424546:0xff242529);
            text(g,MarchHud.OPTIONS[i],settingX(i),y-10,128,15,GOLD);
            text(g,MarchHud.VALUES[i][MarchHud.prefs[i]],settingX(i),y+9,128,17,CREAM);
            }
        }
        g.pose().popPose();
    }
}
