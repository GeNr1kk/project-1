package ru.middleearth.marches;

import java.util.*;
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

/** One city, one treasury. Each order belongs to one surveyed Millénaire building. */
final class MinasDistricts {
    enum Ward {
        GATE("customs","Привратные склады",78270,69,66282,Good.WOOD,Good.WOOD,null),
        NORTH("smithy","Северная кузница",78286,69,66088,Good.ORE,Good.TOOLS,new BlockPos(78285,69,66088)),
        SOUTH("kitchens","Южные кухни",78258,69,66309,Good.FLOUR,Good.BREAD,new BlockPos(78258,69,66310)),
        SCRIBES("archive","Дом писцов",78181,113,66273,Good.LEATHER,Good.LEATHER,null),
        HOUSES("hearth","Дома мастеров",78148,154,66263,Good.WOOL,Good.WOOL,null),
        BAKERS("bakery","Верхняя пекарня",78002,189,66129,Good.GRAIN,Good.BREAD,MinasBakery.OVEN),
        KEEP("citadel","Запасы цитадели",77757,250,66249,Good.STONE,Good.STONE,null);

        final String key,title;
        final BlockPos chest,oven;
        final Good input,output;
        final BuildingId id;
        Ward(String key,String title,int x,int y,int z,Good input,Good output,BlockPos oven){
            this.key=key;this.title=title;this.chest=new BlockPos(x,y,z);
            this.input=input;this.output=output;this.oven=oven;this.id=MinasCity.building(key);
        }
    }
    static final List<Ward> WARDS=List.of(Ward.values());
    static boolean fixed(BuildingId id){
        for(var w:WARDS)if(w.id.equals(id))return true;
        return false;
    }
    static boolean near(ServerPlayer p){
        for(var w:WARDS)if(w.chest.distToCenterSqr(p.position())<=48*48)return true;
        return CityCourts.MINAS.near(p)||SevenLevels.near(p);
    }
    static void bind(Village city){
        for(var w:WARDS){
            if(w==Ward.BAKERS)continue; // Existing pantry has its own baker and batch ledger.
            var points=new ArrayList<SpecialPoint>();
            points.add(point(SpecialPoint.CHEST,w.chest));
            if(w.oven!=null)points.add(point(SpecialPoint.FURNACE,w.oven));
            MinasCity.bindRoom(city,w.id,"minas_tirith/"+w.key,w.chest,points);
        }
        MinasHomes.bind(city);
        homes(city,"artisan_homes",78149,161,66263,78151,161,66263,78153,161,66263);
    }
    private static void homes(Village city,String key,int... coords){
        var points=new ArrayList<SpecialPoint>();
        for(int i=0;i<coords.length;i+=3)
            points.add(point(SpecialPoint.SLEEPING_POS,new BlockPos(coords[i],coords[i+1],coords[i+2])));
        MinasCity.bindRoom(city,MinasCity.building(key),"minas_tirith/"+key,
            new BlockPos(coords[0],coords[1],coords[2]),points);
    }
    private static BuildingInventory inventory(ServerLevel l,Ward w){
        if(!l.hasChunkAt(w.chest)||!l.getBlockState(w.chest).is(Blocks.CHEST)
                ||!(l.getBlockEntity(w.chest) instanceof ChestBlockEntity chest)||chest.getLootTable()!=null)return null;
        if(w!=Ward.BAKERS&&l.getBlockState(w.chest).getValue(ChestBlock.TYPE)!=ChestType.SINGLE)return null;
        if(w.oven!=null&&(!l.hasChunkAt(w.oven)||!l.getBlockState(w.oven).is(Blocks.FURNACE)))return null;
        var city=VillageSavedData.get(l).getVillageManager().getVillage(MinasCity.ID);
        var b=city==null?null:city.getBuilding(w.id);
        var inv=b==null?null:b.getInventory();
        return inv!=null&&inv.getChestPositions().equals(List.of(w.chest))?inv:null;
    }
    static void submit(ServerPlayer p,Ward w){
        var d=Marches.ledger(p.server);
        var t=MarketCommands.local(p,d.realm);
        require(t.id.equals(MinasBakery.CITY)&&w!=Ward.BAKERS&&w.chest.distToCenterSqr(p.position())<=36
                &&!p.isSpectator(),"Подойдите к складу квартала.");
        require(!t.districtOrders.containsKey(w.key)&&!t.dispatches.containsKey(w.key),"Заказ уже принят.");
        var l=p.serverLevel();
        var inv=inventory(l,w);
        require(inv!=null&&l.getBlockEntity(w.chest) instanceof ChestBlockEntity chest
                &&chest.canOpen(p)&&chest.isEmpty(),"Для заказа нужен свободный склад.");
        var item=Marches.item(w.input.item);
        require(MarketCommands.count(p,item)>=4,"Нужно 4 ед. · "+w.input.label);
        require(queue(l,d,t,w,inv,w.input),"Склад не принял груз.");
        MarketCommands.remove(p,item,4);
    }
    static final String RECEIPT="marches_minas_due";
    private static boolean queue(ServerLevel l,Marches.Ledger d,Town t,Ward w,BuildingInventory inv,Good cargo){
        return queueBatch(l,d,t,w.key,w.chest,inv,cargo);
    }
    static boolean queueBatch(ServerLevel l,Marches.Ledger d,Town t,String key,BlockPos pos,BuildingInventory inv,Good cargo){
        if(!(l.getBlockEntity(pos) instanceof ChestBlockEntity chest)||!chest.isEmpty())return false;
        var item=Marches.item(cargo.item);
        int placed=inv.add(l,item,4);
        if(placed!=4){
            if(placed>0)inv.remove(l,item,placed);
            return false;
        }
        int due=d.realm.hour+1;
        chest.getPersistentData().putInt(RECEIPT,due);
        chest.setChanged();
        t.districtOrders.put(key,due);
        d.setDirty();
        return true;
    }
    private static void shift(ServerLevel l,Marches.Ledger d,Town t){
        if(t.districtShift==d.realm.hour/6)return;
        t.districtShift=d.realm.hour/6;
        d.setDirty();
        for(var w:List.of(Ward.NORTH,Ward.SOUTH)){
            if(t.districtOrders.containsKey(w.key)||t.get(w.input)<12||t.get(w.output)>=32)continue;
            var inv=inventory(l,w);
            if(inv!=null&&l.getBlockEntity(w.chest) instanceof ChestBlockEntity chest&&chest.isEmpty()
                    &&!chest.saveWithoutMetadata(l.registryAccess()).contains("Lock")&&queue(l,d,t,w,inv,w.input)){
                t.add(w.input,-4);
                t.cityOrders.add(w.key);
            }
        }
    }
    // A dispatch owns four goods until either the destination chest or the market receives them.
    private static void dispatch(Town t,Ward source,int hour){
        var pair=source==Ward.NORTH?List.of(Ward.GATE,Ward.KEEP):List.of(Ward.HOUSES,Ward.SCRIBES);
        for(int i=0;i<2;i++){
            var dest=pair.get((t.districtTotals.getOrDefault(source.key,0)/4+i)%2);
            if(t.dispatches.containsKey(dest.key)||t.districtOrders.containsKey(dest.key))continue;
            t.dispatches.put(dest.key,new Town.Dispatch(source.key,source.output,hour+1));
            return;
        }
        t.add(source.output,4);
    }
    private static void receive(ServerLevel l,Marches.Ledger d,Town t){
        for(var w:WARDS){
            var trip=t.dispatches.get(w.key);
            if(trip==null||d.realm.hour<trip.arrival()||t.districtOrders.containsKey(w.key))continue;
            if(d.realm.hour-trip.arrival()>=12){
                t.add(trip.good(),4);
                t.dispatches.remove(w.key);
                d.setDirty();
                continue;
            }
            var inv=inventory(l,w);
            if(inv!=null&&l.getBlockEntity(w.chest) instanceof ChestBlockEntity chest&&chest.isEmpty()
                    &&!chest.saveWithoutMetadata(l.registryAccess()).contains("Lock"))
                queue(l,d,t,w,inv,trip.good());
        }
    }
    static void tick(ServerLevel l,Marches.Ledger d){
        var t=d.realm.towns.get(MinasBakery.CITY);
        if(t==null)return;
        if(!t.dispatches.isEmpty())receive(l,d,t);
        shift(l,d,t);
        if(t.districtOrders.isEmpty())return;
        for(var w:WARDS){
            var due=t.districtOrders.get(w.key);
            if(w==Ward.BAKERS||due==null||due>d.realm.hour||!l.hasChunkAt(w.chest)
                    ||w.oven!=null&&!l.hasChunkAt(w.oven))continue;
            var inv=inventory(l,w);
            var trip=t.dispatches.remove(w.key);
            boolean automatic=t.cityOrders.remove(w.key);
            var item=Marches.item((trip==null?w.input:trip.good()).item);
            // Never substitute unrelated goods if the consignment was moved or the chest replaced.
            if(inv!=null&&l.getBlockEntity(w.chest) instanceof ChestBlockEntity chest
                    &&chest.getPersistentData().getInt(RECEIPT)==due
                    &&chest.getItem(0).is(item)&&chest.getItem(0).getComponentsPatch().isEmpty()
                    &&chest.getItem(0).getCount()==4){
                int used=inv.remove(l,item,4);
                if(used>0){
                    var goods=trip==null?w.output:trip.good();
                    if(automatic&&used==4)dispatch(t,w,d.realm.hour);
                    else t.add(goods,used);
                    if(trip!=null)t.districtReceipts.merge(w.key,used,Integer::sum);
                    else t.districtTotals.merge(w.key,used,Integer::sum);
                    d.realm.report(w.title+" · обработано "+used+" ед. · "+goods.label);
                }
            }
            if(l.getBlockEntity(w.chest) instanceof ChestBlockEntity chest){
                chest.getPersistentData().remove(RECEIPT);
                chest.setChanged();
            }
            t.districtOrders.remove(w.key);
            d.setDirty();
        }
    }
    static void draw(TownWindow menu,ServerPlayer player,Town t,int hour){
        require(t.id.equals(MinasBakery.CITY),"Доберитесь до Минас Тирита.");
        var l=player.serverLevel();
        menu.icon(4,Items.WHITE_BANNER,"Минас Тирит · семь кварталов",null);
        for(var w:WARDS){
            int col=1+w.ordinal();
            var transit=t.dispatches.get(w.key);
            var inv=inventory(l,w);
            var cargo=transit==null?w.input:transit.good();
            String stock=!l.hasChunkAt(w.chest)?"вдали":inv==null?"недоступен":
                "в наличии "+inv.getCount(l,Marches.item(cargo.item));
            menu.icon(9+col,Marches.item(cargo.item),w.title+" · "+cargo.label+" · "+stock,null);
            menu.icon(18+col,Items.COMPASS,w.chest.toShortString()+" · "+
                (int)Math.sqrt(w.chest.distToCenterSqr(player.position()))+" м",null);
            if(w==Ward.BAKERS){
                menu.icon(27+col,Items.FURNACE,"Пекарь · 3 зерна за хлеб",null);
                if(t.lastBatch!=null)menu.icon(36+col,Items.BREAD,"Последняя партия · "+t.lastBatch.loaves(),null);
                continue;
            }
            var due=t.districtOrders.get(w.key);
            if(transit!=null){
                String from=transit.source().equals(Ward.NORTH.key)?Ward.NORTH.title:Ward.SOUTH.title;
                menu.icon(27+col,Items.CHEST_MINECART,from+" → "+w.title+" · "+cargo.label+" ×4 · "+
                    (due==null?"в пути":"разгрузка"),null);
            }else menu.icon(27+col,Items.CHEST,due==null?"Передать 4 ед. · "+w.input.label+" → "+w.output.label+" · 1 ч":
                "Заказ принят · осталось часов "+Math.max(0,due-hour),due==null?()->submit(player,w):null);
            menu.icon(36+col,Marches.item(w.output.item),"Обработано · "+w.output.label+" ×"+t.districtTotals.getOrDefault(w.key,0)+" · получено из кварталов "+t.districtReceipts.getOrDefault(w.key,0),null);
        }
        int slot=0;
        for(var house:MinasHomes.ALL){
            var names=t.residents.stream().filter(v->MinasHomes.home(v)==house).map(v->v.name).toList();
            menu.icon(slot++,Items.RED_BED,house.title()+" · "+names.size()+"/"+house.beds().size()+" · "+String.join(", ",names),null);
        }
        menu.link(51,TownWindow.Page.COURTS,Items.CRAFTING_TABLE);
        menu.link(47,TownWindow.Page.COUNCIL,Items.BELL);
    }
}
