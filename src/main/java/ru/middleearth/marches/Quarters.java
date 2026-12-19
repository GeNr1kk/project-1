package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Restoration.*;
import static ru.middleearth.marches.Workplaces.*;

/** Static additions to the restored atlas. Never rebuild a completed interior. */
final class Quarters {
    record Fit(String town,BlockPos key,String style,BlockPos door,boolean repaired,
               Map<BlockPos,BlockState> blocks,BlockPos station,BlockPos bed){
        boolean cityRoom(){return style.startsWith("city_")||hall();}
        boolean hall(){return style.startsWith("hall_");}
        boolean terrace(){return style.startsWith("terrace_");}
    }
    static BlockState parse(String[] spec){
        var state=block("minecraft:"+spec[0]).defaultBlockState();
        if(state.is(Blocks.LANTERN)&&spec.length==2&&"hanging".equals(spec[1]))
            return state.setValue(LanternBlock.HANGING,true);
        if(spec.length==2)state=state.setValue(StairBlock.FACING,Direction.byName(spec[1]));
        if(state.getBlock() instanceof BedBlock){
            var part=BedPart.valueOf(spec[2].toUpperCase(Locale.ROOT));
            state=state.setValue(BedBlock.FACING,Direction.byName(spec[1])).setValue(BedBlock.PART,part);
        }
        if(state.getBlock() instanceof DoorBlock)
            state=state.setValue(DoorBlock.FACING,Direction.byName(spec[1]))
                .setValue(DoorBlock.HALF,DoubleBlockHalf.valueOf(spec[2].toUpperCase(Locale.ROOT)));
        return state;
    }
    private static final Map<String,Integer> addedRooms=new HashMap<>();
    static int capacity(String town){
        // A furnished address can host one worker. The number of active
        // actors remains bounded separately in Restoration.nearbyResidents.
        int limit=town.equals(MinasBakery.CITY)?360:720;
        return 40+Math.min(limit,addedRooms.getOrDefault(town,0))+(town.equals(MinasBakery.CITY)?Apartments.beds:0);
    }
    static final Map<BlockPos,Fit> plans=new LinkedHashMap<>();
    private static final Map<BlockPos,Fit> compact=new HashMap<>();
    static Collection<Fit> alternatives(){return Collections.unmodifiableCollection(compact.values());}
    static Fit selected(Realm.Town t,BlockPos key){
        return t.compactHalls!=null&&t.compactHalls.contains(key.asLong())
            ?compact.getOrDefault(key,plans.get(key)):plans.get(key);
    }
    static final Map<BlockPos,Fit> details=new HashMap<>();
    static final Map<Long,List<Fit>> chunks=new HashMap<>();
    static {
        for(String source:List.of("quarters","hall_options"))for(String line:file(source)){
            var a=line.split(" ");
            var changes=new LinkedHashMap<BlockPos,BlockState>();
            BlockPos station=null,bed=null;
            for(int i=5;i<a.length;i++){
                String[] pair=a[i].split("=");
                BlockPos p=read(pair[0]);
                String[] spec=pair[1].split("/");
                var state=parse(spec);
                if(state.getBlock() instanceof BedBlock&&state.getValue(BedBlock.PART)==BedPart.HEAD)bed=p;
                if(changes.put(p,state)!=null)throw new IllegalStateException(line);
                if(("hall_"+spec[0]).equals(a[2])||("city_"+spec[0]).equals(a[2])||spec[0].equals(a[2])||("terrace_"+spec[0]).equals(a[2]))station=p;
            }
            var fit=new Fit(a[0],read(a[1]),a[2],read(a[3]),a[4].equals("1"),changes,station,bed);
            // One address, one household. Alternatives never add capacity.
            if(source.equals("hall_options")){
                var main=plans.get(fit.key);
                if(main==null||!main.hall()||!main.town.equals(fit.town)||!main.door.equals(fit.door)
                        ||!main.style.equals(fit.style)||fit.repaired||station==null||bed==null
                        ||compact.putIfAbsent(fit.key,fit)!=null)throw new IllegalStateException(line);
                continue;
            }
            if(plans.put(fit.key,fit)!=null)throw new IllegalStateException(line);
            if(fit.cityRoom()){
                if(station==null||trade(fit)==null||fit.hall()&&bed==null)throw new IllegalStateException(line);
                addedRooms.merge(fit.town,1,Integer::sum);
            }
            chunks.computeIfAbsent(ChunkPos.asLong(fit.key),k->new ArrayList<>()).add(fit);
        }
        for(String row:file("workshop_details")){
            var a=row.split(" ");
            var f=Objects.requireNonNull(plans.get(read(a[0])));
            var parts=new LinkedHashMap<BlockPos,BlockState>();
            for(int i=1;i<a.length;i++){
                var v=a[i].split("=");
                parts.put(read(v[0]),parse(v[1].split("/")));
            }
            details.put(f.key,new Fit(f.town,f.key,"details",f.door,false,parts,null,null));
        }
    }
    static boolean detail(ServerLevel l,Marches.Ledger data,Fit f){
        var extra=details.get(f.key);
        if(extra==null)return false;
        var t=data.realm.towns.get(f.town);
        if(t==null||!t.interiors.contains(f.key.asLong())||!loaded(l,f.station)
                ||!l.getBlockState(f.station).is(f.blocks.get(f.station).getBlock()))return false;
        return apply(l,data,extra,true);
    }
    // The second survey covers level floors only. Recheck the actual world,
    // including player changes, without loading chunks or changing doors.
    static Set<BlockPos> hallFloor(ServerLevel l,Fit f){
        var open=new HashSet<BlockPos>();
        var queue=new ArrayDeque<BlockPos>();
        if(!safe(l,f.door))return open;
        open.add(f.door);
        queue.add(f.door);
        while(!queue.isEmpty()){
            var p=queue.removeFirst();
            for(var side:Direction.Plane.HORIZONTAL){
                var next=p.relative(side);
                if(next.distManhattan(f.door)>10||open.contains(next)||f.blocks.containsKey(next)
                        ||f.blocks.containsKey(next.above())||!safe(l,next))continue;
                open.add(next);
                queue.addLast(next);
            }
        }
        return open;
    }

