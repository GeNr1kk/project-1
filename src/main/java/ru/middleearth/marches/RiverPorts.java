package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import org.millenaire.building.SpecialPoint;
import org.millenaire.village.Village;
import static ru.middleearth.marches.MinasCity.point;
import static ru.middleearth.marches.RiverTrade.*;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Realm.Good.*;

final class RiverPorts {
    private static final List<BlockPos> LAKESIDE=List.of(new BlockPos(83574,64,-12361),
        new BlockPos(83574,64,-12354),new BlockPos(83577,64,-12344));
    private static final List<BlockPos> HALLS=List.of(new BlockPos(78103,68,-12536),
        new BlockPos(78109,68,-12536),new BlockPos(78105,68,-12516));
    private static final List<String> PORTS=List.of(LAKE,FOREST);
    static List<String> rooms(String id){
        return LAKE.equals(id)?List.of("fishery","smokehouse","lake_quay"):List.of("wine_cellar","waybread","forest_quay");
    }
    private static BlockPos site(String id,int i){return (LAKE.equals(id)?LAKESIDE:HALLS).get(i);}
    static boolean near(ServerPlayer player,String id){
        return StaticMap.middleEarth(player.serverLevel())&&site(id,2).distToCenterSqr(player.position())<64*64;
    }
    static void register(Marches.Ledger d){
        for(String id:PORTS){
            var t=d.realm.towns.get(id);
            if(t!=null&&!t.riverside){t.riverside=true;d.setDirty();}
        }
    }
    static void bind(Village v,String id){
        for(int i=0;i<3;i++){
            var p=site(id,i);String kind=rooms(id).get(i);
            var points=new ArrayList<SpecialPoint>();
            points.add(point(i==2?SpecialPoint.CHEST:SpecialPoint.CRAFTING_POS,p));
            if(i==2)points.add(point(SpecialPoint.SELLING_POS,p.south()));
            MinasCity.bindRoom(v,AtlasVillages.room(id,kind),id+"/"+kind,p,points);
        }
    }
    static int count(Town t){return port(t.id)?3:0;}
    static String key(String id,int i){return "mar_local_wharf_"+id+"_"+i;}
    static void roster(Village v,Town t,Set<UUID> current){
        for(int i=0;i<count(t);i++){
            var uuid=Scenery.residentId(t.id,key(t.id,i));
            current.add(uuid);
            if(v.getVillagerRecord(uuid)==null)v.addVillager(uuid,ResourceLocation.parse("marches:"+rooms(t.id).get(i)),
                AtlasVillages.room(t.id,rooms(t.id).get(i)));
        }
    }
    private static void receive(ServerLevel l,Marches.Ledger d,Town t,BlockPos p,boolean fresh){
        if(!(l.getBlockEntity(p) instanceof BarrelBlockEntity box))return;
        if(fresh){
            var label=Items.BARREL.getDefaultInstance();
            label.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(
                LAKE.equals(t.id)?"На пристань · сырая треска":"На пристань · вино и лембас"));
            box.applyComponentsFromItemStack(label);
            box.getPersistentData().putBoolean("marches_quay",true);box.setChanged();
        }
        if(!box.getPersistentData().getBoolean("marches_quay"))return;
        for(var g:GOODS)if(source(g).equals(t.id)){
            var sample=Marches.item(g.item).getDefaultInstance();
            if(sample.isEmpty())continue;
            for(int slot=0;slot<box.getContainerSize()&&t.get(g)<96;slot++){
                if(!ItemStack.isSameItemSameComponents(box.getItem(slot),sample))continue;
                t.add(g,box.removeItem(slot,96-t.get(g)).getCount());box.setChanged();d.setDirty();
            }
        }
    }
    static void populate(ServerLevel l,Marches.Ledger d,Map<String,Scenery.Actor> actors){
        for(String id:PORTS){
            var t=d.realm.towns.get(id);
            if(t==null||t.external||l.players().stream().noneMatch(p->near(p,id)))continue;
            int installed=t.pierFittings,disabled=t.pierDisabled;
            boolean lake=LAKE.equals(id);
            for(int i=0;i<3;i++){
                var p=site(id,i);var at=p.south();
                if(!l.hasChunkAt(p)||!l.hasChunkAt(at))continue;
                int flag=1<<i;
                Block block=i==1?Blocks.SMOKER:Blocks.BARREL;
                boolean fresh=(t.pierFittings&flag)==0&&Workplaces.safe(l,p)&&Workplaces.safe(l,at)
                    &&!Scenery.claimed(d.realm,p,null)&&l.setBlock(p,block.defaultBlockState(),3);
                if(fresh)t.pierFittings|=flag;
                if(i==2)receive(l,d,t,p,fresh);
                if(l.getBlockState(p).is(block)&&Workplaces.safe(l,at))t.pierDisabled&=~flag;
                else t.pierDisabled|=flag;
                if(!Workplaces.safe(l,at))continue;
                String name=switch(i){
                    case 0->lake?"Рыбак Эсгарота":"Хранитель погребов";
                    case 1->lake?"Мастер коптильни":"Пекарь Лесного королевства";
                    default->lake?"Староста пристани":"Эльфийский лодочник";
                };
                String tag=key(id,i);
                actors.put(tag,new Scenery.Actor(tag,lake?"lotr:dale_man":"lotr:wood_elf",name,
                    at.getX(),at.getZ(),"marches_town_"+id,at));
            }
            if(!lake){
                var bench=site(id,0);
                for(int k=0;k<5;k++){
                    BlockPos p=bench.east(k-2);
                    if(k==2)continue;
                    int flag=1<<(3+k);
                    if((t.pierFittings&flag)==0&&Workplaces.safe(l,p)&&!Scenery.claimed(d.realm,p,null)
                        &&l.setBlock(p,(k==0||k==4?Blocks.LANTERN:Blocks.BARREL).defaultBlockState(),3))
                        t.pierFittings|=flag;
                }
            }
            if(installed!=t.pierFittings||disabled!=t.pierDisabled)d.setDirty();
        }
    }
    static boolean crossing(Realm r,Trip j){
        return j.kind==Passage.RIVER&&port(j.from)&&port(j.to)&&!j.from.equals(j.to);
    }
    static boolean atPier(Trip j,double hour){
        double f=j.progress(hour);
        return f<=.1||f>=.9;
    }
    // Only the approaches are on the baked map. The middle leg is simulated without loading terrain.
    static int[] position(Trip j,double progress){
        double f=LAKE.equals(j.from)?progress:1-progress;
        if(f<=.100001)return new int[]{83565-(int)Math.round(220*f),-12350};
        if(f>=.899999)return new int[]{78100+(int)Math.round(180*(1-f)),-12478};
        double k=(f-.1)/.8;
        return new int[]{83543-(int)Math.round(5425*k),-12350-(int)Math.round(128*k)};
    }
    static void boat(ServerLevel l,Map<String,Scenery.Actor> actors,Trip j,int x,int z){
        var p=new BlockPos(x,63,z);
        if(!l.hasChunkAt(p)||!l.getBlockState(p.below()).is(Blocks.WATER)||!l.getBlockState(p).isAir()
            ||!l.getBlockState(p.above()).isAir())return;
        String key="mar_trip_"+j.id+"_boat";
        actors.put(key,new Scenery.Actor(key,"minecraft:chest_boat","Баржа №"+j.id+" · "+j.good.label+" ×"+j.load,
            x,z,"marches_trip_"+j.id,p));
    }
    static void draw(TownWindow w,ServerPlayer p,Town t,Realm r){
        require(port(t.id),"Вернитесь к речному рынку.");
        var c=r.citizen(p.getStringUUID());
        w.icon(4,Items.OAK_BOAT,(open(r)?"Лесная река":"Путь закрыт")+" · получено барж "+t.riverLoads+" · "+c.coins+" серебра",null);
        for(int i=0;i<GOODS.size();i++){
            var g=GOODS.get(i);var item=Marches.item(g.item);
            int slot=10+i*3;
            int cost=FateMenu.quote(p,c,t,t.quote(g,c.skill,true,r.hour));
            w.icon(slot,item,"Купить · "+g.label+" · "+cost+" серебра · запас "+t.get(g),()->w.transact(r,g,true));
            w.icon(slot+9,item,"Продать · "+g.label+" · "+t.quote(g,c.skill,false,r.hour)+" серебра",()->w.transact(r,g,false));
            String hold=hold(r,g);
            w.icon(slot+18,Items.CLOCK,time(g)+" ч · "+g.label+" ×"+amount(g)+" · "+(hold.isEmpty()?"готово":hold),null);
            var j=r.trips.stream().filter(a->a.riverTrade&&a.good==g).min(Comparator.comparingInt(a->a.end)).orElse(null);
            w.icon(slot+19,Items.CHEST_MINECART,j==null?"Список рейсов":"Баржа №"+j.id+" · ещё "+(j.end-r.hour)+" ч",()->w.navigate(TownWindow.Page.TRIPS));
        }
        var a=r.towns.get(LAKE);var b=r.towns.get(FOREST);
        if(a!=null&&b!=null){
            w.icon(36,Items.FISHING_ROD,"Эсгарот · улов "+a.fishCaught+" · "+site(LAKE,2).toShortString(),null);
            w.icon(38,Items.BARREL,"Погреб · готово "+b.wineBottled+" · выдержка "+b.cellarBatch+" шт. · ещё "+Math.max(0,b.cellarReady-r.hour)+" ч",null);
            w.icon(40,Items.BREAD,"Выпечено "+b.lembasBaked+" · пристань "+site(FOREST,2).toShortString(),null);
        }
        w.icon(41,Items.CHEST_MINECART,"Рыбный обоз в Дейл · 20 ч · 4 рыбы сверх запаса",()->w.navigate(TownWindow.Page.TRIPS));
        w.icon(42,Items.COMPASS,"Приём груза · "+site(t.id,2).toShortString(),null);
        w.icon(44,Items.CRAFTING_TABLE,t.pierDisabled==0?"Станции работают":"Проверьте рабочие места и склад",null);
        w.link(47,TownWindow.Page.TRADE,Items.EMERALD);w.link(51,TownWindow.Page.TRIPS,Items.LEAD);
    }
}
