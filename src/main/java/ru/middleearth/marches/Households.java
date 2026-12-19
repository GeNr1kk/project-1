package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Workplaces.*;

/** Read existing rooms, including the three beds built for a new family. */
final class Households {
    static boolean head(ServerLevel l,BlockPos p){
        var state=l.getBlockState(p);
        if(!(state.getBlock() instanceof BedBlock)||state.getValue(BedBlock.PART)!=BedPart.HEAD)return false;
        var foot=p.relative(state.getValue(BedBlock.FACING).getOpposite());
        return l.hasChunkAt(foot)&&l.getBlockState(foot).is(state.getBlock())&&l.getBlockState(p.above()).isAir();
    }
    static boolean reserved(ServerLevel l,Realm r,BlockPos p){
        return Scenery.claimed(r,p,null)||l.players().stream().anyMatch(player->
            l.dimension().equals(player.getRespawnDimension())&&player.getRespawnPosition()!=null
            &&player.getRespawnPosition().distSqr(p)<=1);
    }
    private static BlockPos nearest(List<BlockPos> candidates,BlockPos center,int radius){
        return candidates.stream().filter(p->p.distSqr(center)<=radius*radius)
            .min(Comparator.comparingDouble(center::distSqr)).orElse(null);
    }
    private static List<BlockPos> nearby(ServerLevel l,Realm r,BlockPos p,int radius){
        var list=new ArrayList<BlockPos>();
        for(var q:BlockPos.betweenClosed(p.offset(-radius,0,-radius),p.offset(radius,0,radius))){
            if(safe(l,q)&&!Scenery.claimed(r,q,null)&&!l.getBlockState(q.below()).is(BlockTags.BEDS))
                list.add(q.immutable());
        }
        list.sort(Comparator.comparingDouble(p::distSqr));
        return list;
    }
    private static boolean sheltered(ServerLevel l,BlockPos p){
        for(int h=2;h<=10;h++){
            var block=l.getBlockState(p.above(h));
            if(block.isSolidRender(l,p.above(h))||block.is(BlockTags.SLABS)||block.is(BlockTags.STAIRS))return true;
        }
        return false;
    }
    static boolean survey(ServerLevel l,Realm realm,Town t,BlockPos center){
        if(center==null||!l.hasChunkAt(center)||l.getGameTime()<t.nextSurvey)return false;
        t.nextSurvey=l.getGameTime()+400;t.innSeats=null;
        boolean changed=false;
        var used=new HashSet<BlockPos>();
        var house=t.completedSites.get(BuildingUse.HOUSE);
        for(var v:t.residents){
            if(CityCourts.assigned(t,v)){
                if(v.lodging!=null)used.add(pos(v.lodging.rest()));
                continue;
            }
            var home=v.lodging;
            if(home==null)continue;
            var p=pos(home.rest());
            if(!used.add(p)||l.hasChunkAt(p)&&(reserved(l,realm,p)||(home.bed()?!head(l,p):!safe(l,p)))){
                v.lodging=null;changed=true;
            }
        }
        if(t.inn!=null&&l.hasChunkAt(pos(t.inn))&&(!safe(l,pos(t.inn))||Scenery.claimed(realm,pos(t.inn),null))){
            t.inn=t.innDoor=null;changed=true;
        }
        for(var v:t.residents){
            if(!t.fixedCity&&t.built>0&&v.homeX==0&&v.lodging!=null&&v.lodging.bed()){
                var bed=pos(v.lodging.rest());
                if(l.hasChunkAt(bed)&&l.getBlockState(bed.below()).is(Blocks.SPRUCE_PLANKS)
                        &&l.hasChunkAt(bed.south(2))&&Set.of(Blocks.GRINDSTONE,Blocks.BARREL,Blocks.SMITHING_TABLE,Blocks.LOOM).contains(l.getBlockState(bed.south(2)).getBlock())&&!Residences.indexed(t,v.lodging.rest()))
                    changed|=t.villageBeds.add(v.lodging.rest());
            }
        }
        if(!t.atlasVillage&&t.inn!=null&&t.residents.stream().allMatch(v->v.lodging!=null||!v.minor()&&Profession.of(t,v)==null))return changed;
        var beds=new ArrayList<BlockPos>();
        var doors=new ArrayList<BlockPos>();
        var counters=new ArrayList<BlockPos>();
        // No POI queries outside loaded terrain and no block changes to historical cities.
        for(var q:BlockPos.betweenClosed(center.offset(-18,-2,-18),center.offset(18,2,18))){
            if(!l.hasChunkAt(q))continue;
            var state=l.getBlockState(q);
            if(state.isAir())continue;
            if(state.getBlock() instanceof BedBlock&&head(l,q)&&!Residences.unavailable(q)&&!state.getValue(BedBlock.OCCUPIED)
                    &&!reserved(l,realm,q))beds.add(q.immutable());
            if(state.is(BlockTags.WOODEN_DOORS)&&state.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER){
                var side=state.getValue(DoorBlock.FACING);
                var a=q.relative(side);var b=q.relative(side.getOpposite());
                var outside=a.distSqr(center)<b.distSqr(center)?a:b;
                if(safe(l,outside))doors.add(outside);
            }
            if(state.is(Blocks.SMOKER)||state.is(Blocks.BARREL)||BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().equals("barrel"))
                counters.add(q.immutable());
        }
        if(!MinasBakery.CITY.equals(t.id)&&!Delving.CITY.equals(t.id))changed|=Residences.collect(l,realm,t,beds);
        beds.sort(Comparator.comparingDouble(center::distSqr));
        counters.sort(Comparator.comparingDouble(center::distSqr));
        if(t.inn==null){
            for(var bar:counters){
                if(Scenery.claimed(realm,bar,null))continue;
                var spot=nearby(l,realm,new BlockPos(bar.getX(),center.getY(),bar.getZ()),2).stream()
                    .filter(q->sheltered(l,q)).findFirst().orElse(null);
                if(spot==null)continue;
                var entry=nearest(doors,spot,11);
                t.inn=place(spot);t.innDoor=entry==null?null:place(entry);
                changed=true;break;
            }
        }
        for(var v:t.residents){
            if(CityCourts.assigned(t,v))continue;
            if(v.lodging!=null||!v.minor()&&Profession.of(t,v)==null)continue;
            if(house!=null&&v.homeX!=0){
                var entry=new BlockPos(v.homeX,house.y(),v.homeZ);
                for(int dx=-1;dx<=1;dx++){
                    var p=pos(house).offset(dx,0,0);
                    if(!l.hasChunkAt(p)||!head(l,p)||reserved(l,realm,p)||used.contains(p)
                            ||l.getBlockState(p).getValue(BedBlock.OCCUPIED)||!safe(l,entry))continue;
                    v.lodging=new Lodging(place(entry),place(p),true);used.add(p);changed=true;break;
                }
                if(v.lodging!=null||!l.hasChunkAt(pos(house)))continue;
            }
            for(var p:beds){
                if(used.contains(p))continue;
                var entry=nearest(doors,p,10);
                if(entry==null)entry=nearby(l,realm,p,1).stream().findFirst().orElse(null);
                if(entry==null)continue;
                v.lodging=new Lodging(place(entry),place(p),true);used.add(p);changed=true;break;
            }
            if(v.lodging!=null)continue;
            // Spare places in the same guest rooms, or side alcoves in the underground halls.
            var rooms=new ArrayList<>(beds);
            // Workshops on the outskirts can lie outside the central survey.
            for(var occupant:t.residents){
                var home=occupant.lodging;
                if(home==null||!home.bed())continue;
                var bed=pos(home.rest());
                if(l.hasChunkAt(bed)&&head(l,bed)&&!rooms.contains(bed))rooms.add(bed);
            }
            if(t.inn!=null)rooms.add(pos(t.inn));
            // Pre-0.10 workshops have a chest on the left and space for bedrolls on the right.
            if(!t.fixedCity&&t.built>0&&t.warehouseY!=Integer.MIN_VALUE&&house==null){
                var shelf=new BlockPos(t.warehouseX,t.warehouseY,t.warehouseZ);
                if(l.hasChunkAt(shelf)&&l.getBlockState(shelf).is(Blocks.CHEST)
                        &&l.getBlockState(shelf.below()).is(Blocks.SPRUCE_PLANKS))rooms.add(shelf.east());
            }
            if(rooms.isEmpty())rooms.add(center);
            for(var door:doors)if(rooms.size()<8)rooms.add(door);
            for(var room:rooms){
                var rest=nearby(l,realm,room,5).stream().filter(q->sheltered(l,q)
                    &&used.stream().noneMatch(p->p.distSqr(q)<4)&&!q.equals(center)
                    &&(t.inn==null||q.distSqr(pos(t.inn))>=4)).findFirst().orElse(null);
                if(rest==null)continue;
                var entry=nearest(doors,room,10);
                v.lodging=new Lodging(place(entry==null?rest:entry),place(rest),false);
                used.add(rest);changed=true;break;
            }
        }
        return changed;
    }
    static BlockPos evening(ServerLevel l,Realm r,Town t,Resident v){
        if(t.inn==null)return null;
        var inn=pos(t.inn);
        if(!safe(l,inn))return null;
        if("innkeeper".equals(v.job))return inn;
        if(t.innSeats==null){
            // Flood only the room containing the counter. Leave a block between
            // neighbours where possible, and keep the serving position free.
            var open=new ArrayDeque<BlockPos>();
            var seen=new HashSet<BlockPos>();
            var floor=new ArrayList<BlockPos>();
            open.add(inn);seen.add(inn);
            while(!open.isEmpty()){
                var p=open.remove();
                for(var d:Direction.Plane.HORIZONTAL){
                    var next=p.relative(d);
                    if(!seen.add(next)||next.distSqr(inn)>36||!safe(l,next)
                            ||Scenery.claimed(r,next,null)||!sheltered(l,next))continue;
                    floor.add(next);open.add(next);
                }
            }
            var seats=new ArrayList<BlockPos>();
            seats.add(inn);
            for(int spacing:new int[]{4,2,1})for(var p:floor){
                if(seats.stream().noneMatch(q->p.distSqr(q)<spacing))seats.add(p);
            }
            t.innSeats=seats.stream().skip(1).map(Workplaces::place).toList();
        }
        int index=0;
        for(var resident:t.residents){
            if(resident==v)break;
            if(!"innkeeper".equals(resident.job)&&resident.employer.isEmpty()&&Profession.of(t,resident)!=null)index++;
        }
        if(index>=t.innSeats.size())return null;
        var seat=pos(t.innSeats.get(index));
        return safe(l,seat)?seat:null;
    }
    static void rememberDoor(Mob mob,BlockPos entry){
        mob.getPersistentData().putLong("marches_door",entry.asLong());
    }
    static void leave(Mob mob,Routine next){
        if(mob.isSleeping()&&next==Routine.SLEEP)return;
        if(mob.getTags().contains("marches_inn")&&next==Routine.SUPPER)return;
        mob.removeTag("marches_bedroll");
        if(mob.isSleeping())mob.stopSleeping();
        if(mob.removeTag("marches_inn"))mob.setNoAi(false);
        var data=mob.getPersistentData();
        if(!data.contains("marches_door"))return;
        var door=BlockPos.of(data.getLong("marches_door"));
        data.remove("marches_door");mob.setNoAi(false);
        if(mob.level() instanceof ServerLevel l&&safe(l,door)&&mob.blockPosition().distSqr(door)<=144)
            mob.teleportTo(door.getX()+.5,door.getY(),door.getZ()+.5);
    }
    static void sleep(ServerLevel l,Mob mob,Resident v){
        var home=v.lodging;
        var rest=pos(home.rest());
        if(!l.hasChunkAt(rest))return;
        // A district can unload between bedtime and the morning update.
        // Reuse the empty-bed check only for surveyed homes with loaded entities.
        if(home.bed()&&Restoration.managed(v)&&head(l,rest)&&l.getBlockState(rest).getValue(BedBlock.OCCUPIED))
            MinasHomes.releaseEmptyBed(l,new MinasHomes.Bed(rest,pos(home.entrance())));
        if(home.bed()?!head(l,rest)||l.getBlockState(rest).getValue(BedBlock.OCCUPIED):!safe(l,rest)){
            v.activity="Ночлег занят";return;
        }
        if(!home.bed())mob.addTag("marches_bedroll");
        rememberDoor(mob,pos(home.entrance()));
        mob.getNavigation().stop();mob.setNoAi(true);mob.startSleeping(rest);
        v.activity=home.bed()?"Спит дома":"Спит на ночлеге";
    }
}
