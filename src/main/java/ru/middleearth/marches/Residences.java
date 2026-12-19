package ru.middleearth.marches;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BedBlockEntity;
import net.minecraft.world.level.block.BedBlock;
import org.millenaire.building.*;
import org.millenaire.village.Village;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Workplaces.*;

/** Immutable addresses for the atlas. Only ordinary village beds are discovered at runtime. */
final class Residences {
    record House(String town,BlockPos anchor,BlockPos entrance,List<BlockPos> beds,BuildingId id,String path) {
        House(String town,BlockPos anchor,BlockPos entrance,List<BlockPos> beds){
            this(town,anchor,entrance,beds,AtlasVillages.room(town,key(anchor)),town+"/"+key(anchor));
        }
        static String key(BlockPos p){return "dwelling_"+p.getX()+"_"+p.getY()+"_"+p.getZ();}
        void bind(Village village){
            var points=new ArrayList<SpecialPoint>();
            if(!entrance.equals(anchor))points.add(MinasCity.point(SpecialPoint.PATH_START_POS,entrance));
            if(issue(this)==null)for(var bed:beds)points.add(MinasCity.point(SpecialPoint.SLEEPING_POS,bed));
            if(!beds.isEmpty()&&town.equals(MinasBakery.CITY)){
                var site=SevenLevels.sites.get(anchor);
                if(site!=null&&site.kind().equals("market"))
                    points.add(MinasCity.point(SpecialPoint.SELLING_POS,site.key()));
            }
            MinasCity.bindRoom(village,id,path,anchor,points);
        }
    }
    private static final Map<String,List<House>> atlas=new HashMap<>();
    private static final Map<BuildingId,String> issues=new HashMap<>();
    static String issue(House h){return h.anchor.equals(h.entrance)?issues.get(h.id):null;}
    private static final Set<BlockPos> inactive=new HashSet<>();
    private static final Map<String,Map<BlockPos,BuildingId>> byBed=new HashMap<>();
    static {
        try(var in=Residences.class.getResourceAsStream("/marches/residences.tsv");
            var reader=new BufferedReader(new InputStreamReader(Objects.requireNonNull(in),StandardCharsets.UTF_8))){
            var ids=new HashSet<BuildingId>();
            var addresses=new ArrayList<>(reader.lines().toList());
            try(var extra=new BufferedReader(new InputStreamReader(Objects.requireNonNull(
                    Residences.class.getResourceAsStream("/marches/alcoves.tsv")),StandardCharsets.UTF_8))){
                addresses.addAll(extra.lines().toList());
            }
            for(String row:addresses){
                if(row.isBlank()||row.startsWith("#"))continue;
                String[] a=row.split(" ");
                var beds=new ArrayList<BlockPos>();
                int end=a.length;
                String reason=a[end-1].startsWith("!")?a[--end]:null;
                for(int i=7;i<end;i+=3)beds.add(read(a,i));
                var h=new House(a[0],read(a,1),read(a,4),List.copyOf(beds));
                if(!ids.add(h.id))throw new IllegalStateException("Duplicate address: "+row);
                atlas.computeIfAbsent(h.town,k->new ArrayList<>()).add(h);
                if(h.anchor.equals(h.entrance)){
                    inactive.addAll(h.beds);
                    issues.put(h.id,switch(Objects.requireNonNull(reason,row)){
                        case "!support" -> "Не подтверждена опора";
                        case "!blocked" -> "Над кроватью занят блок";
                        case "!broken" -> "Кровать неполная";
                        case "!no_aisle" -> "Проход не подтверждён";
                        default -> throw new IllegalStateException(row);
                    });
                }
                var owners=byBed.computeIfAbsent(h.town,k->new HashMap<>());
                for(var bed:beds)if(owners.putIfAbsent(bed,h.id)!=null)
                    throw new IllegalStateException("Two owners: "+row);
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    private static BlockPos read(String[] a,int i){
        return new BlockPos(Integer.parseInt(a[i]),Integer.parseInt(a[i+1]),Integer.parseInt(a[i+2]));
    }
    static List<House> houses(String town){return atlas.getOrDefault(town,List.of());}
    static House current(Town t,House h){
        if(h.beds.isEmpty()&&t.interiors.contains(h.anchor.asLong())){
            var fit=Quarters.selected(t,h.anchor);
            if(fit!=null&&fit.bed()!=null&&t.id.equals(fit.town())){
                var suite=t.apartments.contains(h.anchor.asLong())?Apartments.suites.get(h.anchor):null;
                var beds=suite!=null&&suite.fit().bed()!=null?List.of(fit.bed(),suite.fit().bed()):List.of(fit.bed());
                var room=t.citadel.contains(h.anchor.asLong())?Citadel.rooms.get(h.anchor):null;
                if(room!=null&&room.play()!=null)beds=List.of(fit.bed(),suite.fit().bed(),room.fit().bed());
                return new House(t.id,h.anchor,fit.door(),beds,h.id,h.path);
            }
        }
        if(!t.restored.contains(h.anchor.asLong()))return h;
        var plan=Restoration.plans.get(h.anchor);
        if(plan==null||!t.id.equals(plan.town()))return h;
        return new House(t.id,h.anchor,plan.access(),plan.beds(),h.id,h.path);
    }
    static void bind(Village village,Town town){
        if(town.boundHouses!=village){
            for(var original:houses(town.id)){
                var h=current(town,original);
                if(h!=original)for(var bed:h.beds)byBed.get(town.id).put(bed,h.id);
                h.bind(village);
            }
            town.boundHouses=village;
        }
        for(var bed:town.villageBeds){
            var p=pos(bed);
            var h=new House(town.id,p,p,List.of(p));
            AtlasVillages.include(town.id,h.id);
            h.bind(village);
        }
    }
    static BuildingId home(Town t,Resident person,BuildingId fallback){
        if(person.lodging==null||!person.lodging.bed())return fallback;
        var bed=person.lodging.rest();
        if(t.villageBeds.contains(bed))return AtlasVillages.room(t.id,House.key(pos(bed)));
        return byBed.getOrDefault(t.id,Map.of()).getOrDefault(pos(bed),fallback);
    }
    static Town local(net.minecraft.server.level.ServerPlayer player,Realm r){
        if(player.level().dimension().location().toString().equals(r.dimension)){
            var feet=player.blockPosition();
            House nearest=null;
            double distance=24*24;
            for(var quarter:atlas.values())for(var h:quarter){
                double d=h.entrance.distSqr(feet);
                if(d<distance&&r.towns.containsKey(h.town)){
                    distance=d;
                    nearest=h;
                }
            }
            if(nearest!=null)return r.towns.get(nearest.town);
        }
        return MarketCommands.local(player,r);
    }
    static boolean unavailable(BlockPos bed){return inactive.contains(bed);}
    static boolean indexed(Town town,Place bed){
        return town.villageBeds.contains(bed)||byBed.getOrDefault(town.id,Map.of()).containsKey(pos(bed));
    }

    // The village feature places a single bed per cottage. Inspect existing chunk entities only.
    static boolean collect(ServerLevel level,Realm r,Town t,List<BlockPos> available){
        boolean added=false;
        if(t.atlasVillage&&houses(t.id).isEmpty()){
            for(int x=(t.x-35)>>4;x<=(t.x+35)>>4;x++)for(int z=(t.z-35)>>4;z<=(t.z+35)>>4;z++){
                var chunk=level.getChunkSource().getChunkNow(x,z);
                if(chunk==null)continue;
                for(var e:chunk.getBlockEntities().entrySet()){
                    var p=e.getKey();
                    if(!(e.getValue() instanceof BedBlockEntity)||Math.abs(p.getX()-t.x)>35||Math.abs(p.getZ()-t.z)>35
                        ||!Households.head(level,p)||Households.reserved(level,r,p))continue;
                    // A generated cottage has the bed against a wall and a furnace in the opposite corner.
                    var facing=level.getBlockState(p).getValue(BedBlock.FACING);
                    boolean cottage=false;
                    for(int w=6;w<=10&&!cottage;w+=2)for(int d=2;d<=4;d++){
                        var kiln=p.relative(facing.getCounterClockWise(),w).relative(facing,d);
                        if(level.hasChunkAt(kiln)&&level.getBlockState(kiln).is(net.minecraft.world.level.block.Blocks.FURNACE)){
                            cottage=true;break;
                        }
                    }
                    if(cottage&&t.villageBeds.add(place(p)))added=true;
                }
            }
        }
        for(var p:t.villageBeds)addBed(level,r,t,available,pos(p));
        for(var original:houses(t.id)){
            var h=current(t,original);
            if(!h.anchor.equals(h.entrance))for(var bed:h.beds)addBed(level,r,t,available,bed);
        }
        return added;
    }
    private static void addBed(ServerLevel l,Realm r,Town t,List<BlockPos> available,BlockPos p){
        if(Math.abs(p.getX()-t.x)>64||Math.abs(p.getZ()-t.z)>64||!l.hasChunkAt(p)
            ||!Households.head(l,p)||Households.reserved(l,r,p)||l.getBlockState(p).getValue(BedBlock.OCCUPIED)
            ||available.contains(p))return;
        available.add(p);
    }
}
