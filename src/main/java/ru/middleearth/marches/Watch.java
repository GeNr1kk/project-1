package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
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
    private static final List<Stewardship.Project> POSTS=List.of(Stewardship.Project.WATCH,Stewardship.Project.FIELDS,
        Stewardship.Project.GRANARY,Stewardship.Project.HALL);
    private static final int[] OFFSETS={2,-2,1,-1,0};
    static void roster(ServerLevel level,Realm r,Town t,Map<String,Scenery.Actor> actors){
        if(posts(t)==0)return;
        BlockPos center=level.players().stream().filter(p->t.distance(p.getBlockX(),p.getBlockZ())<100)
            .map(Entity::blockPosition).findFirst().orElse(null);
        if(center==null)return;
        int count=0;
        // Keep a responder at the settlement centre even when the nearest facility
        // is on the far side of a ridge. Never displace a second guard for this.
        if(t.id.startsWith("mill_")&&!t.fixedCity){
            square:for(int radius=0;radius<=6;radius+=2)for(int dx=-radius;dx<=radius;dx+=2)for(int dz:new int[]{radius,-radius}){
                var pos=Scenery.surface(level,t.x+dx,t.z+dz);
                if(pos==null||Math.abs(pos.getY()-center.getY())>10||!Workplaces.safe(level,pos)
                    ||Scenery.claimed(r,pos,null)||t.estate.reserved(pos.getX(),pos.getZ(),0))continue;
                String id=key(t,count++);
                actors.put(id,new Scenery.Actor(id,Scenery.guardType(t.ruler),"Дозор площади",pos.getX(),pos.getZ(),"marches_town_"+t.id,pos));
                if(count>=posts(t))return;
                break square;
            }
        }
        for(var job:POSTS){
            var site=t.estate.sites.get(job);
            if(site==null||!t.estate.built.contains(job))continue;
            for(int offset:OFFSETS){
                var post=VillageWorks.at(site,offset,0,VillageWorks.radius(job)+2);
                if(!level.hasChunkAt(post)||!Workplaces.safe(level,post)||Scenery.claimed(r,post,null))continue;
                String id=key(t,count++);
                String label=job==Stewardship.Project.WATCH?"Дозор у башни":"Дозор · "+job.title;
                actors.put(id,new Scenery.Actor(id,Scenery.guardType(t.ruler),label,post.getX(),post.getZ(),"marches_town_"+t.id,post));
                if(count>=posts(t))return;
                break;
            }
        }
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
        long until,limit,nextPath,nextHit,nextStop,nextScan;
        long nextCover,nextShot;
        boolean urgent;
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
    private static boolean ghost(Entity mob){
        var id=mob.getType().builtInRegistryHolder().key().location();
        return id.getNamespace().equals("lotr")&&id.getPath().equals("dunharrow_ghost");
    }
    // Stop ghosts materialising inside a manned village. Wandering attackers still cross the perimeter.
    static void patrol(EntityJoinLevelEvent event){
        // LOTR can add roaming groups directly, bypassing the vanilla position check.
        // Never discard saved entities, summons or reinforcements crossing the border.
        if(event.loadedFromDisk()||!(event.getLevel() instanceof ServerLevel l)
            ||!(event.getEntity() instanceof Mob mob)||mob.getSpawnType()!=MobSpawnType.NATURAL
            ||!ghost(mob)||shifts.isEmpty())return;
        var pos=mob.blockPosition();
        for(var entry:shifts.entrySet()){
            var guard=entry.getKey();var d=entry.getValue();
            if(guard.level()!=l||!guard.isAlive()||Math.abs(pos.getY()-d.home.getY())>24
                ||pos.distSqr(d.home)>100*100||!d.town.startsWith("mill_"))continue;
            var t=Marches.ledger(l.getServer()).realm.towns.get(d.town);
            if(t==null||!t.external||t.fixedCity||posts(t)==0)continue;
            int perimeter=t.estate.built.contains(Stewardship.Project.WATCH)?64:52;
            if(t.distance(pos.getX(),pos.getZ())<=perimeter||t.estate.reserved(pos.getX(),pos.getZ(),12)){
                event.setCanceled(true);return;
            }
        }
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent event){
        if(event.getEntity() instanceof Mob attacker&&event.getNewAboutToBeSetTarget() instanceof Mob person){
            // Remember short-lived threats even if the watch intervenes
            // before the next one-second civilian update.
            if(person.level() instanceof ServerLevel level&&attacker!=person
                    &&!attacker.getTags().contains("marches_actor")&&person.getTags().contains("marches_actor")){
                for(var tag:person.getTags())if(tag.startsWith("marches_town_")){
                    var town=Marches.ledger(level.getServer()).realm.towns.get(tag.substring(13));
                    if(town!=null&&town.fixedCity){
                        town.alarmAt=Workplaces.place(person.blockPosition());
                        town.alarmUntil=level.getGameTime()+120;
                    }
                }
            }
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
            var guard=entry.getKey();var duty=entry.getValue();
            if(guard.level()!=level||!guard.isAlive()||!id.equals(duty.town)||guard==person
                ||attacker.blockPosition().distSqr(duty.home)>range(duty)*range(duty)
                ||guard.distanceToSqr(person)>range(duty)*range(duty))continue;
            if(attacker.getUUID().equals(duty.threat)){
                duty.urgent=true;
                return guard;
            }
            if(duty.threat!=null&&duty.urgent)continue;
            double distance=guard.distanceToSqr(attacker)+(duty.threat==null?0:144);
            if(distance<best){selected=guard;best=distance;}
        }
        if(selected!=null)engage(shifts.get(selected),attacker,level.getGameTime(),true);
        return selected;
    }
    private static int range(Duty d){return d.town.startsWith("mill_")?76:52;}
    private static void engage(Duty d,Mob enemy,long now,boolean urgent){
        d.threat=enemy.getUUID();d.until=now+300;d.limit=now+1200;
        d.urgent=urgent;d.nextPath=0;d.returning=true;d.waypoint=null;
    }
    private static boolean covered(Duty d,Mob enemy){
        for(var entry:shifts.entrySet()){
            var other=entry.getValue();
            if(other!=d&&d.town.equals(other.town)&&entry.getKey().isAlive()&&enemy.getUUID().equals(other.threat))return true;
        }
        return false;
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
    private static final String PATROL_ARROW="marches_patrol_arrow";
    private static void shoot(ServerLevel level,Mob guard,Mob enemy,Duty d,long now){
        if(now<d.nextShot||!d.town.startsWith("mill_")||!ghost(enemy)
                ||guard.distanceToSqr(enemy)>32*32||!guard.hasLineOfSight(enemy))return;
        var arrow=new Arrow(level,guard,new ItemStack(Items.ARROW),null);
        var delta=enemy.getBoundingBox().getCenter().subtract(arrow.position());
        arrow.addTag(PATROL_ARROW);
        arrow.pickup=net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED;
        arrow.shoot(delta.x,delta.y+delta.horizontalDistance()*.075,delta.z,2.35f,.6f);
        arrow.setBaseDamage(3);
        if(level.addFreshEntity(arrow)){
            d.nextShot=now+26;
            guard.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            level.playSound(null,guard.blockPosition(),SoundEvents.ARROW_SHOOT,SoundSource.NEUTRAL,.55f,1);
        }
    }
    private static void step(ServerLevel level,Mob guard,Duty d){
        long now=level.getGameTime();
        var nav=guard.getNavigation();
        if(d.threat==null&&d.town.startsWith("mill_")&&now>=d.nextScan){
            d.nextScan=now+20;
            var intruders=level.getEntitiesOfClass(Mob.class,guard.getBoundingBox().inflate(32,14,32),
                m->m.isAlive()&&ghost(m)&&m.blockPosition().distSqr(d.home)<=40*40&&!covered(d,m));
            var nearest=intruders.stream().min(Comparator.comparingDouble(m->guard.distanceToSqr(m))).orElse(null);
            if(nearest!=null)engage(d,nearest,now,false);
        }
        if(d.threat!=null){
            if(now<d.until&&level.getEntity(d.threat) instanceof Mob enemy&&enemy.isAlive()
                &&enemy.blockPosition().distSqr(d.home)<=range(d)*range(d)&&guard.blockPosition().distSqr(d.home)<=(range(d)+2)*(range(d)+2)){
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
                }else{
                    shoot(level,guard,enemy,d,now);
                    if(now>=d.nextPath){
                        nav.moveTo(enemy,1.2);
                        d.nextPath=now+15;
                    }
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
        if(event.getSource().getDirectEntity() instanceof Arrow arrow&&arrow.getTags().contains(PATROL_ARROW)&&!ghost(victim)){
            event.setCanceled(true);return;
        }
        if(victim instanceof Mob person&&event.getSource().getEntity() instanceof Mob attacker){
            // Remember short-lived threats even if the watch intervenes
            // before the next one-second civilian update.
            if(person.level() instanceof ServerLevel level&&attacker!=person
                    &&!attacker.getTags().contains("marches_actor")&&person.getTags().contains("marches_actor")){
                for(var tag:person.getTags())if(tag.startsWith("marches_town_")){
                    var town=Marches.ledger(level.getServer()).realm.towns.get(tag.substring(13));
                    if(town!=null&&town.fixedCity){
                        town.alarmAt=Workplaces.place(person.blockPosition());
                        town.alarmUntil=level.getGameTime()+120;
                    }
                }
            }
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
            t.alarmUntil=l.getGameTime()+100;
            int guards=present(l,t);
            if(guards>0){
                // A manned tower helps until the patrol arrives. Distant sentries cannot stack to 90%.
                float protection=Math.min(.60f,.15f*guards);
                if(!t.fixedCity&&t.id.startsWith("mill_")){
                    // A small patrol is useful immediately. Extra posts extend reach more than armour.
                    protection=Math.min(.65f,.32f+.08f*guards);
                    if(t.estate.built.contains(Stewardship.Project.WATCH))protection+=.10f;
                }
                if(event.getSource().getEntity() instanceof Mob foe&&victim instanceof Mob resident){
                    var defender=intercept(foe,resident);
                    if(defender!=null&&defender.distanceToSqr(victim)<=9*9&&defender.hasLineOfSight(foe)){
                        var duty=shifts.get(defender);
                        if(duty.nextCover<=l.getGameTime()){
                            duty.nextCover=l.getGameTime()+40;
                            protection=Math.max(protection,.86f);
                            defender.swing(net.minecraft.world.InteractionHand.OFF_HAND);
                            l.playSound(null,defender.blockPosition(),SoundEvents.SHIELD_BLOCK,
                                SoundSource.NEUTRAL,.6f,1);
                        }
                    }
                }
                event.setAmount(event.getAmount()*(1-protection));
            }
            return;
        }
    }
}
