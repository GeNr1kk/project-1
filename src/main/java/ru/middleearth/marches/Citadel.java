package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Restoration.*;
import static ru.middleearth.marches.Workplaces.*;
import static ru.middleearth.marches.TownWindow.Page;

/** Additional fittings at existing addresses only. A family slot needs both resident parents. */
final class Citadel {
    record Room(Quarters.Fit fit,BlockPos play,Page page){}
    static final Map<BlockPos,Room> rooms=new LinkedHashMap<>();
    static final Map<BlockPos,Room> children=new HashMap<>();
    static {
        for(String line:file("citadel")){
            var a=line.split(" ");
            var key=read(a[0]);
            var suite=Apartments.suites.get(key);
            var base=Quarters.plans.get(key);
            var target=read(a[2]);
            var family=a[1].equals("FAMILY");
            var play=family?read(a[3]):null;
            var blocks=new LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
            for(int i=4;i<a.length;i++){
                var pair=a[i].split("=");
                var p=read(pair[0]);
                if(base.blocks().containsKey(p)||suite.fit().blocks().containsKey(p)
                        ||blocks.put(p,Quarters.parse(pair[1].split("/")))!=null)throw new IllegalStateException(line);
            }
            var fit=new Quarters.Fit(base.town(),key,"citadel",base.door(),false,blocks,
                    family?null:target,family?target:null);
            var room=new Room(fit,play,family?null:Page.valueOf("CITY_"+a[1]));
            if(rooms.put(key,room)!=null)throw new IllegalStateException(line);
            if(family){
                if(suite.fit().bed()==null||blocks.containsKey(play)||play.distManhattan(target)!=1
                        ||!(blocks.get(target).getBlock() instanceof BedBlock)
                        ||children.put(target,room)!=null)throw new IllegalStateException(line);
            }else if(!blocks.get(target).is(net.minecraft.world.level.block.Blocks.CARTOGRAPHY_TABLE))
                throw new IllegalStateException(line);
        }
    }
    static boolean visit(ServerLevel l,Marches.Ledger data,Room room){
        var f=room.fit();
        var t=data.realm.towns.get(f.town());
        long id=f.key().asLong();
        if(t==null||!t.apartments.contains(id)||t.citadel.contains(id))return false;
        if(room.play()==null)return Quarters.apply(l,data,f,true);
        var first=Quarters.plans.get(f.key()).bed();
        var second=Apartments.suites.get(f.key()).fit().bed();
        if(t.residents.size()>=Quarters.capacity(t.id)||!safe(l,room.play())||protectedAt(l,data.realm,room.play())
                ||!bedReady(l,first)||!bedReady(l,second))return false;
        Resident a=null,b=null;
        for(var v:t.residents){
            if(v.lodging==null)continue;
            var bed=pos(v.lodging.rest());
            if(bed.equals(first))a=v;
            if(bed.equals(second))b=v;
            if(bed.equals(f.bed()))return false;
        }
        if(a==null||b==null||!managed(a)||!managed(b)||a.minor()||b.minor()||a.lastBirth>=0||b.lastBirth>=0
                ||!a.spouse.equals(b.id)||!b.spouse.equals(a.id)||Lineage.related(a,b))return false;
        if(!Quarters.apply(l,data,f,true))return false;
        var child=Lineage.addChild(data.realm,t,a,b,data.realm.hour/24);
        child.lodging=new Lodging(place(f.door()),place(f.bed()),true);
        child.origin=t.culture;
        t.housing=Math.max(t.housing,t.residents.size());
        return true;
    }
    static BlockPos play(Resident v){
        if(!v.minor()||v.lodging==null)return null;
        var room=children.get(pos(v.lodging.rest()));
        return room==null?null:room.play();
    }
    static String xyz(BlockPos p){return p.getX()+" "+p.getY()+" "+p.getZ();}
    static void draw(TownWindow w,Town town,int day){
        if(town==null)return;
        var kids=town.residents.stream().filter(v->play(v)!=null).toList();
        switch(w.page){
            case CITY_SUPPLY -> {
                int slot=9;
                for(var g:List.of(Good.GRAIN,Good.FLOUR,Good.BREAD,Good.WOOD,Good.ORE,Good.LEATHER))
                    w.icon(slot++,Items.BARREL,g.label+" · "+town.get(g),null);
                w.link(29,Page.TRADE,Items.EMERALD);
                w.link(31,Page.TRIPS,Items.LEAD);
            }
            case CITY_COUNCIL -> {
                w.icon(10,Items.BELL,"Жители · "+town.residents.size()+" из "+Quarters.capacity(town.id),null);
                w.icon(12,Items.WHITE_BED,"Дети в семейных квартирах · "+kids.size(),null);
                w.icon(14,Items.OAK_DOOR,"Обустроено адресов · "+town.interiors.size(),null);
                w.link(28,Page.DISTRICTS,Items.MAP);
                w.link(30,Page.COUNCIL,Items.WRITABLE_BOOK);
            }
            case CITY_ARCHIVE -> {
                int i=9;
                for(var r:rooms.values())if(r.page()!=null&&town.citadel.contains(r.fit().key().asLong()))
                    w.icon(i++,Items.MAP,r.page().title+" · "+xyz(r.fit().station()),null);
                w.link(38,Page.ADDRESSES,Items.BOOK);
            }
            case CITY_SCHOOL,CITY_REGISTRY -> {
                var parents=new HashMap<String,Resident>();
                for(var v:town.residents)parents.put(v.id,v);
                int i=0;
                for(var v:kids){
                    var a=parents.get(v.parent);
                    var b=parents.get(v.secondParent);
                    String info=w.page==Page.CITY_SCHOOL?Lineage.stage(v,day)+" · "+switch(v.apprenticeship){
                        case "builder" -> "каменное дело";
                        case "smith" -> "кузнечное дело";
                        default -> "кулинария";
                    }:(a==null?"—":a.name)+" и "+(b==null?"—":b.name)+" · "+xyz(pos(v.lodging.entrance()));
                    w.icon(i++,Items.PAPER,v.name+" · "+info,null);
                }
                if(kids.isEmpty())w.icon(10,Items.BOOK,"В реестре пока нет записей",null);
                w.link(38,w.page==Page.CITY_SCHOOL?Page.WORK:Page.PEOPLE,Items.BOOK);
            }
            default -> throw new IllegalArgumentException();
        }
    }
}