    static boolean accessible(ServerLevel l,Fit f){
        var floor=hallFloor(l,f);
        return floor.size()>=5 && List.of(f.station,f.bed).stream().allMatch(target->
            Direction.Plane.HORIZONTAL.stream().map(target::relative).anyMatch(floor::contains));
    }

    static boolean apply(ServerLevel l,Marches.Ledger data,Fit f){
        if(apply(l,data,f,false))return true;
        var other=compact.get(f.key);
        if(other==null||plans.get(f.key)!=f)return false;
        var town=data.realm.towns.get(f.town);
        if(town==null||town.interiors.contains(f.key.asLong())||!apply(l,data,other,false))return false;
        if(town.compactHalls==null)town.compactHalls=new HashSet<>();
        town.compactHalls.add(f.key.asLong());
        data.setDirty();
        return true;
    }
    static boolean apply(ServerLevel l,Marches.Ledger data,Fit f,boolean upgrade){
        var t=data.realm.towns.get(f.town);
        long id=f.key.asLong();
        if(t==null)return false;
        if(f.style.equals("details")&&t.workshopDetails==null)t.workshopDetails=new HashSet<>();
        var completed=f.style.equals("details")?t.workshopDetails:f.style.equals("citadel")?t.citadel:upgrade?t.apartments:t.interiors;
        if(t.external||!t.fixedCity||completed.contains(id)||f.repaired&&!t.restored.contains(id))return false;
        if(!loaded(l,f.key)||!loaded(l,f.door)||!safe(l,f.door)||protectedAt(l,data.realm,f.door)
                ||Households.reserved(l,data.realm,f.key))return false;
        // A surveyed furnace identifies the room. It is never a placement
        // target. Keep the ordinary block-entity guard for every actual edit.
        if(protectedAt(l,data.realm,f.key)&&!((f.cityRoom()&&f.bed!=null||f.style.equals("details"))
                &&l.getBlockState(f.key).is(Blocks.FURNACE)&&!f.blocks.containsKey(f.key)))return false;
        for(var p:f.blocks.keySet()){
            if(!loaded(l,p)||protectedAt(l,data.realm,p))return false;
            var before=l.getBlockState(p);
            var after=f.blocks.get(p);
            if(after.is(Blocks.OAK_DOOR)&&f.terrace()){
                // Only align the mismatched upper leaf. Preserve open state and hinge below.
                var lower=l.getBlockState(p.below());
                if(!before.is(Blocks.OAK_DOOR)||!lower.is(Blocks.OAK_DOOR)
                        ||before.getValue(DoorBlock.HALF)!=DoubleBlockHalf.UPPER
                        ||lower.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER
                        ||lower.getValue(DoorBlock.FACING)!=after.getValue(DoorBlock.FACING)
                        ||before.getValue(DoorBlock.POWERED)||lower.getValue(DoorBlock.POWERED)
                        ||protectedAt(l,data.realm,p.below()))return false;
            }else if(after.getBlock() instanceof DoorBlock){
                if(!before.is(Blocks.DARK_OAK_FENCE_GATE)||before.getValue(FenceGateBlock.POWERED)
                        ||before.getValue(FenceGateBlock.OPEN))return false;
                if(after.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER&&!after.canSurvive(l,p))return false;
            }else if(!before.isAir())return false;
            if(upgrade&&(f.style.equals("details")?!(after.getBlock() instanceof FlowerPotBlock)&&!after.is(Blocks.LANTERN):p.getY()==f.key.getY())&&!safe(l,p))return false;
            if((f.terrace()||f.cityRoom())&&(p.equals(f.station)||after.is(Blocks.BARREL)||after.is(Blocks.BOOKSHELF))
                    &&!safe(l,p))return false;
            // Indoor plants require the planned cabinet underneath, checked again after placement.
            boolean shelfPlant=after.getBlock() instanceof FlowerPotBlock&&f.blocks.containsKey(p.below());
            if(!upgrade&&f.bed!=null&&!shelfPlant&&!(after.getBlock() instanceof DoorBlock)&&!after.is(Blocks.LANTERN)
                    &&!safe(l,p))return false;
            if(!l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,new AABB(p)).isEmpty())return false;
        }
        for(var v:t.residents){
            if(v.workplace!=null&&f.blocks.containsKey(pos(v.workplace)))return false;
            if(v.lodging!=null&&f.blocks.containsKey(pos(v.lodging.entrance())))return false;
        }
        if(f.hall()&&!accessible(l,f))return false;
        var old=new LinkedHashMap<BlockPos,BlockState>();
        for(var e:f.blocks.entrySet()){
            var p=e.getKey();
            var target=e.getValue();
            if(target.is(Blocks.OAK_DOOR)&&f.terrace()){
                target=l.getBlockState(p.below()).setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER);
                if(l.getBlockState(p).equals(target))continue;
            }
            old.put(p,l.getBlockState(p));
            if(!l.setBlock(p,target,2|16|32)){
                old.forEach((q,state)->l.setBlock(q,state,2|16|32));
                return false;
            }
        }
        if((upgrade||f.terrace()||f.cityRoom())&&f.blocks.keySet().stream().anyMatch(p->!l.getBlockState(p).canSurvive(l,p))){
            old.forEach((q,state)->l.setBlock(q,state,2|16|32));
            return false;
        }
        if(f.bed!=null){
            t.boundHouses=null;
            t.linked=false;
            t.nextSurvey=0;
        }
        completed.add(id);
        data.setDirty();
        return true;
    }
    static void visit(ServerLevel l,Marches.Ledger data,Set<Long> nearby){
        int budget=12;
        for(long k:nearby)for(Fit f:chunks.getOrDefault(k,List.of())){
            if(apply(l,data,f)&&(--budget==0||f.blocks.size()>60))return;
            if(detail(l,data,f)&&--budget==0)return;
            var suite=Apartments.suites.get(f.key);
            if(suite!=null&&Apartments.install(l,data,suite)&&--budget==0)return;
            var room=Citadel.rooms.get(f.key);
            if(room!=null&&Citadel.visit(l,data,room)&&(--budget==0||room.fit().blocks().size()>60))return;
        }
    }
    static String trade(Fit f){
        return switch(f.cityRoom()||f.terrace()?f.style.substring(f.style.indexOf('_')+1):f.style){
            case "smithing_table" -> "smith";
            case "stonecutter" -> "builder";
            case "smoker" -> "cook";
            default -> null;
        };
    }
}
