package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.BedBlock;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Restoration.*;
import static ru.middleearth.marches.Workplaces.*;

/** A second, independent furnishing pass. The original address and owner stay in place. */
final class Apartments {
    record Suite(Quarters.Fit fit,Profession craft,BlockPos work){}
    static final Map<BlockPos,Suite> suites=new LinkedHashMap<>();
    static int beds;
    static {
        for(String row:file("apartments")){
            var a=row.split(" ");
            var key=read(a[0]);
            var base=Quarters.plans.get(key);
            if(base==null||!MinasBakery.CITY.equals(base.town())||base.bed()==null)
                throw new IllegalStateException(row);
            var craft=a[1].equals("-")?null:Profession.valueOf(a[1]);
            var second=craft==null?null:read(a[2]);
            var work=craft==null?null:read(a[3]);
            var blocks=new LinkedHashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
            BlockPos fixture=null;
            for(int i=4;i<a.length;i++){
                var part=a[i].split("=");
                var p=read(part[0]);
                var state=Quarters.parse(part[1].split("/"));
                if(blocks.put(p,state)!=null||base.blocks().containsKey(p))throw new IllegalStateException(row);
                if(work!=null&&work.distManhattan(p)==1&&craft.fixture().equals(part[1]))fixture=p;
            }
            if(craft!=null){
                if(fixture==null||!blocks.containsKey(second)||blocks.containsKey(work)
                        ||!(blocks.get(second).getBlock() instanceof BedBlock))throw new IllegalStateException(row);
                beds++;
            }
            var fit=new Quarters.Fit(base.town(),key,"apartment",base.door(),false,blocks,fixture,second);
            if(suites.put(key,new Suite(fit,craft,work))!=null)throw new IllegalStateException(row);
        }
    }
    static boolean install(ServerLevel level,Marches.Ledger data,Suite suite){
        var f=suite.fit();
        var town=data.realm.towns.get(f.town());
        if(town==null||!town.interiors.contains(f.key().asLong())||town.apartments.contains(f.key().asLong()))return false;
        var work=suite.work();
        if(work!=null&&(!safe(level,work)||protectedAt(level,data.realm,work)))return false;
        return Quarters.apply(level,data,f,true);
    }
    static boolean join(ServerLevel l,Marches.Ledger data,Town t,Quarters.Fit base,Suite suite){
        var f=suite.fit();
        var work=suite.work();
        if(work==null||!t.apartments.contains(f.key().asLong())||t.residents.size()>=Quarters.capacity(t.id))return false;
        Resident owner=null;
        for(var v:t.residents){
            if(v.lodging!=null){
                var bed=pos(v.lodging.rest());
                if(bed.equals(f.bed()))return false;
                if(bed.equals(base.bed()))owner=v;
            }
            if(v.workplace!=null&&pos(v.workplace).equals(work))return false;
        }
        if(owner==null||!managed(owner)||!Lineage.eligible(owner)||!bedReady(l,base.bed())
                ||!bedReady(l,f.bed())||l.getBlockState(f.bed()).getValue(BedBlock.OCCUPIED)
                ||!safe(l,work)||!safe(l,f.door())||!loaded(l,f.station())
                ||!l.getBlockState(f.station()).is(f.blocks().get(f.station()).getBlock()))return false;
        if(Households.reserved(l,data.realm,f.station()))return false;
        for(var p:List.of(work,f.door(),f.bed(),base.bed()))
            if(protectedAt(l,data.realm,p))return false;
        int n=t.newCitizens++;
        var craft=suite.craft();
        var partner=new Resident("settled_"+t.id+"_"+n,name(t,n),craft.baseJob(),t.residents.size());
        if(partner.name.equals(owner.name))partner.name=name(t,n+1);
        partner.craft=craft;
        partner.origin=t.culture;
        partner.workplace=place(work);
        partner.lodging=new Lodging(place(f.door()),place(f.bed()),true);
        t.residents.add(partner);
        Society.seed(t);
        // Preserve separate lineage IDs, as for ordinary weddings.
        partner.surname=owner.surname;
        owner.spouse=partner.id;
        partner.spouse=owner.id;
        owner.wedding=partner.wedding=data.realm.hour/24;
        owner.bonds.put(partner.id,80);
        partner.bonds.put(owner.id,80);
        t.housing=Math.max(t.housing,t.residents.size());
        t.linked=false;
        data.setDirty();
        return true;
    }
}
