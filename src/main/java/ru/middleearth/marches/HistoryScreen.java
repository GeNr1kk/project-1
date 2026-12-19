package ru.middleearth.marches;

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
import static ru.middleearth.marches.Chronicle.*;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class HistoryScreen extends Screen {
    private static final ResourceLocation PAPER=ResourceLocation.parse("marches:textures/gui/past.png");
    private static final ResourceLocation BOOK=ResourceLocation.parse("marches:book");
    private static final int INK=0xffe4d8c4,WINE=0xffee967b,GOLD=0xffddb369,GREEN=0xffcad997,CREAM=0xffffe6b6;
    private static final String[] HEAD={"Предыстория","Достижения","Титулы"};
    private final ChestMenu menu;
    private int left,right,span,tab,selection,offset,asked=-1;
    private final Key[] rows=new Key[8];
    private Key action,prev,next;
    @SubscribeEvent public static void open(ScreenEvent.Opening e){
        if(e.getNewScreen() instanceof ContainerScreen s&&s.getTitle().getContents() instanceof TranslatableContents t
                &&t.getKey().equals("marches.history"))e.setNewScreen(new HistoryScreen(s.getMenu()));
    }
    private HistoryScreen(ChestMenu m){super(Component.literal("История героя"));menu=m;}
    private String line(int n){var item=menu.getSlot(n).getItem();return item.isEmpty()?"":item.getHoverName().getString();}
    private int num(int n){try{return Integer.parseInt(line(n));}catch(NumberFormatException e){return -1;}}
    private void click(int n){
        if(minecraft.gameMode!=null&&minecraft.player!=null&&minecraft.player.containerMenu==menu)
            minecraft.gameMode.handleInventoryMouseClick(menu.containerId,n,0,ClickType.PICKUP,minecraft.player);
    }
    private int y(double v){return (int)Math.round(height*v);}
    private Key key(int x,double cy,int width,double h,String text,int row,Runnable action){
        return addRenderableWidget(new Key(x,y(cy),width,y(h),text,row,action));
    }
    private void page(int i){
        tab=i;offset=0;asked=-1;
        selection=i==0?Math.max(0,num(0)):i==2?Math.max(0,num(3)):0;
    }
    @Override protected void init(){
        left=Math.round(width*.179f);right=Math.round(width*.511f);span=Math.round(width*.294f);
        int a=left-span/2,b=right-span/2;
        for(int i=0;i<8;i++){
            int j=i;
            rows[i]=key(a,.275+i*.059,span,.054,"",i,()->{
                selection=j+offset;asked=-1;
                if(tab==0&&num(0)<0)click(selection);
            });
        }
        prev=key(a,.705,span/3,.05,"Назад",-1,()->{offset=selection=0;});
        next=key(a+span*2/3,.705,span/3,.05,"Далее",-1,()->{offset=selection=6;});
        action=key(b,.712,span,.073,"",-1,()->{
            if(tab==0){
                if(num(6)==0)click(39);
                else if(num(0)>=0)click(num(2)==1?40:37);
                else if(asked==selection&&num(1)==selection){click(9);asked=-1;}
                else {asked=selection;click(selection);}
            }else if(tab==1){
                var deed=Deed.values()[selection];
                page(2);
                for(var t:Title.values())if(t.first==deed||t.second==deed)selection=t.ordinal();
            }
            else click(num(3)==selection?36:30+selection);
        });
        key(a,.822,span/2-1,.064,"Прошлое",-1,()->page(0));
        key(left+1,.822,span/2-1,.064,"Достижения",-1,()->page(1));
        key(b,.822,span/2-1,.064,"Титулы",-1,()->page(2));
        key(right+1,.822,span/2-1,.064,"К герою",-1,()->click(38));
    }
    private Component script(String s){return Component.literal(s).withStyle(st->st.withFont(BOOK));}
    private void ink(GuiGraphics g,String s,int x,int cy,int w,double size,int color){
        var text=script(s);int len=font.width(text);
        float scale=(float)Math.min(height*size,w/(double)Math.max(1,len));
        g.pose().pushPose();g.pose().translate(x,cy,0);g.pose().scale(scale,scale,1);
        g.drawString(font,text,-len/2,-4,color,false);g.pose().popPose();
    }
    private void note(GuiGraphics g,String s,double cy,int color){
        ink(g,s,right,y(cy),span,.00355,color);
    }
    private void para(GuiGraphics g,String s,double center,double area){
        float k=Math.min(height*.00365f,span/110f);
        var lines=font.split(script(s),(int)(span/k));
        while(lines.size()*11*k>height*area&&k>.25f){k*=.94f;lines=font.split(script(s),(int)(span/k));}
        int step=Math.round(11*k),cy=y(center)-step*(lines.size()-1)/2;
        for(var line:lines){
            g.pose().pushPose();g.pose().translate(right,cy,0);g.pose().scale(k,k,1);
            g.drawString(font,line,-font.width(line)/2,-4,INK,false);g.pose().popPose();cy+=step;
        }
    }
    private void rule(GuiGraphics g,int x,double at){
        int cy=y(at);g.fill(x-span/3,cy,x+span/3,cy+1,0xffb19364);
        for(int j=-2;j<=2;j++)g.fill(x-2+Math.abs(j),cy+j,x+3-Math.abs(j),cy+j+1,WINE);
    }
    private void row(int i,String text){rows[i].setMessage(Component.literal(text));}
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        g.blit(PAPER,0,0,width,height,0,0,1672,941,1672,941);
        if(line(7).isEmpty())return;
        ink(g,HEAD[tab],left,y(.128),span,.0064,CREAM);
        ink(g,line(7)+"  ·  "+num(8)+" / "+Deed.values().length,left,y(.189),span,.0037,GREEN);
        rule(g,left,.226);rule(g,right,.225);
        for(int i=0;i<8;i++){rows[i].visible=tab==0||i<6;rows[i].active=true;}
        prev.visible=next.visible=tab==1;prev.active=offset>0;next.active=offset==0;action.active=true;
        String heading,caption,button;
        if(tab==0){
            int chosen=num(0);
            if(chosen>=0)selection=chosen;
            for(var past:Past.values()){
                row(past.ordinal(),past.label);rows[past.ordinal()].active=chosen<0;
            }
            var p=Past.values()[selection];
            heading=p.label;caption=chosen<0?"Единственный выбор":"Моя история";
            para(g,p.story,.296,.114);
            note(g,"◆  "+p.strength,.392,GREEN);
                note(g,"+25% опыта за "+p.plus.label,.426,INK);
            note(g,"◆  "+p.weakness,.465,WINE);
                note(g,"−20% опыта за "+p.minus.label,.499,INK);
            if(chosen<0){
                note(g,"При выборе · "+itemName(p.gift)+" ×"+p.amount,.546,GOLD);
                para(g,p.promise,.602,.069);note(g,"Обещание · "+itemName(p.due)+" ×"+p.need,.66,INK);
                button=num(6)==0?"Выбрать родину":asked==selection&&num(1)==selection?"Подтвердить навсегда":"Выбрать";
            }else{
                para(g,p.promise,.555,.067);
                note(g,num(2)==1?"Обещание исполнено":itemName(p.due)+" · "+num(5)+" / "+p.need+" у рынка",.611,GREEN);
                note(g,num(2)==1?"Получено очко навыков":"Награда · опыт, доверие и очко навыков",.657,GOLD);
                button=num(2)==1?"Первые шаги":"Передать припасы";
            }
        }else if(tab==1){
            for(int i=0;i<6;i++){
                int id=i+offset;
                row(i,(num(10+id)>0?"◆  ":"◇  ")+Deed.values()[id].label);
            }
            ink(g,offset==0?"I / II":"II / II",left,y(.705),span/4,.0036,GOLD);
            var d=Deed.values()[selection];int day=num(10+selection);
            heading=d.label;caption=day>0?"Записано · день "+day:"Ещё впереди";
            para(g,d.task,.328,.14);
            int progress=day>0?d.goal:Math.min(d.goal,Math.max(0,num(22+selection)));
            note(g,progress+" / "+d.goal,.44,GREEN);
            int x=right-span/2;g.fill(x,y(.48),x+span,y(.493),0x55392113);
            g.fill(x,y(.48),x+span*progress/d.goal,y(.493),GREEN);
            for(var t:Title.values())if(t.first==d||t.second==d){
                note(g,"Титул · "+t.label,.57,GOLD);
                note(g,"Второе условие · "+(t.first==d?t.second:t.first).label,.628,INK);
            }
            button="Перейти к титулу";
        }else{
            for(var t:Title.values())row(t.ordinal(),(t.ordinal()==num(3)?"◆  ":num(34+t.ordinal())==1?"◇  ":"")+t.label);
            var t=Title.values()[selection];boolean on=num(3)==selection,available=num(34+selection)==1;
            heading=t.label;caption=on?"Ваш титул":available?"Титул открыт":"Требуются два достижения";
            para(g,t.effect,.316,.14);rule(g,right,.419);
            int i=0;
            for(var d:new Deed[]{t.first,t.second}){
                int day=num(10+d.ordinal());note(g,(day>0?"◆  ":"◇  ")+d.label,.478+.104*i,day>0?GREEN:WINE);
                note(g,d.task,.52+.104*i++,INK);
            }
            button=on?"Снять титул":available?"Носить титул":"Пока закрыто";action.active=available;
        }
        ink(g,heading,right,y(.13),span,.0061,CREAM);note(g,caption,.19,GOLD);
        action.setMessage(Component.literal(button));
        if(tab==0)note(g,line(4),.765,WINE);
        super.render(g,mx,my,delta);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft.player!=null)minecraft.player.closeContainer();}
    private final class Key extends Button{
        final int row;
        Key(int x,int cy,int w,int h,String label,int row,Runnable action){
            super(x,cy-h/2,w,h,Component.literal(label),b->action.run(),DEFAULT_NARRATION);this.row=row;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
            int x=getX(),y=getY();boolean hot=active&&isHoveredOrFocused(),pick=row>=0&&selection==row+offset;
            int tone=pick||hot?CREAM:INK;
            if(row>=0){
                MenuArt.plaque(g,pick?5:hot?3:4,x,y,width,height);
            }else{
                MenuArt.plaque(g,!active?2:this==HistoryScreen.this.action||hot?5:4,x,y,width,height);
                tone=active?CREAM:0xffad9c8b;
            }
            int shift=pick||this==HistoryScreen.this.action?width/18:0;
            ink(g,getMessage().getString(),x+width/2+shift,y+height/2,width*(shift==0?78:61)/100,row>=0?.0045:.0038,tone);
        }
    }
}
