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
public final class CourtScreen extends Screen {
    static final int GOLD=0xffe1b477,BRASS=0xff897052,WHITE=0xfff0e5ce,SILVER=0xffbdbab3;
    static final ResourceLocation SKY=ResourceLocation.parse("marches:textures/gui/destiny/firmament.png");
    static final ResourceLocation FONT=ResourceLocation.parse("marches:book");
    final ChestMenu menu;
    float scale,x0,y0;
    @SubscribeEvent public static void open(ScreenEvent.Opening e){
        if(e.getNewScreen() instanceof ContainerScreen screen&&screen.getTitle().getContents() instanceof TranslatableContents t
                &&t.getKey().equals("marches.justice"))e.setNewScreen(new CourtScreen(screen.getMenu()));
    }
    CourtScreen(ChestMenu menu){super(Component.literal("Печати и правосудие"));this.menu=menu;}
    @Override protected void init(){
        scale=min(width/1160f,height/700f);x0=width*.5f-580*scale;y0=height*.5f-350*scale;
    }
    private String line(int n){
        var item=menu.getSlot(n).getItem();return item.isEmpty()?"":item.getHoverName().getString();
    }
    private int num(int n){try{return Integer.parseInt(line(n));}catch(NumberFormatException e){return 0;}}
    private void send(int n){
        if(!line(8+n).isEmpty()&&minecraft.gameMode!=null&&minecraft.player!=null&&minecraft.player.containerMenu==menu)
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,n);
    }
    private int hit(double x,double y){
        x=(x-x0)/scale;y=(y-y0)/scale;
        for(int i=0;i<6;i++)if(abs(x-(454+228*(i%3)))<109&&abs(y-(474+65*(i/3)))<27)return i;
        if(abs(x-1053)<23&&abs(y-91)<23)return 6;
        return -1;
    }
    @Override public boolean mouseClicked(double x,double y,int b){
        int n=hit(x,y);
        if(b==1||n==6)onClose();else if(b==0&&n>=0)send(n);
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(num(2)==1&&num(16)==0){
            if(key==263){send(0);return true;}
            if(key==262){send(1);return true;}
            if(key==257||key==335){send(2);return true;}
        }
        if(key==256||key==69){onClose();return true;}
        return super.keyPressed(key,scan,mods);
    }
    @Override public void onClose(){if(minecraft.player!=null&&num(2)!=5)minecraft.player.closeContainer();}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){}
    private void text(GuiGraphics g,String s,float x,float y,float w,float size,int color){
        if(s.isEmpty())return;
        var msg=Component.literal(s).withStyle(a->a.withFont(FONT));
        int length=font.width(msg);float f=min(size/10,w/max(length,1));
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(f,f,1);
        g.drawString(font,msg,-length/2,-4,color,false);g.pose().popPose();
    }
    private void dial(AstralCanvas a,float x,float y,boolean lock){
        a.disk(x,y,180,0x9a974412,0x00251d18);
        a.disk(x,y,123,0xff2c211b,0xff0e0e11);
        for(int r:new int[]{122,117,96,89,65})a.orbit(x,y,r,r,r==117?2:1,r==117?GOLD:BRASS);
        for(int i=0;i<60;i++){
            double rad=i*PI/30-PI/2;
            float u=(float)cos(rad),v=(float)sin(rad);
            int len=i%5==0?98:108;
            a.line(x+len*u,y+len*v,x+114*u,y+114*v,i%5==0?3:1,i%5==0?GOLD:BRASS);
            if(i%5==0)a.star(x+123*u,y+123*v,i%15==0?9:4,GOLD);
        }
        if(!lock)return;
        for(int slot:new int[]{15,14}){
            double rad=num(slot)*PI/6-PI/2;
            float u=(float)cos(rad),v=(float)sin(rad);
            if(slot==15){
                a.disk(x+103*u,y+103*v,39,0xeeff891c,0x00f97b0e);
                a.star(x+103*u,y+103*v,23,0xffffdb8a);
            }else{
                a.line(x-28*u,y-28*v,x+86*u,y+86*v,8,BRASS);
                a.line(x-28*u,y-28*v,x+86*u,y+86*v,3,WHITE);
                for(int d:new int[]{-1,1})a.line(x+85*u,y+85*v,x+57*u+11*v*d,y+57*v-11*u*d,4,WHITE);
                a.disk(x,y,16,0xfff9ca83,0xff8d4d26);a.disk(x,y,8,0xff382119,0xff1e1512);
            }
        }
    }
    private void scales(AstralCanvas a,float x,float y){
        a.line(x,y-55,x,y+49,5,GOLD);
        a.star(x,y-55,15,WHITE);
        a.line(x-55,y-26,x+55,y-26,4,GOLD);
        for(int d:new int[]{-1,1}){
            float cx=x+47*d;
            a.star(cx,y-26,9,GOLD);
            for(int s:new int[]{-1,1}){
                a.line(cx,y-26,cx+20*s,y+17,2,SILVER);
                a.line(cx+20*s,y+17,cx+9*s,y+30,4,GOLD);
                a.line(x,y+24,x+29*s,y+54,3,BRASS);
            }
            a.line(cx-20,y+17,cx+20,y+17,3,WHITE);
            a.line(cx-9,y+30,cx+9,y+30,4,GOLD);
        }
        a.line(x-31,y+54,x+31,y+54,5,GOLD);a.star(x,y-26,10,WHITE);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        g.blit(SKY,0,0,width,height,0,0,1920,1080,1920,1080);
        g.pose().pushPose();g.pose().translate(x0,y0,0);g.pose().scale(scale,scale,1);
        int page=num(2),hover=hit(mx,my),face=num(16);
        var a=new AstralCanvas(g,false);a.begin();
        a.panel(580,350,1056,596,41,BRASS,0xf40b0b0d);
        a.panel(580,350,1040,580,38,GOLD,0xee111013);
        a.panel(580,350,1024,564,34,0xff4c3d31,0xfb121113);
        for(int side:new int[]{-1,1}){
            float x=580+side*445;
            a.line(x,151,580+side*24,151,1.4f,BRASS);
            a.line(x,155,580+side*90,155,1,0xff544334);
            a.star(x,151,8,GOLD);a.star(580+side*24,151,5,WHITE);
        }
        a.star(580,151,13,GOLD);
        a.line(105,582,1055,582,1,BRASS);
        if(page!=5){a.line(1046,84,1060,98,2,GOLD);a.line(1060,84,1046,98,2,GOLD);}
        dial(a,220,325,page==1&&face==0);
        var item=menu.getSlot(20).getItem();
        if(face==0&&page!=1&&item.isEmpty())scales(a,220,325);
        for(int i=0;i<6;i++)if(!line(8+i).isEmpty()){
            int x=454+228*(i%3),y=474+65*(i/3);
            a.panel(x,y,218,52,12,i==hover?WHITE:BRASS,i==hover?0xff58381f:0xff271f1a);
            a.star(x-98,y,4,GOLD);a.star(x+98,y,4,GOLD);
        }
        a.end();
        if(face>0)Icosahedron.draw(g,220,325,73,1,face,num(19)==1);
        else if(!item.isEmpty()){
            g.pose().pushPose();g.pose().translate(172,277,0);g.pose().scale(6,6,1);g.renderItem(item,0,0);g.pose().popPose();
        }
        text(g,line(0),580,106,830,36,WHITE);
        text(g,line(1),689,197,650,21,GOLD);
        text(g,line(3),689,249,622,26,WHITE);
        text(g,line(4),689,298,636,20,SILVER);
        text(g,line(5),689,342,636,21,WHITE);
        text(g,line(6),689,387,620,19,GOLD);
        text(g,line(18),220,492,204,22,GOLD);
        if(page==1&&face==0)text(g,"←   Поворот   →",220,492,200,17,SILVER);
        for(int i=0;i<6;i++)text(g,line(8+i),454+228*(i%3),474+65*(i/3),184,18,hover==i?WHITE:GOLD);
        text(g,line(17),277,607,357,16,GOLD);
        text(g,line(7).isEmpty()?(page==5?"Приговор действует":"ПКМ · закрыть"):line(7),765,607,569,17,line(7).isEmpty()?SILVER:WHITE);
        g.pose().popPose();
    }
}
