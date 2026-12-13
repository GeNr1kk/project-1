package ru.middleearth.marches;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import org.millenaire.building.*;
import org.millenaire.village.*;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.MinasCity.point;

/** One rotating municipal order per six-hour shift across the loaded kitchens. */
final class Edoras {
    static final String CITY="edoras";
    record Kitchen(String key,BlockPos oven,BlockPos chest){
        Kitchen(String key,int x,int y,int z,int cx,int cz){
            this(key,new BlockPos(x,y,z),new BlockPos(cx,y,cz));
        }
        boolean loaded(ServerLevel l){return l.hasChunkAt(oven)&&l.hasChunkAt(chest);}
        BuildingInventory inventory(ServerLevel l){
            if(!loaded(l)||!l.getBlockState(oven).is(Blocks.FURNACE)||!l.getBlockState(chest).is(Blocks.CHEST)
                    ||l.getBlockState(chest).getValue(ChestBlock.TYPE)!=ChestType.SINGLE
                    ||!(l.getBlockEntity(chest) instanceof ChestBlockEntity box)||box.getLootTable()!=null
                    ||box.saveWithoutMetadata(l.registryAccess()).contains("Lock"))return null;
            var city=VillageSavedData.get(l).getVillageManager().getVillage(AtlasVillages.id(CITY));
            var room=city==null?null:city.getBuilding(AtlasVillages.room(CITY,key));
            var inv=room==null?null:room.getInventory();
            return inv!=null&&inv.getChestPositions().equals(List.of(chest))?inv:null;
        }
    }
    static final List<Kitchen> KITCHENS=List.of(
        new Kitchen("west",48620,87,53616,48621,53617),
        new Kitchen("market_kitchen",48719,72,53590,48718,53591),
        new Kitchen("lower",48710,75,53606,48709,53605),
        new Kitchen("hill",48715,85,53657,48713,53658),
        new Kitchen("east",48748,78,53675,48751,53675),
        new Kitchen("outer",48775,76,53676,48774,53679),
        new Kitchen("upper",48689,87,53689,48688,53688));
    static boolean near(ServerPlayer p){
        return CityCourts.EDORAS.near(p)||KITCHENS.stream().anyMatch(k->k.chest.distToCenterSqr(p.position())<=32*32);
    }
    static void bind(Village village){
        CityCourts.EDORAS.bind(village);
        for(var k:KITCHENS)MinasCity.bindRoom(village,AtlasVillages.room(CITY,k.key),CITY+"/"+k.key,k.oven,
            List.of(point(SpecialPoint.FURNACE,k.oven),point(SpecialPoint.CHEST,k.chest)));
    }
    static void tick(ServerLevel l,Marches.Ledger d){
        var t=d.realm.towns.get(CITY);
        if(t==null||t.external)return;
        int hour=d.realm.hour,shift=hour/6;
        for(var k:KITCHENS){
            var due=t.districtOrders.get(k.key);
            if(due==null||hour<due||!k.loaded(l))continue;
            var inv=k.inventory(l);
            if(l.getBlockEntity(k.chest) instanceof ChestBlockEntity box
                    &&box.getPersistentData().getInt(MinasDistricts.RECEIPT)==due){
                var flour=Marches.item(Good.FLOUR.item);
                if(inv!=null&&box.getItem(0).is(flour)&&box.getItem(0).getCount()==4
                        &&box.getItem(0).getComponentsPatch().isEmpty()){
                    int used=inv.remove(l,flour,4);
                    t.add(Good.BREAD,used);
                    t.districtTotals.merge(k.key,used,Integer::sum);
                }
                box.getPersistentData().remove(MinasDistricts.RECEIPT);
                box.setChanged();
            }
            t.districtOrders.remove(k.key);
            d.setDirty();
        }
        if(t.districtShift==shift||t.get(Good.FLOUR)<12||t.get(Good.BREAD)>=32)return;
        for(int i=0;i<KITCHENS.size();i++){
            var k=KITCHENS.get((shift+i)%KITCHENS.size());
            if(t.districtOrders.containsKey(k.key)||!k.loaded(l))continue;
            var inv=k.inventory(l);
            if(inv!=null&&MinasDistricts.queueBatch(l,d,t,k.key,k.chest,inv,Good.FLOUR)){
                t.add(Good.FLOUR,-4);
                t.districtShift=shift;
                return;
            }
        }
    }
    static void draw(TownWindow menu,ServerPlayer p,Town t){
        require(t.id.equals(CITY),"Доберитесь до Эдораса.");
        menu.icon(4,Items.BREAD,"Эдорас · мука "+t.get(Good.FLOUR)+" · хлеб "+t.get(Good.BREAD),null);
        int i=0;
        for(var k:KITCHENS){
            int slot=10+i++;
            var l=p.serverLevel();
            String status=t.districtOrders.containsKey(k.key)?"Заказ принят":!k.loaded(l)?"Вдали":
                k.inventory(l)==null?"Недоступен":l.getBlockEntity(k.chest) instanceof ChestBlockEntity box&&box.isEmpty()?"Свободен":"Занят";
            menu.icon(slot,Items.FURNACE,"Очаг "+i+" · "+status,null);
            menu.icon(slot+9,Items.CHEST,"Кладовая · "+k.chest.toShortString(),null);
            menu.icon(slot+18,Items.BREAD,"На рынок · хлеб ×"+t.districtTotals.getOrDefault(k.key,0),null);
        }
        menu.link(51,TownWindow.Page.COURTS,Items.CRAFTING_TABLE);
        menu.link(47,TownWindow.Page.COUNCIL,Items.BELL);
    }
}
