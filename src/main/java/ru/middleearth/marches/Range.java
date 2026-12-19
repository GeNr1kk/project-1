package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.levelgen.Heightmap;

final class Range {
    static boolean inHunt(MordorHost wolf,WildBeast prey){
        var data=wolf.getPersistentData();
        if(!data.contains("marches_den"))data.putLong("marches_den",wolf.blockPosition().asLong());
        return prey.blockPosition().distSqr(BlockPos.of(data.getLong("marches_den")))<=64*64;
    }
    static boolean horse(net.minecraft.world.entity.Entity m){
        return m.getType()==EntityType.HORSE&&m.getTags().contains("marches_wild");
    }
    static String species(net.minecraft.world.entity.Entity m){
        return horse(m)?"rohan_horse":BuiltInRegistries.ENTITY_TYPE.getKey(m.getType()).getPath();
    }
    static boolean free(Horse h){
        return !h.isTamed()&&!h.isLeashed()&&!h.isVehicle()&&!h.isPassenger()&&!h.isSaddled();
    }
    private static final Set<Horse> joined=Collections.newSetFromMap(new WeakHashMap<>());
    static void horses(EntityTickEvent.Post event){
        if(!(event.getEntity() instanceof Horse h)||!horse(h)||!(h.level() instanceof ServerLevel l))return;
        if(joined.add(h))h.goalSelector.addGoal(4,new HerdGoal(h));
        if(free(h))track(h,l);
    }
    // Legacy alpha.2 entity. Convert only on the server after its chunk has loaded.
    static void upgrade(WildBeast legacy,ServerLevel l){
        var data=legacy.getPersistentData();
        var h=legacy.convertTo(EntityType.HORSE,true);
        if(h==null)return;
        h.finalizeSpawn(l,l.getCurrentDifficultyAt(h.blockPosition()),net.minecraft.world.entity.MobSpawnType.CONVERSION,null);
        h.setAge(0);
        h.addTag("marches_wild");
        h.getPersistentData().putLong("marches_pasture",data.contains("marches_pasture")?
            data.getLong("marches_pasture"):h.blockPosition().asLong());
    }
    static final class HerdGoal extends Goal {
        final PathfinderMob beast;
        BlockPos waypoint;
        int retry,stop;
        HerdGoal(PathfinderMob b){beast=b;setFlags(EnumSet.of(Flag.MOVE));}
        public boolean canUse(){
            if(beast instanceof Horse h&&!free(h))return false;
            if(beast.tickCount<retry||!beast.getTags().contains("marches_wild"))return false;
            retry=beast.tickCount+65+beast.getId()%25;
            var l=(ServerLevel)beast.level();
            var data=beast.getPersistentData();
            if(!data.contains("marches_pasture"))return false;
            var home=BlockPos.of(data.getLong("marches_pasture"));
            long time=l.getDayTime()%24000;
            int dir=time<6000?1:time<12000?-1:0;
            int dx=((home.getX()^home.getZ())&1)==0?dir*36:0;
            int dz=dx==0?dir*36:0;
            var destination=home.offset(dx+beast.getId()%5-2,0,dz+(beast.getId()/5)%5-2);
            double x=destination.getX()-beast.getX(),z=destination.getZ()-beast.getZ();
            double dist=Math.hypot(x,z);
            if(dist<5)return false;
            for(int angle:new int[]{0,45,-45}){
                double a=Math.atan2(z,x)+Math.toRadians(angle),step=Math.min(12,dist);
                var q=beast.blockPosition().offset((int)Math.round(step*Math.cos(a)),0,(int)Math.round(step*Math.sin(a)));
                if(!l.hasChunksAt(q.offset(-2,0,-2),q.offset(2,0,2)))continue;
                var b=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,q);
                if(Math.abs(b.getY()-beast.getY())>6||!WildServer.ground(l,b)
                    ||StaticMap.nearCity(b.getX(),b.getZ(),b.getX(),b.getZ(),300))continue;
                waypoint=b;return true;
            }
            return false;
        }
        public void start(){
            stop=beast.tickCount+90;
            beast.getNavigation().moveTo(waypoint.getX()+.5,waypoint.getY(),waypoint.getZ()+.5,.93);
        }
        public boolean canContinueToUse(){return (!(beast instanceof Horse h)||free(h))&&beast.tickCount<stop&&!beast.getNavigation().isDone();}
        public void stop(){beast.getNavigation().stop();}
    }
    record Print(BlockPos at,String name,String toward,long born,long expires,boolean predator){}
    static final Map<ServerLevel,Deque<Print>> paths=new WeakHashMap<>();
    private static final Map<Mob,BlockPos> previous=new WeakHashMap<>();
    static void track(Mob m,ServerLevel l){
        if(!m.onGround()||m.tickCount%10!=0)return;
        var b=m.blockPosition();var old=previous.putIfAbsent(m,b);
        if(old==null||old.distSqr(b)<9)return;
        previous.put(m,b);
        if(old.distSqr(b)>100)return;
        var page=Wild.byId.get(species(m));
        if(page==null)return;
        int dx=b.getX()-old.getX(),dz=b.getZ()-old.getZ();
        String direction=Math.abs(dx)>Math.abs(dz)?(dx>0?"восток":"запад"):(dz>0?"юг":"север");
        var prints=paths.computeIfAbsent(l,k->new ArrayDeque<>());
        while(prints.size()>=512)prints.removeFirst();
        prints.addLast(new Print(old,page.name(),direction,l.getGameTime(),l.getGameTime()+(l.isRainingAt(old)?500:1800),m instanceof MordorHost));
    }
    // Only check loaded ground once per second per level, regardless of player count.
    private static final Map<ServerLevel,Long> checked=new WeakHashMap<>();
    static void weather(ServerLevel l,Deque<Print> prints,long now){
        if(now-checked.getOrDefault(l,-20L)<20)return;
        checked.put(l,now);
        for(int i=prints.size();i>0;i--){
            var mark=prints.removeFirst();
            if(now>=mark.expires())continue;
            if(mark.expires()>now+500&&l.hasChunkAt(mark.at())&&l.isRainingAt(mark.at()))
                mark=new Print(mark.at(),mark.name(),mark.toward(),mark.born(),now+500,mark.predator());
            prints.addLast(mark);
        }
    }
    static void read(ServerPlayer p,ServerLevel l){
        var prints=paths.get(l);if(prints==null)return;
        long now=l.getGameTime();
        weather(l,prints,now);
        if(!p.isShiftKeyDown())return;
        double nearest=144;Print best=null;int count=0;
        for(var it=prints.descendingIterator();it.hasNext();){
            var mark=it.next();var b=mark.at();double distance=p.blockPosition().distSqr(b);
            if(distance>144||!l.hasChunkAt(b)||now>=mark.expires())continue;
            if(distance<nearest){nearest=distance;best=mark;}
            if(count++<12)for(double shift:new double[]{.36,.64})
                l.sendParticles(p,mark.predator()?ParticleTypes.ASH:ParticleTypes.WAX_ON,false,
                    b.getX()+shift,b.getY()+.08,b.getZ()+shift,2,.025,.01,.025,0);
        }
        if(best!=null&&p.tickCount%40==0)
            p.displayClientMessage(Component.literal((best.predator()?"Угодья варгов":"Следы")+" · "+best.name()+" · "+best.toward()+" · "+(now-best.born())/20+" с").withColor(0xe6c78c),true);
    }
}
