package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Restoration.*;
import static ru.middleearth.marches.Workplaces.*;

/** Staff alcove above the common room. The six rentable rooms remain untouched. */
final class InnStaff {
    static final Set<String> TOWNS=Set.of("bree","dimrill_dale");

    static boolean visit(ServerLevel l,Marches.Ledger data,Town town){
        if(town==null||!TOWNS.contains(town.id)||!town.fixedCity||town.external)return false;
        var inn=InnNetwork.find(data.realm,town);
        if(inn==null)return false;
        var desk=BlockPos.of(inn.desk);
        if(!loaded(l,desk))return false;
        var o=desk.north(11);
        // Add a reading alcove to an existing gallery only. Leave the stair
        // landing, central balcony, kitchen and all guest suites clear.
        if(town.interiors.contains(desk.asLong())){
            if(town.workshopDetails!=null&&town.workshopDetails.contains(desk.asLong()))return false;
            if(!loaded(l,o.offset(3,0,2))||!l.getBlockState(o.offset(3,0,2)).is(Blocks.LECTERN))return false;
            var shelf=o.offset(-7,5,1);
            if(!safe(l,shelf.east())||!safe(l,shelf.south())||!safe(l,shelf))return false;
            var decor=new LinkedHashMap<BlockPos,BlockState>();
            decor.put(shelf,Blocks.BOOKSHELF.defaultBlockState());
            decor.put(shelf.above(),Blocks.LANTERN.defaultBlockState());
            var detail=new Quarters.Fit(town.id,desk,"details",shelf.east(),false,decor,null,null);
            return Quarters.apply(l,data,detail,true);
        }
        var head=o.offset(7,5,4);
        var door=head.north(2);
        var station=o.offset(5,5,1);
        var work=station.east();
        if(!loaded(l,o.offset(3,0,2))||!l.getBlockState(o.offset(3,0,2)).is(Blocks.LECTERN)
                ||!loaded(l,head)||!l.getBlockState(head.below()).is(Blocks.SPRUCE_PLANKS)
                ||!safe(l,work)||!safe(l,work.east())||protectedAt(l,data.realm,work)
                ||town.residents.size()>=Quarters.capacity(town.id))return false;
        for(var v:town.residents)if(place(work).equals(v.workplace)||v.lodging!=null&&place(head).equals(v.lodging.rest()))return false;
        var blocks=new LinkedHashMap<BlockPos,BlockState>();
        String bed=town.id.equals("bree")?"red_bed":"gray_bed";
        blocks.put(head.north(),Quarters.parse(new String[]{bed,"south","foot"}));
        blocks.put(head,Quarters.parse(new String[]{bed,"south","head"}));
        blocks.put(station,Blocks.SMOKER.defaultBlockState());
        blocks.put(station.above(),Blocks.LANTERN.defaultBlockState());
        var fit=new Quarters.Fit(town.id,desk,"city_smoker",door,false,blocks,station,head);
        if(!Quarters.apply(l,data,fit))return false;
        town.villageBeds.add(place(head));
        int n=town.newCitizens++;
        var person=new Resident("settled_"+town.id+"_"+n,Restoration.name(town,n),"cook",town.residents.size());
        person.origin=town.culture;
        person.lodging=new Lodging(place(door),place(head),true);
        person.workplace=place(work);
        town.residents.add(person);
        town.housing=Math.max(town.housing,town.residents.size());
        Society.seed(town);
        data.setDirty();
        return true;
    }
}
