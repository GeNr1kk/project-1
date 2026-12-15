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

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class HeroScreen extends Screen {
    private static final ResourceLocation PAGES=ResourceLocation.parse("marches:textures/gui/origin.png");
    private static final ResourceLocation BOOK=ResourceLocation.parse("marches:book");
    private static final int INK=0xff392113,WINE=0xff792518,GOLD=0xff935b29,GREEN=0xff215136,CREAM=0xffffe2ae;
    private final ChestMenu menu;
    private final Hero.Stat[] stats=Hero.Stat.values();
    private final Choice[] plus=new Choice[7],minus=new Choice[7];
    private Choice save,undo,tree,paths,history;
    private int left,right,span,selected;
    @SubscribeEvent public static void open(ScreenEvent.Opening e){
        if(e.getNewScreen() instanceof ContainerScreen s&&s.getTitle().getContents() instanceof TranslatableContents t
                &&t.getKey().equals("marches.hero"))e.setNewScreen(new HeroScreen(s.getMenu()));
    }
    private HeroScreen(ChestMenu m){super(Component.literal("Книга героя"));menu=m;}
    private int count(int slot){return menu.getSlot(slot).getItem().getCount();}
    private String line(int slot){
        var stack=menu.getSlot(slot).getItem();return stack.isEmpty()?"":stack.getHoverName().getString();
    }
    private int value(int slot){try{return Integer.parseInt(line(slot));}catch(NumberFormatException ex){return 0;}}
    private int added(int i){return Math.max(0,count(i+7)-1);}
    private int score(int i){return count(i)+added(i);}
    private int y(float v){return Math.round(height*v);}
    private void click(int n){
        if(n<14)selected=n%7;
        if(minecraft.gameMode!=null&&minecraft.player!=null&&minecraft.player.containerMenu==menu)
            minecraft.gameMode.handleInventoryMouseClick(menu.containerId,n,0,ClickType.PICKUP,minecraft.player);
    }
    @Override protected void init(){
        left=Math.round(width*.32f);right=width-left;span=Math.round(width*.274f);
        int x=left-span/2,w=span/8,h=y(.056f);
        for(int i=0;i<7;i++){
            int j=i,cy=y(.35f+.066f*i);
            addRenderableWidget(new Choice(x,cy,span*3/4-2,h,stats[i].title,()->selected=j,i));
            minus[i]=addRenderableWidget(new Choice(x+span-2*w,cy,w-1,h,"−",()->click(j+7),-1));
            plus[i]=addRenderableWidget(new Choice(x+span-w,cy,w,h,"+",()->click(j),-1));
        }
        undo=addRenderableWidget(new Choice(right-span/2,y(.641f),span*2/5,y(.067f),"Сбросить",()->click(15),-1));
        save=addRenderableWidget(new Choice(right-span/2+span*2/5+2,y(.641f),span*3/5-2,y(.067f),"Подтвердить",()->click(14),-1));
        history=addRenderableWidget(new Choice(left-span/2,y(.875f),span,y(.052f),"История героя",()->click(18),-1));
        tree=addRenderableWidget(new Choice(right-span/2,y(.789f),span/2-1,y(.07f),"Магия",()->click(16),-1));
        paths=addRenderableWidget(new Choice(right+1,y(.789f),span/2-1,y(.07f),"Пути",()->click(17),-1));
    }
    private Component script(String s){return Component.literal(s).withStyle(st->st.withFont(BOOK));}
    private void ink(GuiGraphics g,String s,int x,int cy,int w,float size,int color){
        var text=script(s);int length=font.width(text);
        float k=Math.min(height*size,w/(float)Math.max(1,length));
        g.pose().pushPose();g.pose().translate(x,cy,0);g.pose().scale(k,k,1);
        g.drawString(font,text,-length/2,-4,color,false);g.pose().popPose();
    }
    private void paragraph(GuiGraphics g,String s){
        float k=Math.min(height*.00345f,span/105f);
        var lines=font.split(script(s),(int)(span/k));
        while(lines.size()>4&&k>.4f){k*=.94f;lines=font.split(script(s),(int)(span/k));}
        int step=y(.044f),cy=y(.355f)-step*(lines.size()-1)/2;
        for(var line:lines){
            g.pose().pushPose();g.pose().translate(right,cy,0);g.pose().scale(k,k,1);
            g.drawString(font,line,-font.width(line)/2,-4,INK,false);g.pose().popPose();cy+=step;
        }
    }
    private void rule(GuiGraphics g,int x,float fy){
        int cy=y(fy);g.fill(x-span/3,cy,x+span/3,cy+1,GOLD);
        for(int i=-2;i<=2;i++)g.fill(x-2+Math.abs(i),cy+i,x+3-Math.abs(i),cy+i+1,WINE);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        g.blit(PAGES,0,0,width,height,0,0,1672,941,1672,941);
        if(count(21)==0)return;
        int level=count(21),xp=value(22),need=Hero.need(level),used=0;
        for(int i=0;i<7;i++)used+=added(i);
        int free=count(23)-1-used;
        ink(g,line(24),left,y(.128f),span*4/5,.0057f,WINE);
        ink(g,line(21),left,y(.192f),span,.0036f,INK);
        ink(g,"Уровень "+level+"   ·   "+(level==Hero.CAP?"Мастер":xp+" / "+need+" XP"),left,y(.251f),span,.0037f,GREEN);
        int x=left-span/2,cy=y(.288f),bar=Math.max(3,y(.012f));
        g.fill(x,cy,x+span,cy+bar,0x52673813);
        g.fill(x,cy,x+(level==Hero.CAP?span:span*xp/need),cy+bar,GREEN);
        g.renderOutline(x,cy,span,bar,GOLD);
        for(int i=0;i<7;i++){minus[i].active=added(i)>0;plus[i].active=free>0&&score(i)<Hero.MAX;}
        ink(g,"Свободно очков · "+free,left,y(.823f),span*4/5,.0041f,WINE);
        var stat=stats[selected];int race=count(14+selected)-1,mod=(score(selected)-10)/2;
        ink(g,stat.title,right,y(.135f),span*4/5,.0058f,WINE);
        ink(g,stat.ru,right,y(.197f),span,.0038f,GOLD);
        rule(g,right,.242f);paragraph(g,stat.description);
        ink(g,"Народ +"+race+"   ·   Вложено "+(score(selected)-10-race),right,y(.472f),span,.0035f,INK);
        String actual=switch(stat){
            case STRENGTH->"Урон +"+(mod+count(24)-1)*.5;
            case CONSTITUTION->"Здоровье +"+(mod*2+count(25)-1);
            case DEXTERITY->"Тайники · D20 + "+(2+mod+count(26)-1);
            case CHARISMA->"Торг · D20 + "+(2+mod+value(26));
            default->"Чары · D20 + "+(2+mod);
        };
        ink(g,actual,right,y(.534f),span,.0042f,GREEN);
        rule(g,right,.578f);
        ink(g,"Очки навыков · "+line(23),right,y(.727f),span,.00365f,INK);
        save.active=undo.active=used>0;tree.active=paths.active=history.active=used==0;
        super.render(g,mx,my,delta);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft.player!=null)minecraft.player.closeContainer();}
    private final class Choice extends Button{
        final int row;
        Choice(int x,int cy,int w,int h,String label,Runnable action,int row){
            super(x,cy-h/2,w,h,Component.literal(label),b->action.run(),DEFAULT_NARRATION);this.row=row;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
            int x=getX(),y=getY(),cy=y+height/2;
            boolean hot=active&&isHoveredOrFocused();
            if(row>=0){
                if(hot||row==selected)g.fill(x,y,x+width,y+height,row==selected?0x36873813:0x19713813);
                ink(g,getMessage().getString(),x+width*3/8,cy,width*7/10,.00395f,row==selected?WINE:INK);
                ink(g,""+score(row),x+width*7/8,cy,width/5,.00415f,added(row)>0?GREEN:WINE);
            }else{
                g.fill(x,y,x+width,y+height,active?(hot?GREEN:WINE):0x1c753616);
                g.renderOutline(x,y,width,height,0x99935827);
                ink(g,getMessage().getString(),x+width/2,cy,width-4,.0038f,active?CREAM:0xff826341);
            }
        }
    }
}
