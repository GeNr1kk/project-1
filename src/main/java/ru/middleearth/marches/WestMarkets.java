package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import org.millenaire.building.SpecialPoint;
import org.millenaire.village.Village;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Realm.Good.*;
import static ru.middleearth.marches.MinasCity.point;
import static ru.middleearth.marches.WestRoad.*;
import static ru.middleearth.marches.Workplaces.*;

final class WestMarkets {
    private static final BlockPos GRAIN_PLOT=new BlockPos(701,72,-313), LEAF_PLOT=new BlockPos(720,71,-330);
    private static final BlockPos TAP=new BlockPos(691,72,-360), INN=new BlockPos(13511,66,559);
    private static final BlockPos BREW=INN.offset(2,0,1), BAR=INN.offset(6,0,1);
    static List<String> rooms(String id){
        return HOBBITON.equals(id)?List.of("wheat_croft","leaf_garden","green_tap"):List.of("brewery","east_road_inn");
    }
    static void bind(Village v,String id){
        var places=HOBBITON.equals(id)?List.of(GRAIN_PLOT,LEAF_PLOT,TAP):List.of(BREW,BAR);
        for(int i=0;i<places.size();i++){
            String room=rooms(id).get(i);
            var p=places.get(i);
            MinasCity.bindRoom(v,AtlasVillages.room(id,room),id+"/"+room,p,List.of(
                point(i==places.size()-1?SpecialPoint.SELLING_POS:SpecialPoint.CRAFTING_POS,p)));
        }
    }
    private static boolean clear(ServerLevel l,Realm r,BlockPos p,int height){
        if(!l.hasChunkAt(p)||Scenery.claimed(r,p,null)||!l.getBlockState(p.below()).is(Blocks.GRASS_BLOCK))return false;
        for(int h=0;h<height;h++){
            var b=l.getBlockState(p.above(h));
            if(!b.isAir()&&(h>0||!b.is(Blocks.SHORT_GRASS)&&!BuiltInRegistries.BLOCK.getKey(b.getBlock()).toString().equals("lotr:grass_short")))return false;
        }
        return true;
    }
    private static boolean garden(ServerLevel l,Realm r,boolean grain){
        var center=grain?GRAIN_PLOT:LEAF_PLOT;
        var pipe=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("lotr:wild_pipeweed"));
        if(!grain&&pipe==Blocks.AIR)return false;
        int radius=grain?2:1;
        for(var p:BlockPos.betweenClosed(center.offset(-2,0,-radius),center.offset(2,0,radius)))
            if(!clear(l,r,p,2)||!l.getBlockState(p.below(2)).is(Blocks.DIRT))return false;
        for(var p:BlockPos.betweenClosed(center.offset(-2,0,-radius),center.offset(2,0,radius))){
            if(grain){
                l.setBlock(p,Blocks.AIR.defaultBlockState(),2);
                if(p.equals(center)){
                    l.setBlock(p.below(),Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED,true),3);
                    continue;
                }
                l.setBlock(p.below(),Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7),3);
                l.setBlock(p,Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE,4),3);
            }else l.setBlock(p,pipe.defaultBlockState(),3);
        }
        return true;
    }
    private static boolean crop(ServerLevel l,BlockPos center,boolean grain){
        int radius=grain?2:1,n=0;
        var type=grain?Blocks.WHEAT:BuiltInRegistries.BLOCK.get(ResourceLocation.parse("lotr:wild_pipeweed"));
        for(var p:BlockPos.betweenClosed(center.offset(-2,0,-radius),center.offset(2,0,radius)))
            if(l.getBlockState(p).is(type))n++;
        return n>=(grain?12:7);
    }
    private static void put(ServerLevel l,int x,int y,int z,Block b){
        l.setBlock(INN.offset(x,y,z),b.defaultBlockState(),3);
    }
    private static boolean tavern(ServerLevel l,Realm r){
        for(int x=0;x<=8;x++)for(int z=0;z<=6;z++)if(!clear(l,r,INN.offset(x,0,z),7))return false;
        for(int x=0;x<=8;x++)for(int z=0;z<=6;z++){
            put(l,x,-1,z,Blocks.SPRUCE_PLANKS);
            put(l,x,0,z,Blocks.AIR);
            boolean side=x==0||x==8,front=z==0||z==6;
            int roof=3+Math.min(z,6-z);
            if(side||front)for(int y=0;y<(side?roof:3);y++){
                if(z==6&&x==4&&y<2)continue;
                boolean post=side&&(front||z==3)||front&&(x==3||x==5);
                Block b=post?Blocks.STRIPPED_DARK_OAK_LOG:y==0?Blocks.STONE_BRICKS:
                    y==1&&((front&&(x==1||x==2||x==6||x==7))||side&&z%2==1)?Blocks.GLASS_PANE:
                    y==2?Blocks.DARK_OAK_PLANKS:Blocks.WHITE_TERRACOTTA;
                put(l,x,y,z,b);
            }
            if(z==3)put(l,x,roof,z,Blocks.DARK_OAK_SLAB);
            else l.setBlock(INN.offset(x,roof,z),Blocks.DARK_OAK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING,z<3?Direction.SOUTH:Direction.NORTH),3);
        }
        for(int x=1;x<8;x++)put(l,x,3,3,Blocks.STRIPPED_SPRUCE_LOG);
        for(int x:new int[]{2,6}){
            l.setBlock(INN.offset(x,2,3),Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true),3);
            put(l,x,0,4,Blocks.OAK_FENCE);put(l,x,1,4,Blocks.SPRUCE_PRESSURE_PLATE);
            for(int dx:new int[]{-1,1})l.setBlock(INN.offset(x+dx,0,4),Blocks.SPRUCE_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING,dx<0?Direction.WEST:Direction.EAST),3);
        }
        put(l,1,0,1,Blocks.WATER_CAULDRON);put(l,2,0,1,Blocks.BREWING_STAND);put(l,3,0,1,Blocks.BARREL);
        put(l,5,0,1,Blocks.SMOKER);put(l,6,0,1,Blocks.BARREL);put(l,7,0,1,Blocks.BARREL);
        return true;
    }
    private static void job(Town t,Resident v,ServerLevel l,BlockPos at,BlockPos fixture){
        if(!safe(l,at)||!v.employer.isEmpty())return;
        if(place(at).equals(v.workplace)&&place(fixture).equals(v.fixture))return;
        v.workplace=place(at);v.fixture=place(fixture);
        v.fixtureBlock=BuiltInRegistries.BLOCK.getKey(l.getBlockState(fixture).getBlock()).toString();
        t.linked=false;
    }
    static void visit(ServerLevel l,Marches.Ledger d,Town t){
        boolean hob=HOBBITON.equals(t.id);
        int old=t.westBuilt,disabled=t.westDisabled;
        var bar=hob?TAP:BAR;
        if(!l.hasChunkAt(bar))return;
        if(hob){
            if(!l.hasChunkAt(GRAIN_PLOT)||!l.hasChunkAt(LEAF_PLOT))return;
            if((t.westBuilt&1)==0&&garden(l,d.realm,true))t.westBuilt|=1;
            if((t.westBuilt&2)==0&&garden(l,d.realm,false))t.westBuilt|=2;
            if((t.westBuilt&4)==0&&safe(l,TAP)&&safe(l,TAP.south())&&!Scenery.claimed(d.realm,TAP,null)
                &&l.setBlock(TAP,Blocks.BARREL.defaultBlockState(),3))t.westBuilt|=4;
            t.westDisabled=(crop(l,GRAIN_PLOT,true)?0:1)|(crop(l,LEAF_PLOT,false)?0:2);
        }else{
            if(t.westBuilt==0&&tavern(l,d.realm))t.westBuilt=5;
            t.westDisabled=l.getBlockState(BREW).is(Blocks.BREWING_STAND)?0:1;
        }
        if((t.westBuilt&4)==0||!l.getBlockState(bar).is(Blocks.BARREL)||!safe(l,bar.south()))t.westDisabled|=4;
        else if(!place(bar.south()).equals(t.inn)){
            t.inn=place(bar.south());t.innDoor=place(hob?bar.south(2):INN.offset(4,0,7));
            t.innSeats=null;t.linked=false;
        }
        for(var v:t.residents){
            if(v.id.equals("west_"+t.id+"_host")&&(t.westDisabled&4)==0)job(t,v,l,bar.south(),bar);
            if(v.job.equals("brewer")&&(t.westDisabled&1)==0)job(t,v,l,BREW.south(),BREW);
            if(v.job.equals("grower")&&(t.westDisabled&2)==0)job(t,v,l,LEAF_PLOT.north(2),LEAF_PLOT.north());
        }
        if(!t.linked||old!=t.westBuilt||disabled!=t.westDisabled)d.setDirty();
    }
    static void draw(TownWindow w,ServerPlayer p,Town t,Realm r){
        require(town(t.id),"Вернитесь в Хоббитон или Бри.");
        var h=r.towns.get(HOBBITON);var b=r.towns.get(BREE);
        require(h!=null&&b!=null,"Поселения ещё не зарегистрированы.");
        var c=r.citizen(p.getStringUUID());
        w.icon(4,Items.GOLD_NUGGET,"Западный тракт · "+(open(r)?"открыт":"закрыт")+" · "+c.coins+" серебра",null);
        for(var g:List.of(LEAF,ALE)){
            int slot=g==LEAF?11:15;
            var item=Marches.item(g.item);
            w.icon(slot,item,"Купить · "+g.label+" · "+FateMenu.quote(p,c,t,t.quote(g,c.skill,true,r.hour))+" · остаток "+t.get(g),()->w.transact(r,g,true));
            w.icon(slot+9,item,"Продать · "+g.label+" · "+t.quote(g,c.skill,false,r.hour),()->w.transact(r,g,false));
        }
        w.icon(13,Items.BELL,t.fairUntil>r.hour?"Ярмарка · осталось "+t.fairStock+" · 12 серебра":"Ярмарки · день 3 в Хоббитоне, день 7 в Бри",
            t.fairUntil>r.hour?()->w.command("fair"):null);
        w.icon(28,Items.WHEAT,"Хоббитон · зерно "+h.sheaves+" · лист "+h.leaves,null);
        w.icon(30,Items.BARREL,"Трактир · "+(t.inn==null?"ожидает посещения":pos(t.inn).toShortString()),null);
        w.icon(32,Items.BREWING_STAND,"Бри · эль "+b.brewed+" · партия "+b.brewBatch+" · ещё "+Math.max(0,b.brewDue-r.hour)+" ч",null);
        w.icon(34,Items.CRAFTING_TABLE,t.westDisabled==0?"Дворы работают":"Проверьте посадки и оборудование",null);
        for(var g:List.of(LEAF,GRAIN,ALE)){
            var j=r.trips.stream().filter(q->q.westTrade&&q.good==g).min(Comparator.comparingInt(q->q.end)).orElse(null);
            int hour=g==LEAF?10:g==GRAIN?12:16;
            w.icon(hour==10?37:hour==12?40:43,Items.CHEST_MINECART,g.label+" · "+hour+" ч"+(j==null?"":" · №"+j.id+" прибудет через "+(j.end-r.hour)+" ч"),()->w.navigate(TownWindow.Page.TRIPS));
        }
        w.link(47,TownWindow.Page.TRADE,Items.EMERALD);w.link(51,TownWindow.Page.WORK,Items.SMITHING_TABLE);
    }
}
