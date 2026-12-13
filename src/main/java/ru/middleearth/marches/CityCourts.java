package ru.middleearth.marches;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.Items;
import org.millenaire.village.Village;
import org.millenaire.building.*;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Workplaces.*;
import static ru.middleearth.marches.MinasCity.point;

/** The surveyed coordinates come from the bundled city. No terrain queries at startup. */
final class CityCourts {
    static final CityCourts MINAS=new CityCourts("minas_tirith","mt","minas");
    static final CityCourts EDORAS=new CityCourts("edoras","ed","edoras");
    static CityCourts of(String town){
        return switch(town){case "minas_tirith"->MINAS;case "edoras"->EDORAS;default->null;};
    }
    static boolean assigned(Town t,Resident v){
        var plan=of(t.id);
        return plan!=null&&plan.sites.containsKey(v.id);
    }
    private final String town;
    record Site(String key,String id,String name,String job,BlockPos fixture,BlockPos work,
                MinasHomes.Bed bed,BlockPos counter){
        boolean table(){return job.equals("builder")||job.equals("miller");}
        String block(){return table()?"minecraft:crafting_table":"minecraft:furnace";}
    }
    final Map<String,Site> sites=new LinkedHashMap<>();
    final Map<String,List<Site>> courts=new LinkedHashMap<>();
    final Set<BuildingId> buildings=new HashSet<>();
    private static BlockPos at(String[] row,int i){
        return new BlockPos(Integer.parseInt(row[i]),Integer.parseInt(row[i+1]),Integer.parseInt(row[i+2]));
    }
    private CityCourts(String town,String prefix,String file){
        this.town=town;
        try(var input=new BufferedReader(new InputStreamReader(Objects.requireNonNull(
                CityCourts.class.getResourceAsStream("/marches/"+file+"_courts.tsv")),StandardCharsets.UTF_8))){
            for(String line;(line=input.readLine())!=null;){
                var row=line.split("\t");
                var s=new Site(row[0],prefix+"_"+row[0]+"_"+row[1],row[2],row[3],at(row,4),at(row,7),
                    new MinasHomes.Bed(at(row,10),at(row,13)),at(row,16));
                if(sites.putIfAbsent(s.id,s)!=null)throw new IllegalStateException(s.id);
                courts.computeIfAbsent(s.key,k->new ArrayList<>()).add(s);
                buildings.add(AtlasVillages.room(town,s.key));
                buildings.add(AtlasVillages.room(town,s.key+"_home"));
            }
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    void settle(Marches.Ledger data,Town city){
        if(city.courtsSettled)return;
        var reserved=new HashSet<Place>();
        for(var site:sites.values())reserved.add(place(site.bed.rest()));
        for(var v:city.residents)if(v.lodging!=null&&reserved.contains(v.lodging.rest()))v.lodging=null;
        for(var s:sites.values()){
            var v=new Resident(s.id,s.name,s.job,city.residents.size());
            v.familyId=city.id+"/"+s.key;
            v.surname="Дом "+courts.get(s.key).getFirst().name;
            v.lodging=new Lodging(place(s.bed.door()),place(s.bed.rest()),true);
            v.workplace=place(s.work);v.fixture=place(s.fixture);v.fixtureBlock=s.block();
            city.residents.add(v);
        }
        city.housing=Math.max(city.housing,city.residents.size());
        Society.seed(city);
        city.courtsSettled=true;
        data.setDirty();
    }
    void bind(Village city){
        for(var sites:courts.values()){
            var first=sites.getFirst();
            var shop=new ArrayList<SpecialPoint>();
            var home=new ArrayList<SpecialPoint>();
            shop.add(point(SpecialPoint.SELLING_POS,first.counter));
            for(var s:sites){
                if(!s.table())shop.add(point(SpecialPoint.FURNACE,s.fixture));
                shop.add(point(SpecialPoint.CRAFTING_POS,s.work));
                home.add(point(SpecialPoint.SLEEPING_POS,s.bed.rest()));
            }
            MinasCity.bindRoom(city,AtlasVillages.room(town,first.key),town+"/"+first.key,first.work,shop);
            String key=first.key+"_home";
            MinasCity.bindRoom(city,AtlasVillages.room(town,key),town+"/"+key,first.bed.rest(),home);
        }
    }
    boolean near(ServerPlayer p){
        return sites.values().stream().anyMatch(s->s.work.distToCenterSqr(p.position())<=40*40);
    }
    void schedule(ServerLevel l,Marches.Ledger data,Town t,Resident v,int hour,
            Map<String,Scenery.Actor> actors,Map<String,Duty> duties){
        var s=sites.get(v.id);
        var job=Profession.of(t,v);
        var plan=Routine.plan(v,job,hour);
        v.activity=null;
        if(plan==Routine.SUPPER)plan=Routine.FREE;
        BlockPos at=switch(plan){
            case SLEEP -> s.bed.door();
            case WORK -> s.work;
            default -> s.counter;
        };
        if(!l.hasChunkAt(at)||!safe(l,at)||Scenery.claimed(data.realm,at,null))return;
        if(plan==Routine.SLEEP&&(!s.bed.valid(l,data.realm)||v.lodging==null||!v.lodging.bed()))return;
        if(plan==Routine.WORK&&(!l.hasChunkAt(s.fixture)||!l.getBlockState(s.fixture).is(s.table()?Blocks.CRAFTING_TABLE:Blocks.FURNACE))){
            v.activity="Рабочее место недоступно";return;
        }
        String key="mar_local_"+v.id;
        actors.put(key,new Scenery.Actor(key,Scenery.residentType(t,v),v.name+" · "+job.title,
            at.getX(),at.getZ(),"marches_town_"+t.id,null));
        duties.put(key,new Duty(data,t,v,job,at,plan));
    }
    void draw(TownWindow menu,Town t){
        int i=0;
        for(var sites:courts.values()){
            var first=sites.getFirst();
            boolean kitchen=sites.stream().anyMatch(s->s.job.equals("cook"));
            String title=(town.equals(Edoras.CITY)?"Двор":kitchen?"Кухня":"Кузница")+" · Дом "+first.name;
            var pos=first.counter;
            int slot=(i/7)*18+10+i%7;
            menu.icon(slot,town.equals(Edoras.CITY)?Items.CRAFTING_TABLE:kitchen?Items.BREAD:Items.ANVIL,title+" · "+pos.toShortString(),null);
            String names=String.join(", ",sites.stream().map(s->s.name).toList());
            menu.icon(slot+9,Items.RED_BED,names+" · "+first.bed.rest().toShortString(),null);
            i++;
        }
        menu.icon(4,Items.BELL,t.name+" · дворов "+courts.size()+" · жителей "+t.residents.size(),null);
        menu.link(47,town.equals(Edoras.CITY)?TownWindow.Page.HEARTHS:TownWindow.Page.DISTRICTS,Items.MAP);
        menu.link(51,TownWindow.Page.WORK,Items.SMITHING_TABLE);
    }
}
