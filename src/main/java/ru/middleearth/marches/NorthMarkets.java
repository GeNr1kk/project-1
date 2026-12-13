package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import org.millenaire.building.SpecialPoint;
import org.millenaire.village.Village;
import static ru.middleearth.marches.MinasCity.point;
import static ru.middleearth.marches.NorthTrade.*;
import static ru.middleearth.marches.Realm.*;

final class NorthMarkets {
    private static final BlockPos FIELD=new BlockPos(83752,81,-14605);
    private static final List<BlockPos> SOUTH=List.of(FIELD.west(2),new BlockPos(83769,97,-14660),new BlockPos(83783,97,-14652));
    private static final List<BlockPos> NORTH=List.of(new BlockPos(83635,68,-15429),new BlockPos(83659,68,-15429),new BlockPos(83656,68,-15420));
    static List<String> rooms(String id){
        return DALE.equals(id)?List.of("wheat_field","grain_mill","grain_depot"):List.of("ore_yard","mountain_forge","tool_depot");
    }
    private static BlockPos site(String id,int i){return (DALE.equals(id)?SOUTH:NORTH).get(i);}
    static void bind(Village village,String id){
        for(int i=0;i<3;i++){
            String name=rooms(id).get(i);
            var p=site(id,i);
            MinasCity.bindRoom(village,AtlasVillages.room(id,name),id+"/"+name,p,
                List.of(point(i==2?SpecialPoint.CHEST:SpecialPoint.CRAFTING_POS,p)));
        }
    }
    private static BlockPos stand(String id,int i){
        return i==0&&DALE.equals(id)?FIELD.west(3).above():site(id,i).south();
    }
    private static Block block(String id,int i){
        if(i==2)return Blocks.BARREL;
        return DALE.equals(id)?(i==0?Blocks.FARMLAND:Blocks.GRINDSTONE):(i==0?Blocks.IRON_ORE:Blocks.BLAST_FURNACE);
    }
    static boolean assigned(Town t,Resident v){
        int i=switch(v.job){
            case "farmer"->0;
            case "miller"->DALE.equals(t.id)?1:-1;
            case "smith"->MOUNTAIN.equals(t.id)?1:-1;
            default->-1;
        };
        return i>=0&&Workplaces.place(site(t.id,i)).equals(v.fixture);
    }
    private static boolean field(ServerLevel l,Realm r){
        // Only the intact grass patch of the original atlas is eligible for conversion.
        for(var p:BlockPos.betweenClosed(FIELD.offset(-2,0,-2),FIELD.offset(2,0,2))){
            if(!l.hasChunkAt(p)||!l.getBlockState(p).is(Blocks.GRASS_BLOCK)||!l.getBlockState(p.above()).isAir()
                ||!l.getBlockState(p.below()).is(Blocks.DIRT)||Scenery.claimed(r,p,null))return false;
        }
        l.setBlock(FIELD,Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED,true),3);
        for(var p:BlockPos.betweenClosed(FIELD.offset(-2,0,-2),FIELD.offset(2,0,2))){
            if(p.equals(FIELD))continue;
            l.setBlock(p,Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7),3);
            l.setBlock(p.above(),Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE,3),3);
        }
        return true;
    }
    private static boolean fertile(ServerLevel l){
        int plots=0;
        for(var p:BlockPos.betweenClosed(FIELD.offset(-2,0,-2),FIELD.offset(2,0,2)))
            if(l.getBlockState(p).is(Blocks.FARMLAND)&&l.getBlockState(p.above()).is(Blocks.WHEAT))plots++;
        return plots>=12;
    }
    private static void deposit(ServerLevel l,Marches.Ledger d,Town t,BlockPos p,boolean fresh){
        if(!(l.getBlockEntity(p) instanceof BarrelBlockEntity box))return;
        var g=cargo(t.id);
        if(fresh){
            var label=Items.BARREL.getDefaultInstance();
            label.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal("В обоз · "+(g==Good.GRAIN?"пшеница":"железные слитки")));
            box.applyComponentsFromItemStack(label);
            box.getPersistentData().putBoolean("marches_north",true);box.setChanged();
        }
        if(!box.getPersistentData().getBoolean("marches_north"))return;
        var sample=Marches.item(g.item).getDefaultInstance();
        int limit=g==Good.GRAIN?200:96;
        for(int slot=0;slot<box.getContainerSize()&&t.get(g)<limit;slot++){
            if(!ItemStack.isSameItemSameComponents(box.getItem(slot),sample))continue;
            t.add(g,box.removeItem(slot,limit-t.get(g)).getCount());box.setChanged();d.setDirty();
        }
    }
    static void visit(ServerLevel l,Marches.Ledger d,Town t){
        boolean dale=DALE.equals(t.id);
        int old=t.northFittings,disabled=t.northDisabled;
        for(int i=0;i<3;i++){
            var p=site(t.id,i);var at=stand(t.id,i);
            if(!l.hasChunkAt(p)||!l.hasChunkAt(at))continue;
            int flag=1<<i;
            boolean fresh=false;
            if((t.northFittings&flag)==0&&Workplaces.safe(l,at)&&!Scenery.claimed(d.realm,p,null)){
                fresh=dale&&i==0?field(l,d.realm):Workplaces.safe(l,p)&&l.setBlock(p,block(t.id,i).defaultBlockState(),3);
                if(fresh)t.northFittings|=flag;
            }
            if(i==2){deposit(l,d,t,p,fresh);continue;}
            boolean active=Workplaces.safe(l,at)&&(dale&&i==0?fertile(l):l.getBlockState(p).is(block(t.id,i)));
            if(!active){t.northDisabled|=flag;continue;}
            t.northDisabled&=~flag;
            String job=i==0?"farmer":dale?"miller":"smith";
            for(var v:t.residents)if(v.job.equals(job)&&v.employer.isEmpty()){
                if(!Workplaces.place(p).equals(v.fixture)||!Workplaces.place(at).equals(v.workplace)){
                    v.workplace=Workplaces.place(at);v.fixture=Workplaces.place(p);
                    v.fixtureBlock=BuiltInRegistries.BLOCK.getKey(block(t.id,i)).toString();
                    t.linked=false;d.setDirty();
                }
                break;
            }
        }
        if(old!=t.northFittings||disabled!=t.northDisabled)d.setDirty();
    }
    static String task(Town t,Profession job){
        return switch(job){
            case FARMER -> "8 зерна и ещё 3 за каждый инструмент";
            case MINER -> "8 единиц руды за смену";
            case MILLER -> "8 зерна → 8 муки";
            case COOK -> "12 зерна → 8 муки → 8 хлеба";
            case SMITH -> DALE.equals(t.id)?"Обслуживание инвентаря":"2 руды и бревно → 1 инструмент";
            default -> DALE.equals(t.id)?"Обслуживание рынка":"Подвоз древесины к кузнице";
        };
    }
    static void draw(TownWindow w,Town local,Realm r){
        require(city(local.id),"Вернитесь в Дейл или Эребор.");
        w.icon(4,Items.MAP,open(r)?"Торговый путь открыт · 48 серебра за партию":"Торговый путь закрыт",null);
        for(String id:List.of(DALE,MOUNTAIN)){
            var t=r.towns.get(id);
            if(t==null)continue;
            boolean dale=DALE.equals(id);
            int slot=dale?10:14;
            var g=cargo(id);
            w.icon(slot,Marches.item(g.item),(dale?"Дейл · зерно ":"Эребор · инструменты ")+t.get(g)+" · выпущено "+t.northOutput,null);
            w.icon(slot+1,Items.GOLD_NUGGET,"Казна "+t.treasury+" · хлеб "+t.get(Good.BREAD),null);
            w.icon(slot+2,Items.BARREL,"Приём · "+(dale?"пшеница":"железные слитки")+" · "+site(id,2).toShortString(),null);
            for(int i=0;i<2;i++){
                String name=dale?(i==0?"Поле":"Мельница"):(i==0?"Рудный двор":"Кузница");
                String job=i==0?"farmer":dale?"miller":"smith";
                String state=(t.northDisabled&(1<<i))!=0?"нужен ремонт":!staffed(t,job)?"нет работника":"в работе";
                w.icon(slot+9+i,i==0?(dale?Items.WHEAT_SEEDS:Items.RAW_IRON):(dale?Items.GRINDSTONE:Items.BLAST_FURNACE),
                    name+" · "+state+" · "+site(id,i).toShortString(),null);
            }
            w.icon(slot+11,Items.CHEST, dale?"Инструменты "+t.get(Good.TOOLS)+" · мука "+t.get(Good.FLOUR):
                "Руда "+t.get(Good.ORE)+" · брёвна "+t.get(Good.WOOD)+" · зерно "+t.get(Good.GRAIN),null);
            var j=wagon(r,id);
            String reason=hold(r,id);
            w.icon(slot+18,Items.CLOCK,(dale?"В Эребор · 6 и 18 ч":"В Дейл · 0 и 12 ч")+" · через "+waitHours(r.hour,id)+" ч",null);
            w.icon(slot+19,Items.CHEST_MINECART,j==null?(reason.isEmpty()?"Готов к отправке · "+g.label+" ×"+quantity(id):reason):
                "№"+j.id+" · "+j.good.label+" ×"+j.load+" · прибытие через "+(j.end-r.hour)+" ч",()->w.navigate(TownWindow.Page.TRIPS));
            w.icon(slot+27,Items.PAPER,"Получено обозов "+t.northLoads+" · "+(dale?"инструментов ":"зерна ")+t.northReceived,null);
        }
        if(r.towns.containsKey(RiverTrade.LAKE)){
            var j=r.trips.stream().filter(q->q.fishRoad).findFirst().orElse(null);
            w.icon(40,Items.COD,"Рыба из Эсгарота · в Дейле "+r.towns.get(DALE).get(Good.FISH)
                +(j==null?" · отправление в 20 ч":" · в пути ×"+j.load),()->w.navigate(TownWindow.Page.TRIPS));
        }
        w.link(47,TownWindow.Page.TRADE,Items.EMERALD);w.link(51,TownWindow.Page.TRIPS,Items.LEAD);
    }
}
