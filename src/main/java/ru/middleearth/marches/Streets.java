package ru.middleearth.marches;

import java.util.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.MinecraftServer;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.Node;
import static ru.middleearth.marches.Workplaces.*;
import static ru.middleearth.marches.CivicDay.Act;

/** Short, walkable legs for visits. No tickets or teleportation. Only unprotected wooden doors can be opened. */
final class Streets {
    private static final Map<Mob,Trip> trips=new WeakHashMap<>();
    private static final class Trip {
        final BlockPos goal;
        final Act act;
        BlockPos end,previous;
        long retry;
        int stalls;
        boolean finalLeg;
        Trip(BlockPos goal,Act act){this.goal=goal;this.act=act;}
    }
    static void cancel(Mob mob){trips.remove(mob);}
    private static boolean acceptable(ServerLevel l,Duty d,BlockPos q,boolean cover){
        return safe(l,q)&&(!cover||!l.canSeeSky(q.above()))&&!Scenery.claimed(d.data().realm,q,null)
                &&!Wards.secured(l,q)&&!Wards.secured(l,q.below());
    }
    private record Opened(DoorBlock block,long until){}
    private static final Map<ServerLevel,Map<BlockPos,Opened>> opened=new WeakHashMap<>();
    private static boolean allowed(ServerLevel l,BlockPos p){
        return l.getBlockState(p).is(BlockTags.WOODEN_DOORS)&&!Wards.secured(l,p)&&!Wards.secured(l,p.above())
            &&!Scenery.claimed(Marches.ledger(l.getServer()).realm,p,null);
    }
    static void tick(MinecraftServer server){
        for(var level:server.getAllLevels()){
            var doors=opened.get(level);
            if(doors==null||doors.isEmpty())continue;
            doors.entrySet().removeIf(entry->{
                var p=entry.getKey();var old=entry.getValue();
                if(level.getGameTime()<old.until)return false;
                if(!level.hasChunkAt(p))return false;
                var state=level.getBlockState(p);
                if(state.getBlock()!=old.block||!state.getValue(DoorBlock.OPEN)
                        ||state.getValue(DoorBlock.POWERED)||!allowed(level,p))return true;
                if(!level.getEntitiesOfClass(LivingEntity.class,new AABB(p).expandTowards(0,1,0).inflate(.35)).isEmpty())return false;
                old.block.setOpen(null,level,state,p,false);
                return true;
            });
        }
        for(var entry:trips.entrySet()){
            var m=entry.getKey();
            if(m==null||!m.isAlive()||!(m.level() instanceof ServerLevel l)||l.getServer()!=server)continue;
            var nav=m.getNavigation();
            var path=nav.getPath();
            if(path==null||path.isDone()||!path.getTarget().equals(entry.getValue().end))continue;
            for(int i=path.getNextNodeIndex();i<Math.min(path.getNodeCount(),path.getNextNodeIndex()+2);i++){
                var p=path.getNodePos(i);
                if(p.distSqr(m.blockPosition())>4||!l.hasChunkAt(p))continue;
                var state=l.getBlockState(p);
                if(!(state.getBlock() instanceof DoorBlock door)||state.getValue(DoorBlock.HALF)!=DoubleBlockHalf.LOWER)continue;
                if(!allowed(l,p)){nav.stop();break;}
                if(!state.getValue(DoorBlock.OPEN)&&!state.getValue(DoorBlock.POWERED)){
                    door.setOpen(m,l,state,p,true);
                    opened.computeIfAbsent(l,x->new HashMap<>()).put(p,new Opened(door,l.getGameTime()+40));
                }
            }
        }
    }
    private static boolean valid(ServerLevel l,Path path){
        if(path==null||!path.canReach())return false;
        for(int i=0;i<path.getNodeCount();i++){
            var p=path.getNodePos(i);
            if(!l.hasChunkAt(p))return false;
            var state=l.getBlockState(p);
            if(state.getBlock() instanceof DoorBlock&&!allowed(l,state.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER?p:p.below()))return false;
        }
        return true;
    }
    // When the navigation range or an occupied goal rejects an entire set,
    // search the connected pedestrian surface. Never cut a diagonal corner.
    private static Path connected(ServerLevel l,Mob m,Duty d,Set<BlockPos> goals,boolean cover){
        var start=m.blockPosition();
        var queue=new ArrayDeque<BlockPos>();
        var previous=new HashMap<BlockPos,BlockPos>();
        queue.add(start);previous.put(start,start);
        while(!queue.isEmpty()&&previous.size()<480){
            var at=queue.remove();
            for(var dir:Direction.Plane.HORIZONTAL){
                var ahead=at.relative(dir);
                if(!l.hasChunkAt(ahead)||ahead.distSqr(start)>18*18)continue;
                for(int dy:new int[]{0,1,-1}){
                    var next=ahead.above(dy);
                    if(previous.containsKey(next))break;
                    var state=l.getBlockState(next);
                    boolean doorway=state.getBlock() instanceof DoorBlock
                            &&state.getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER
                            &&allowed(l,next)&&l.getBlockState(next.below()).isFaceSturdy(l,next.below(),Direction.UP)
                            &&(state.getValue(DoorBlock.OPEN)||!state.getValue(DoorBlock.POWERED));
                    if(!doorway&&!safe(l,next))continue;
                    if(dy>0&&!l.getBlockState(at.above(2)).isAir()
                            ||dy<0&&!l.getBlockState(next.above(2)).isAir()
                            ||Scenery.claimed(d.data().realm,next,null))break;
                    previous.put(next,at);
                    if(!doorway&&(cover?!l.canSeeSky(next.above()):goals.contains(next))){
                        var nodes=new ArrayList<Node>();
                        for(var q=next;!q.equals(start);q=previous.get(q))
                            nodes.add(new Node(q.getX(),q.getY(),q.getZ()));
                        Collections.reverse(nodes);
                        return new Path(nodes,next,true);
                    }
                    queue.add(next);break;
                }
            }
        }
        return null;
    }
    private static Path route(ServerLevel l,Mob m,Duty d,Trip trip,boolean cover){
        var nav=m.getNavigation();
        if(!(nav instanceof GroundPathNavigation walk))return search(l,m,d,trip,cover);
        boolean previous=walk.canOpenDoors();
        try{
            walk.setCanOpenDoors(true);
            return search(l,m,d,trip,cover);
        }finally{walk.setCanOpenDoors(previous);}
    }
    private static Path search(ServerLevel l,Mob m,Duty d,Trip trip,boolean cover){
        var nav=m.getNavigation();
        var start=m.blockPosition();
        var goal=d.at();
        var choices=new LinkedHashSet<BlockPos>();
        int radius=trip.act==Act.HOME||trip.act==Act.FAMILY||trip.act==Act.LEARN?1:2;
        for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            var q=goal.offset(x,0,z);
            if(!acceptable(l,d,q,cover))continue;
            if(q.equals(goal)||l.clip(new net.minecraft.world.level.ClipContext(q.getCenter(),goal.getCenter(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,m))
                    .getType()==net.minecraft.world.phys.HitResult.Type.MISS)choices.add(q);
        }
        trip.finalLeg=true;
        var path=choices.isEmpty()?null:nav.createPath(choices,0);
        if(valid(l,path))return path;
        if(cover||!choices.isEmpty()&&start.distSqr(goal)<18*18){
            path=connected(l,m,d,choices,cover);
            if(path!=null)return path;
        }
        // Long journeys may exceed the navigation range. Accept a waypoint
        // only if it advances the resident by at least two blocks.
        double distance=Math.sqrt(start.distSqr(goal));
        if(distance<7)return null;
        trip.finalLeg=false;
        for(int stride:new int[]{12,6}){
            var mid=BlockPos.containing(start.getCenter().lerp(goal.getCenter(),Math.min(.8,stride/distance)));
            choices.clear();
            for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)for(int y=-2;y<=2;y++){
                var q=mid.offset(x,y,z);
                if(q.distSqr(goal)<(distance-2)*(distance-2)&&acceptable(l,d,q,false))choices.add(q);
            }
            path=choices.isEmpty()?null:nav.createPath(choices,0);
            if(valid(l,path))return path;
        }
        return null;
    }
    private static boolean reached(Mob m,BlockPos q){
        return m.blockPosition().distSqr(q)<=1&&Math.abs(m.getY()-q.getY())<.65;
    }
    static boolean arrive(ServerLevel l,Mob m,Duty d){
        var v=d.person();
        var act=d.visit().act();
        boolean danger=act==Act.REFUGE;
        boolean cover=danger||act==Act.SHELTER;
        var trip=trips.get(m);
        if(trip==null||!trip.goal.equals(d.at())||trip.act!=act){
            trip=new Trip(d.at(),act);trips.put(m,trip);
            m.getNavigation().stop();
        }
        var here=m.blockPosition();
        if(cover&&acceptable(l,d,here,true)&&(!danger||l.getEntitiesOfClass(Mob.class,
                m.getBoundingBox().inflate(6),enemy->enemy.getTarget()==m&&enemy.hasLineOfSight(m)).isEmpty()))return true;
        // Furniture occupies the focus block. Stay at a usable seat within
        // sight of the desk even if another pupil now owns the approach tile.
        if(act==Act.PUBLIC&&here.getY()==d.visit().focus().getY()&&here.distSqr(d.visit().focus())<=16
                &&acceptable(l,d,here,false)){
            var sight=l.clip(new net.minecraft.world.level.ClipContext(m.getEyePosition(),d.visit().focus().getCenter(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,m));
            if(sight.getType()==net.minecraft.world.phys.HitResult.Type.MISS||sight.getBlockPos().equals(d.visit().focus()))return true;
        }
        if((reached(m,d.at())||trip.finalLeg&&trip.end!=null&&reached(m,trip.end))
                &&(!cover||!l.canSeeSky(m.blockPosition().above()))){
            trip.stalls=0;
            return true;
        }
        v.activity=switch(act){
            case INN->"Идёт в трактир";case MARKET->"Идёт на рынок";case REFUGE->"Уходит от опасности";
            case FAMILY->"Возвращается к семье";case SHELTER->"Прячется от непогоды";default->"В пути · "+d.visit().label();
        };
        long tick=l.getGameTime();
        if(tick<trip.retry){v.activity="Ожидает свободный проход";return false;}
        var nav=m.getNavigation();
        if(m.blockPosition().equals(trip.previous))trip.stalls++;else trip.stalls=0;
        trip.previous=m.blockPosition();
        if(trip.stalls<3&&!nav.isDone()&&trip.end!=null&&trip.end.equals(nav.getTargetPos()))return false;
        nav.stop();
        var path=route(l,m,d,trip,cover);
        if(path!=null&&trip.stalls<6){
            trip.end=path.getTarget();
            if(nav.moveTo(path,danger?1.23:v.minor()?1.02:.86))return false;
        }
        trip.retry=tick+80;
        trip.stalls=0;trip.end=null;
        if(!cover&&act!=Act.HOME&&act!=Act.PUBLIC){
            v.missedVisit=place(d.visit().focus());v.visitRetry=tick+240;
        }
        v.activity="Проход закрыт";
        return false;
    }
}
