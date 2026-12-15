package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import static ru.middleearth.marches.Realm.*;

final class Watch {
    static String key(Town t,int n){return "mar_watch_"+t.id+"_"+n;}
    static int posts(Town t){return Math.min(t.guards,t.civicGuard);}
    static int present(ServerLevel l,Town t){
        int n=0;
        for(int i=0;i<posts(t);i++){
            var e=l.getEntity(Scenery.residentId(t.id,key(t,i)));
            if(e instanceof Mob&&e.isAlive()&&t.distance(e.getBlockX(),e.getBlockZ())<=56)n++;
        }
        return n;
    }
    static int people(ServerLevel level,Town t){
        int n=0;
        for(var v:t.visitors)if(level.getEntity(UUID.fromString(v.id)) instanceof LivingEntity e&&e.isAlive())n++;
        return n;
    }
    static void roster(ServerLevel level,Realm r,Town t,Map<String,Scenery.Actor> actors){
        if(posts(t)==0)return;
        BlockPos center=level.players().stream().filter(p->t.distance(p.getBlockX(),p.getBlockZ())<100)
            .map(Entity::blockPosition).findFirst().orElse(null);
        if(center==null)return;
        int count=0;
        for(int radius=6;radius<=20;radius+=2)for(int dx=-radius;dx<=radius;dx+=3)for(int dz:new int[]{-radius,radius}){
            var b=Scenery.surface(level,t.x+dx,t.z+dz);
            if(b==null||Math.abs(b.getY()-center.getY())>10||!Workplaces.safe(level,b)||Scenery.claimed(r,b,null))continue;
            var floor=level.getBlockState(b.below());
            if(!Roads.earth(level,b.below())&&!floor.is(net.minecraft.world.level.block.Blocks.DIRT_PATH)&&!Roads.road(level,b))continue;
            String id=key(t,count++);
            actors.put(id,new Scenery.Actor(id,Scenery.guardType(t.ruler),"Дозор совета · "+count,b.getX(),b.getZ(),"marches_town_"+t.id,b));
            if(count>=posts(t))return;
        }
    }
    // Runtime only. A duty holds no reference to its mob or level.
    private static final Map<Mob,Duty> shifts=new WeakHashMap<>();
    private static final class Duty {
        String town;
        BlockPos home,waypoint;
        UUID threat;
        long until,limit,nextPath,nextHit,nextStop;
        int phase;
        boolean returning;
        Duty(String id,BlockPos at,int seed){town=id;home=at;phase=seed;}
    }
    static void enlist(Mob guard,String town,BlockPos home,int seed){
        var duty=shifts.get(guard);
        if(duty==null){
            guard.setNoAi(false);
            // Dedicated scenery actors only. Keep floating and navigation, suppress faction AI.
            guard.targetSelector.removeAllGoals(goal->true);
            guard.goalSelector.removeAllGoals(goal->!(goal instanceof net.minecraft.world.entity.ai.goal.FloatGoal));
            guard.setTarget(null);
            duty=new Duty(town,home,seed);
            shifts.put(guard,duty);
        }
        duty.home=home;
    }
    static int responding(ServerLevel level,Town t){
        int count=0;
        for(var e:shifts.entrySet())if(e.getKey().level()==level&&e.getKey().isAlive()
            &&e.getValue().town.equals(t.id)&&e.getValue().threat!=null)count++;
        return count;
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event){
        if(event.getEntity() instanceof Mob attacker&&event.getNewAboutToBeSetTarget() instanceof Mob person){
            var guard=intercept(attacker,person);
            if(guard!=null)event.setNewAboutToBeSetTarget(guard);
        }
    }
    private static Mob intercept(Mob attacker,Mob person){
        if(!(person.level() instanceof ServerLevel level)||shifts.isEmpty()||attacker==person
           ||attacker.getTags().contains("marches_actor")||!attacker.isAlive()||!person.isAlive())return null;
        String id=null;
        if(person.getTags().contains("marches_actor")){
            if(shifts.containsKey(person))return null;
            for(String tag:person.getTags())if(tag.startsWith("marches_town_"))id=tag.substring("marches_town_".length());
        }else if(person.getType().builtInRegistryHolder().key().location().getNamespace().equals("millenaire")){
            var r=Marches.ledger(level.getServer()).realm;
            for(var t:r.towns.values())if(t.distance(person.getBlockX(),person.getBlockZ())<=64
                &&t.visitors.stream().anyMatch(v->v.id.equals(person.getStringUUID()))){id=t.id;break;}
        }
        if(id==null)return null;
        double best=Double.MAX_VALUE;
        Mob selected=null;
        for(var entry:shifts.entrySet()){
            var guard=entry.getKey();
            var duty=entry.getValue();
            if(guard.level()!=level||!guard.isAlive()||!id.equals(duty.town)||guard==person
                ||attacker.blockPosition().distSqr(duty.home)>52*52||guard.distanceToSqr(person)>56*56)continue;
            if(attacker.getUUID().equals(duty.threat))return guard;
            double distance=guard.distanceToSqr(attacker);
            if(duty.threat==null&&distance<best){selected=guard;best=distance;}
        }
        if(selected!=null){
            var duty=shifts.get(selected);
            duty.threat=attacker.getUUID();
            duty.until=level.getGameTime()+300;
            duty.limit=level.getGameTime()+1200;
            duty.nextPath=0;
            duty.returning=true;
            duty.waypoint=null;
        }
        return selected;
    }
    static void tick(net.minecraft.server.MinecraftServer server){
        var it=shifts.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();
            Mob guard=entry.getKey();
            if(guard==null||!guard.isAlive()||guard.getServer()!=server){it.remove();continue;}
            if(!guard.isEffectiveAi()||!((ServerLevel)guard.level()).isPositionEntityTicking(guard.blockPosition()))continue;
            step((ServerLevel)guard.level(),guard,entry.getValue());
        }
    }
    private static void step(ServerLevel level,Mob guard,Duty d){
        long now=level.getGameTime();
        var nav=guard.getNavigation();
        if(d.threat!=null){
            if(now<d.until&&level.getEntity(d.threat) instanceof Mob enemy&&enemy.isAlive()
                &&enemy.blockPosition().distSqr(d.home)<=52*52&&guard.blockPosition().distSqr(d.home)<=54*54){
                guard.getLookControl().setLookAt(enemy,45,30);
                if(guard.distanceToSqr(enemy)<=6.25&&guard.hasLineOfSight(enemy)){
                    nav.stop();
                    if(now>=d.nextHit){
                        guard.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                        float before=enemy.getHealth();
                        guard.doHurtTarget(enemy);
                        // An active engagement can outlast the initial pursuit. Never pin a patrol indefinitely.
                        if(enemy.getHealth()<before)d.until=Math.min(d.limit,now+300);
                        d.nextHit=now+20;
                    }
                }else if(now>=d.nextPath){
                    nav.moveTo(enemy,1.2);
                    d.nextPath=now+15;
                }
                return;
            }
            d.threat=null;
            d.nextPath=0;
            nav.stop();
        }
        if(now<d.nextPath)return;
        if(d.returning&&guard.blockPosition().distSqr(d.home)<=4){
            d.returning=false;
            d.nextStop=now+20;
            nav.stop();
        }
        if(d.returning){
            if(nav.isDone()&&!nav.moveTo(d.home.getX()+.5,d.home.getY(),d.home.getZ()+.5,1.05)){
                d.returning=false;
                d.nextStop=now;
            }
            d.nextPath=now+40;
            return;
        }
        if(now<d.nextStop&&!nav.isDone())return;
        if(d.waypoint!=null&&guard.blockPosition().distSqr(d.waypoint)<=4){
            d.waypoint=null;
            d.nextPath=now+25;
            return;
        }
        // Stagger path requests and skip unloaded or obstructed legs.
        d.nextPath=now+20;
        int radius=level.isNight()?7:10;
        for(int i=0;i<4;i++){
            var dir=net.minecraft.core.Direction.from2DDataValue(Math.floorMod(d.phase++,4));
            var point=d.home.relative(dir,radius);
            var to=Scenery.surface(level,point.getX(),point.getZ());
            if(to==null||Math.abs(to.getY()-d.home.getY())>5||!Workplaces.safe(level,to))continue;
            var path=nav.createPath(to,1);
            if(path!=null&&path.canReach()&&nav.moveTo(path,.86)){
                d.waypoint=to;
                d.nextStop=now+160;
                return;
            }
            break;
        }
        if(guard.blockPosition().distSqr(d.home)>16)d.returning=true;
    }
    static void protect(LivingIncomingDamageEvent event){
        var victim=event.getEntity();
        if(victim instanceof Mob person&&event.getSource().getEntity() instanceof Mob attacker){
            var guard=intercept(attacker,person);
            if(guard!=null&&attacker.getTarget()==person)attacker.setTarget(guard);
        }
        if(!(victim.level() instanceof ServerLevel l)||!(event.getSource().getEntity() instanceof Mob)
            ||!victim.getType().builtInRegistryHolder().key().location().getNamespace().equals("millenaire"))return;
        var d=Marches.ledger(l.getServer());
        if(!l.dimension().location().toString().equals(d.realm.dimension))return;
        for(var t:d.realm.towns.values()){
            if(!t.external||t.distance(victim.getBlockX(),victim.getBlockZ())>64||
                t.visitors.stream().noneMatch(v->v.id.equals(victim.getStringUUID())))continue;
            if(l.getGameTime()<t.settleUntil){
                event.setCanceled(true);
                return;
            }
            int guards=present(l,t);
            if(guards>0){
                event.setAmount(event.getAmount()*(1-.15f*guards));
            }
            return;
        }
    }
}
