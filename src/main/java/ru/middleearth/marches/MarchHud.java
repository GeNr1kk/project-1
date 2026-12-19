package ru.middleearth.marches;

import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import static net.neoforged.neoforge.client.gui.VanillaGuiLayers.*;
import static java.lang.Math.*;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class MarchHud {
    private static final int GOLD=0xffbb935c,EDGE=0xff614837,IVORY=0xfff5dfb3,DARK=0xed100e14;
    static final String[] OPTIONS={"Стиль","Масштаб","Компас","Подсказки","Эффекты","Босс","Колокол","Музыка таверн","Дым труб","Объявления"};
    static final String[][] VALUES={{"Странник","Скрыт","Обычный"},{"100%","115%","130%","85%"},{"Вкл","Выкл"},{"Вкл","Выкл"},{"Вкл","Выкл"},{"Вкл","Выкл"},
        {"50%","75%","100%","Выкл","25%"},{"50%","75%","100%","Выкл","25%"},{"Вкл","Выкл"},{"Вкл","Выкл"}};
    private static final Path file=Path.of("config","marches-hud.properties");
    static final int[] prefs=new int[OPTIONS.length];
    static {
        if(Files.isRegularFile(file))try(var reader=Files.newBufferedReader(file)){
            var q=new Properties();q.load(reader);
            for(int i=0;i<prefs.length;i++)prefs[i]=Math.clamp(Integer.parseInt(q.getProperty("setting"+i,"0")),0,VALUES[i].length-1);
        }catch(Exception ignored){Arrays.fill(prefs,0);}
    }
    static void cycle(int i){
        prefs[i]=(prefs[i]+1)%VALUES[i].length;
        var q=new Properties();
        for(int n=0;n<prefs.length;n++)q.setProperty("setting"+n,""+prefs[n]);
        try{Files.createDirectories(file.getParent());try(var w=Files.newBufferedWriter(file)){q.store(w,"LOTR+ HUD");}}
        catch(java.io.IOException ex){com.mojang.logging.LogUtils.getLogger().warn("HUD settings read only",ex);}
    }
    private static boolean active(){
        var mc=Minecraft.getInstance();
        return mc.player!=null&&mc.gameMode!=null&&!mc.options.hideGui&&!mc.player.isSpectator()&&prefs[0]!=2;
    }
    private static float scale(int w,int h){
        float factor=switch(prefs[1]){case 1->1.15f;case 2->1.3f;case 3->.85f;default->1f;};
        return min(factor*w/512f,min((w-12)/300f,h/260f));
    }
    private static void frame(GuiGraphics g,int x,int y,int w,int h){
        g.fill(x-1,y-1,x+w+1,y+h+1,EDGE);
        g.fill(x,y,x+w,y+h,DARK);
        g.fill(x+2,y,x+w-2,y+1,GOLD);
        g.fill(x-2,y+h/2-1,x+1,y+h/2+2,GOLD);
        g.fill(x+w-1,y+h/2-1,x+w+2,y+h/2+2,GOLD);
    }
    private static void bar(GuiGraphics g,int x,int y,int w,float now,float cap,int color){
        int length=round(w*Math.clamp(now/max(1,cap),0f,1f));
        g.fill(x,y,x+w,y+2,0x66090808);
        if(length>0)g.fill(x,y,x+length,y+2,color);
    }
    private static void hotbar(GuiGraphics g,float size){
        var mc=Minecraft.getInstance();
        var inventory=mc.player.getInventory();
        g.pose().pushPose();
        g.pose().translate(g.guiWidth()/2f,g.guiHeight(),0);
        g.pose().scale(size,size,1);
        for(int i=0;i<=9;i++){
            var item=i==9?mc.player.getOffhandItem():inventory.getItem(i);
            if(i==9&&item.isEmpty())break;
            int x=i==9?-135:(i-4)*27;
            if(!item.isEmpty()){
                g.renderItem(item,x-8,-35);
                g.renderItemDecorations(mc.font,item,x-8,-35);
            }
            boolean selected=i==inventory.selected;
            g.fill(x-10,-15,x+10,selected?-13:-14,selected?0xfffaf8ef:0xb3b3afa8);
        }
        g.pose().popPose();
    }
    private static void peaks(GuiGraphics g){
        for(int x=0;x<24;x++){
            int y=min(abs(x-8)+3,abs(x-15))+1;
            g.fill(x,y,x+1,y+2,0xffe6e4dc);
            if(x>=12&&x<20)g.fill(x,6+abs(x-15),x+1,7+abs(x-15),0xffe6e4dc);
        }
    }
    private static void label(GuiGraphics g,String title,int x,int y,int color,int limit){
        var f=Minecraft.getInstance().font;
        float size=min(1f,limit/(float)max(1,f.width(title)));
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(size,size,1);
        g.drawCenteredString(f,title,0,0,color);g.pose().popPose();
    }
    @SubscribeEvent public static void layer(RenderGuiLayerEvent.Pre e){
        if(!active())return;
        var layer=e.getName();var mc=Minecraft.getInstance();var p=mc.player;
        if(layer.equals(EFFECTS)){
            if(prefs[4]!=0||prefs[0]==1)e.setCanceled(true);
            else if(!p.getActiveEffects().isEmpty()){
                var g=e.getGuiGraphics();int good=0,bad=0;
                for(var fx:p.getActiveEffects())if(fx.showIcon()){if(fx.getEffect().value().isBeneficial())good++;else bad++;}
                int y=mc.isDemo()?17:2;
                for(int row=0;row<2;row++)for(int i=1;i<=(row==0?good:bad);i++){
                    int x=g.guiWidth()-25*i;
                    g.fill(x,y+row*26+23,x+23,y+row*26+25,row==0?GOLD:0xffaa4641);
                }
            }
            return;
        }
        if(layer.equals(HOTBAR)){
            e.setCanceled(true);
            if(prefs[0]==1)return;
            var g=e.getGuiGraphics();
            hotbar(g,scale(g.guiWidth(),g.guiHeight()));
            return;
        }
        if(mc.gameMode.getPlayerMode()==GameType.CREATIVE||p.isPassenger())return;
        if(layer.equals(PLAYER_HEALTH)||layer.equals(FOOD_LEVEL)||layer.equals(AIR_LEVEL)||layer.equals(ARMOR_LEVEL)||
           layer.equals(EXPERIENCE_BAR)||layer.equals(EXPERIENCE_LEVEL))e.setCanceled(true);
    }
    @SubscribeEvent public static void render(RenderGuiEvent.Post e){
        if(!active()||prefs[0]!=0)return;
        var mc=Minecraft.getInstance();var p=mc.player;var g=e.getGuiGraphics();
        int w=g.guiWidth(),h=g.guiHeight();float s=scale(w,h);
        g.pose().pushPose();g.pose().translate(14*s,12*s,0);g.pose().scale(s,s,1);
        if(mc.gameMode.getPlayerMode()!=GameType.CREATIVE&&!p.isPassenger()){
            peaks(g);
            bar(g,29,0,80,p.getHealth(),p.getMaxHealth(),0xffad4944);
            bar(g,29,6,66,p.getFoodData().getFoodLevel(),20,0xff749261);
            bar(g,29,12,51,p.getArmorValue(),max(20,p.getArmorValue()),0xff6487a7);
            int meter=Duel.meter(p);
            int charge=((meter>>13)&127)-1;
            if(charge>=0){
                boolean ready=charge==100&&(meter&(3<<20))==0;
                int color=ready?0xffffd489:0xff8ba8cc;
                bar(g,29,36,80,charge,100,color);
                label(g,""+charge,14,33,color,25);
            }
            if((meter&127)<100||(meter&384)!=0){
                bar(g,29,30,80,meter&127,100,(meter&128)!=0?0xffa82d26:(meter&256)!=0?0xff897a61:0xffc4a86b);
                if((meter&128)!=0)label(g,"Срыв",14,27,0xfff29575,26);
            }
            if(p.getAbsorptionAmount()>0)bar(g,29,2,80,p.getAbsorptionAmount(),p.getMaxHealth(),0xffd4b762);
            if(p.getAirSupply()<p.getMaxAirSupply())bar(g,29,18,51,p.getAirSupply(),p.getMaxAirSupply(),0xff79c2dd);
            if(p.isShiftKeyDown()){
                bar(g,29,24,80,p.experienceProgress,1,0xffb7be98);
                label(g,"Ур. "+p.experienceLevel,14,21,IVORY,26);
            }
        }
        g.pose().popPose();
        if(mc.screen!=null||mc.getDebugOverlay().showDebugScreen())return;
        if(prefs[2]==0){
            int bearing=Math.floorMod(round(p.getYRot()+180),360);
            int x=w/2,r=min(w/5,x-round(125*s)-8);
            if(r<32)r=32;
            int y=max(15,round(18*s));
            g.fill(x-r,y,x+r,y+1,0x99dfdfda);
            for(int i=0;i<16;i++){
                float d=net.minecraft.util.Mth.wrapDegrees(i*22.5f-bearing);
                if(abs(d)>96)continue;
                int u=x+round(d*r/99);
                if(i%4==0)label(g,new String[]{"С","В","Ю","З"}[i/4],u,y-10,0xffeae6de,9);
                else g.fill(u,y-1,u+1,y+2,0x99dfdfda);
            }
            for(int i=0;i<round(3*s);i++)g.fill(x-i,y+i,x+i+1,y+i+1,0xffeeeae3);
        }
        if(prefs[3]==0&&p.isShiftKeyDown()){
            boolean actor=mc.hitResult instanceof EntityHitResult hit&&hit.getEntity() instanceof net.minecraft.world.entity.Mob;
            String tip=actor&&p.getMainHandItem().isEmpty()?"ПКМ · проверить карманы  /  риск кражи":"Тихий шаг";
            label(g,tip,w/2,h/2+15,IVORY,w-30);
        }
    }
    @SubscribeEvent public static void boss(CustomizeGuiOverlayEvent.BossEventProgress e){
        if(!active())return;
        e.setCanceled(true);
        if(prefs[5]!=0||prefs[0]==1)return;
        var g=e.getGuiGraphics();var b=e.getBossEvent();
        int x=e.getX(),y=e.getY()+(prefs[2]==0?39:0);
        frame(g,x,y,182,8);bar(g,x+3,y+2,176,b.getProgress(),1,0xff9d273a);
        label(g,b.getName().getString()+"  "+round(b.getProgress()*100)+"%",x+91,y-10,IVORY,200);
        e.setIncrement(23);
    }
}
