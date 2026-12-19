package ru.middleearth.marches;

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
import net.neoforged.neoforge.client.event.*;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class FateScreen extends Screen {
    private static final ResourceLocation PAGES=ResourceLocation.parse("marches:textures/gui/origin.png");
    private static final ResourceLocation BOOK=ResourceLocation.parse("marches:book");
    static void pattern(Spellcraft.Pattern event){
        var l=Minecraft.getInstance().level;
        if(l==null)return;
        var p=l.getEntity(event.source());var target=l.getEntity(event.target());
        if(p==null||target==null)return;
        var particle=switch(event.school()){
            case 0->net.minecraft.core.particles.ParticleTypes.END_ROD;
            case 1->net.minecraft.core.particles.ParticleTypes.HEART;
            case 2->net.minecraft.core.particles.ParticleTypes.FLAME;
            case 3->net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER;
            case 4->net.minecraft.core.particles.ParticleTypes.CLOUD;
            default->net.minecraft.core.particles.ParticleTypes.SOUL;
        };
        var origin=p.getEyePosition();
        var delta=target.getBoundingBox().getCenter().subtract(origin);
        int count=event.radius()>0?32:24;
        for(int i=0;i<count;i++){
            double angle=i*2*Math.PI/count;
            var v=event.radius()>0?p.position().add(event.radius()*Math.cos(angle),.45,event.radius()*Math.sin(angle)):
                origin.add(delta.scale((i+1.0)/count));
            l.addParticle(particle,v.x,v.y,v.z,0,.01,0);
        }
    }
    private static Spellcraft.Cast cast;
    private static long castTime;
    private final ChestMenu menu;
    private final boolean rumor;
    private Button roll,back;
    private int left,right,w;
    private long began;
    static void receive(Spellcraft.Cast packet){cast=packet;castTime=System.nanoTime();}
    @SubscribeEvent public static void hud(RenderGuiEvent.Post event){
        var mc=Minecraft.getInstance();
        if(cast==null)return;
        float seconds=(System.nanoTime()-castTime)/1e9f;
        if(seconds>2.25f||mc.player==null){cast=null;return;}
        if(mc.options.hideGui||mc.screen!=null)return;
        var spell=Lore.Art.values()[cast.spell()];
        var check=new Check(cast.face(),cast.bonus(),spell.dc);
        var g=event.getGuiGraphics();
        float t=Math.min(1,seconds/.6f);
        int x=g.guiWidth()-85,y=g.guiHeight()/2-12;
        Icosahedron.draw(g,x,y-(int)(Math.sin(t*Math.PI)*9),20,t,check.face(),check.passed());
        g.drawCenteredString(mc.font,spell.title,x,y-38,0xffffdda0);
        if(t==1){
            g.drawCenteredString(mc.font,check.sum(),x,y+22,0xffffedc3);
            g.drawCenteredString(mc.font,check.outcome(),x,y+33,check.passed()?0xff93ffbb:0xffff9983);
        }
    }
    @SubscribeEvent public static void open(ScreenEvent.Opening event){
        if(event.getNewScreen() instanceof ContainerScreen screen && screen.getTitle().getContents() instanceof TranslatableContents t
                && (t.getKey().equals("marches.haggle")||t.getKey().equals("marches.rumor")))
            event.setNewScreen(new FateScreen(screen.getMenu(),t.getKey()));
    }
    FateScreen(ChestMenu menu,String key){
        super(Component.literal(key.equals("marches.rumor")?"Слухи":"Торг"));
        this.menu=menu;rumor=key.equals("marches.rumor");
    }
    private void click(int slot){
        if(minecraft.gameMode!=null&&minecraft.player!=null&&minecraft.player.containerMenu==menu)
            minecraft.gameMode.handleInventoryMouseClick(menu.containerId,slot,0,ClickType.PICKUP,minecraft.player);
    }
    @Override protected void init(){
        left=Math.round(width*.32f);right=width-left;w=Math.round(width*.254f);
        roll=addRenderableWidget(new Choice(left,"Бросить D20",10));
        back=addRenderableWidget(new Choice(right,rumor?"Закрыть":"К торговцу",11));
    }
    private String line(int slot){
        var stack=menu.getSlot(slot).getItem();return stack.isEmpty()?"":stack.getHoverName().getString();
    }
    private void label(GuiGraphics g,String str,int x,float y,float size,int color){
        var text=Component.literal(str).withStyle(s->s.withFont(BOOK));
        int length=font.width(text);
        float scale=Math.min(height*size,(w-4f)/Math.max(1,length));
        g.pose().pushPose();g.pose().translate(x,Math.round(height*y),0);g.pose().scale(scale,scale,1);
        g.drawString(font,text,-length/2,-4,color,false);g.pose().popPose();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        g.blit(PAGES,0,0,width,height,0,0,1672,941,1672,941);
        int face=menu.getSlot(2).getItem().getCount();
        if(face>0&&began==0)began=System.nanoTime();
        float t=face==0?0:Math.min(1,(System.nanoTime()-began)/650000000f);
        roll.active=face==0&&!line(0).isEmpty();
        back.active=face==0||t==1;
        label(g,title.getString(),left,.18f,.007f,0xff762814);
        label(g,line(1),left,.32f,.0047f,0xff372012);
        label(g,line(0),left,.43f,.0045f,0xff762814);
        label(g,rumor?"Проницательность":"Красноречие",right,.18f,.006f,0xff762814);
        label(g,rumor?"Повтор через 20 с":"Скидка 15%  ·  на 20 — 25%",left,.56f,.0037f,0xff604326);
        boolean ok=!line(5).isEmpty();
        if(t==1&&rumor)label(g,line(6),left,.64f,.004f,0xff762814);
        Icosahedron.draw(g,right,Math.round(height*.395f),Math.min(w/3,height/8),t,face==0?19:face,ok);
        if(t==1)label(g,line(4),right,.56f,.004f,0xff432713);
        if(t==1||face==0)label(g,line(3),right,.64f,.0046f,ok?0xff16553a:0xff852811);
        super.render(g,mx,my,delta);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft.player!=null)minecraft.player.closeContainer();}
    private final class Choice extends Button{
        Choice(int x,String name,int slot){
            super(x-w/2,Math.round(FateScreen.this.height*.72f),w,FateScreen.this.height/10,Component.literal(name),
                b->FateScreen.this.click(slot),DEFAULT_NARRATION);
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float delta){
            int x=getX(),y=getY();
            g.fill(x,y,x+width,y+height,active?(isHoveredOrFocused()?0xff96391b:0xff702213):0x336b451b);
            g.renderOutline(x,y,width,height,0xffb98846);
            label(g,getMessage().getString(),x+width/2,.77f,.0045f,active?0xffffedbd:0xff775634);
        }
    }
}
