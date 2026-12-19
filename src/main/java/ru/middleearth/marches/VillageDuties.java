package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import org.millenaire.entity.MillVillager;
import org.millenaire.goal.*;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Stewardship.*;
import static ru.middleearth.marches.Stewardship.Project.*;
import static ru.middleearth.marches.VillageWorks.*;

/** Short daytime jobs for existing, loaded villagers. The village remains in charge of their other goals. */
final class VillageDuties implements VillagerTask {
    private static final TicketType<BlockPos> SHIFT=TicketType.create("marches_shift",BlockPos::compareTo,80);
    private enum Role { BUILD, INSPECT, WORK }
    private final Marches.Ledger ledger;
    private final Town town;
    private final Resident person;
    private final Role role;
    private final Project job;
    private final Site site;
    private final int day;
    private final long start;
    private final BlockPos goal;
    private boolean finished,inside;
    private int ticks;
    private long nextWalk;
    private boolean localWalk;
    private BlockPos waypoint,ledge;
    private int climbTicks;
    static boolean free(net.minecraft.world.entity.Entity entity){
        return entity instanceof MillVillager v&&available(v);
    }
    private static boolean available(MillVillager v){
        return v.isAlive()&&v.hurtTime==0&&!v.isChild()&&!v.isHired()&&!v.isRaiderEntity()&&!v.isSelling()
            &&!v.isVillagerSleeping()&&!v.isSleeping()&&v.getTarget()==null&&v.getAttackTarget()==null&&!v.isPassenger();
    }
    private static boolean daytime(ServerLevel l){return Math.floorMod(l.getDayTime(),24000)<12000;}
    static void dispatch(ServerLevel l,Marches.Ledger d){
        long now=l.getGameTime();int day=d.realm.hour/24+1;
        for(var p:l.players())outline(p);
        for(var owner:d.realm.citizens.values()){
            var t=d.realm.towns.get(owner.founded);
            if(t==null||!t.external||t.fixedCity||t.estate.sites.isEmpty())continue;
            var e=t.estate;
            e.attended=l.players().stream().anyMatch(p->t.distance(p.getBlockX(),p.getBlockZ())<=100);
            if(!e.attended||!daytime(l))continue;
            // At the minimum simulation distance, an entrance may be in view but outside
            // entity ticking range. Lease just the remote workplace during its shift.
            if(l.players().stream().anyMatch(p->t.distance(p.getBlockX(),p.getBlockZ())<=60)){
                for(var entry:e.sites.entrySet()){
                    var site=entry.getValue();var job=entry.getKey();
                    if(site.worked==day&&e.supervised(day)||t.distance(site.x,site.z)<26)continue;
                    var door=approach(job,site);
                    if(l.hasChunkAt(door))l.getChunkSource().addRegionTicket(SHIFT,new ChunkPos(door),3,door);
                }
            }
            recover(l,d,t,day);
            if(t.alarmUntil>now){
                if(e.project!=null&&e.sites.containsKey(e.project))e.sites.get(e.project).issue="Тревога · работы приостановлены";
                continue;
            }
            if(e.project!=null&&e.sites.containsKey(e.project)&&!e.readyForNextPhase())
                send(l,d,t,e.project,Role.BUILD,now,day);
            if(!e.supervised(day)&&e.officer(t)!=null&&now>=e.nextInspection){
                var target=e.built.contains(HALL)&&e.sites.containsKey(HALL)?HALL:e.sites.keySet().iterator().next();
                send(l,d,t,target,Role.INSPECT,now,day);
            }
            for(var job:PRIORITY){
                var site=e.sites.get(job);
                if(site==null||!e.built.contains(job)||site.worked==day)continue;
                if(job==FIELDS&&(!e.supervised(day)||e.officer(t)==null||t.treasury<=Domain.RESERVE))continue;
                send(l,d,t,job,Role.WORK,now,day);
            }
        }
    }
    private static final List<Project> PRIORITY=List.of(GRANARY,FIELDS,WATCH,HALL);
    private static void recover(ServerLevel l,Marches.Ledger d,Town t,int day){
        var e=t.estate;
        if(e.history.isEmpty()||e.recovered>=day||t.alarmUntil>l.getGameTime())return;
        var meal=e.history.getFirst();
        if(meal.date()!=day-1||meal.need()==0||meal.served()!=meal.need())return;
        e.recovered=day;d.setDirty();
        for(var a:t.visitors){
            if(l.getEntity(UUID.fromString(a.id)) instanceof MillVillager v&&v.isAlive()
                &&v.getHealth()<v.getMaxHealth()&&v.getAttackTarget()==null&&v.getTarget()==null
                &&v.hurtTime==0&&t.distance(v.getBlockX(),v.getBlockZ())<=64)v.heal(2);
        }
    }
    private static boolean relief(Stewardship e,Project job,int day){
        return (job==GRANARY||job==FIELDS)&&e.supervised(day);
    }
    private static void send(ServerLevel l,Marches.Ledger d,Town t,Project j,Role role,long now,int day){
        var e=t.estate;var s=e.sites.get(j);
        var door=approach(j,s);
        if(!l.hasChunksAt(door.offset(-12,-1,-12),door.offset(12,12,12))
            ||!l.isPositionEntityTicking(door)||!l.isPositionEntityTicking(station(j,s)))return;
        if(role!=Role.INSPECT&&(now<s.lease||now<s.retry))return;
        if(role==Role.WORK&&!sound(l,j,s)){s.issue="Проверьте проход и рабочее место";s.retry=now+100;return;}
        Resident best=null;MillVillager worker=null;
        double score=Double.MAX_VALUE;
        for(var a:t.visitors){
            boolean officer=e.steward.equals(a.id);
            if(!eligible(a)||role==Role.INSPECT&&!officer)continue;
            if(officer&&role!=Role.INSPECT&&!(role==Role.WORK&&relief(e,j,day)))continue;
            if(!(l.getEntity(UUID.fromString(a.id)) instanceof MillVillager v)||!available(v)
                ||!l.isPositionEntityTicking(v.blockPosition())
                ||v.getGoalScheduler()==null||v.getGoalScheduler().getCurrentTask() instanceof VillageDuties)continue;
            var current=v.getGoalScheduler().getCurrentGoalId();
            if(current!=null&&(current.getPath().contains("construct")||current.getPath().contains("defend")
                ||current.getPath().contains("raid")||current.getPath().contains("sell")))continue;
            double dist=v.blockPosition().distSqr(door);
            if(dist>96*96)continue;
            if(s.lastWorker.equals(a.id))dist+=400;
            // Let the steward cover a missing baker or farmer only after the daily inspection.
            if(officer&&role==Role.WORK)dist+=10000;
            if(dist<score){score=dist;worker=v;best=a;}
        }
        if(worker==null){
            if(role!=Role.INSPECT){s.issue="Ждём свободного жителя";s.retry=now+60;}
            else e.nextInspection=now+60;
            return;
        }
        var task=new VillageDuties(d,t,best,role,j,s,day,now);
        if(role==Role.INSPECT)e.nextInspection=now+640;
        else{s.assigned=best.id;s.lease=now+640;s.issue=best.name+" · в пути";}
        var context=worker.buildGoalContext();
        if(context==null){task.stop(null,StopReason.INTERRUPTED);return;}
        worker.getGoalScheduler().forceTask(task,context);
    }
    private VillageDuties(Marches.Ledger d,Town t,Resident a,Role action,Project j,Site s,int date,long time){
        ledger=d;town=t;person=a;role=action;job=j;site=s;day=date;start=time;
        goal=action==Role.BUILD||!t.estate.built.contains(j)?approach(j,s):station(j,s);
    }
    public ResourceLocation goalId(){return ResourceLocation.fromNamespaceAndPath("marches","village_"+role.name().toLowerCase(Locale.ROOT));}
    public Component getGoalLabel(){return Component.literal(switch(role){
        case BUILD->"Стройка";case INSPECT->"Обход владений";case WORK->job.title;
    });}
    public List<ItemStack> getHeldItems(TravelPhase phase){
        Item tool=switch(role){
            case BUILD->Items.IRON_AXE;
            case INSPECT->Items.WRITABLE_BOOK;
            case WORK->switch(job){case FIELDS->Items.IRON_HOE;case GRANARY->Items.BREAD;case WATCH->Items.SPYGLASS;case HALL->Items.PAPER;};
        };
        return List.of(new ItemStack(tool));
    }
    public TravelPhase getTravelPhase(){return ticks>0?TravelPhase.AT_DESTINATION:TravelPhase.TRAVELLING;}
    public boolean isFinished(){return finished;}
    public void stop(GoalContext ctx,StopReason reason){
        // The scheduler also cancels tasks while detaching an entity, with no context.
        long retry=0;
        if(ctx!=null){
            var v=ctx.villager();v.getNavManager().stop(v);
            if(localWalk)v.getNavigation().stop();
            retry=ctx.gameTime()+60;
        }
        if(role==Role.INSPECT)town.estate.nextInspection=retry;
        else if(person.id.equals(site.assigned)){
            site.assigned="";site.lease=0;site.retry=retry;
            if(!finished)site.issue="Смена прервана";
        }
        finished=true;
    }
    private boolean valid(){
        var e=town.estate;
        if(!e.attended||ledger.realm.hour/24+1!=day||e.sites.get(job)!=site||!eligible(person))return false;
        if(role==Role.INSPECT)return person==e.officer(town)&&!e.supervised(day);
        if(!person.id.equals(site.assigned))return false;
        if(person.id.equals(e.steward)&&!(role==Role.WORK&&relief(e,job,day)))return false;
        return role==Role.BUILD?e.project==job&&!e.readyForNextPhase():e.built.contains(job)&&site.worked!=day;
    }
    private record Step(BlockPos pos,int distance,int score){}
    // A short reversible path keeps a worker off cliffs and inside simulated chunks.
    // The navigation controller still walks it, including real jumps and stairs.
    private static Path walkingPath(ServerLevel level,BlockPos start,BlockPos end){
        if(start.distSqr(end)>96*96||!level.isPositionEntityTicking(end))return null;
        var queue=new PriorityQueue<Step>(Comparator.comparingInt(Step::score).thenComparingInt(a->-a.distance));
        Map<BlockPos,BlockPos> prev=new HashMap<>();
        Map<BlockPos,Integer> cost=new HashMap<>();
        cost.put(start,0);queue.add(new Step(start,0,start.distManhattan(end)));
        while(!queue.isEmpty()&&cost.size()<1200){
            var step=queue.remove();var from=step.pos;
            if(step.distance!=cost.get(from))continue;
            if(from.equals(end)){
                var nodes=new ArrayList<Node>();
                for(var at=end;at!=null;at=prev.get(at)){
                    Node n=new Node(at.getX(),at.getY(),at.getZ());n.type=PathType.WALKABLE;
                    nodes.add(n);
                }
                Collections.reverse(nodes);
                return new Path(nodes,end,true);
            }
            for(var dir:Direction.Plane.HORIZONTAL){
                var next=from.relative(dir);
                if(!level.isPositionEntityTicking(next))continue;
                int distance=step.distance+1;
                if(!walkable(level,next)){
                    if(level.getBlockState(from.above(2)).isAir()&&walkable(level,next.above()))next=next.above();
                    else if(level.getBlockState(next.above()).isAir()&&walkable(level,next.below()))next=next.below();
                    else continue;
                    distance++;
                }
                if(cost.getOrDefault(next,Integer.MAX_VALUE)<=distance)continue;
                // Avoid cutting a corner past a well or deep ravine, even when a direct line is shorter.
                for(var side:Direction.Plane.HORIZONTAL){
                    var edge=next.relative(side);
                    if(level.hasChunkAt(edge)&&level.getBlockState(edge.below()).isAir()
                            &&level.getBlockState(edge.below(2)).isAir()){distance+=6;break;}
                }
                if(cost.getOrDefault(next,Integer.MAX_VALUE)<=distance)continue;
                cost.put(next,distance);prev.put(next,from);
                queue.add(new Step(next,distance,distance+next.distManhattan(end)));
            }
        }
        return null;
    }
    private static boolean walkable(ServerLevel l,BlockPos pos){
        if(Workplaces.safe(l,pos))return true;
        var at=l.getBlockState(pos);var floor=l.getBlockState(pos.below());
        return (floor.getBlock() instanceof StairBlock||floor.isFaceSturdy(l,pos.below(),Direction.UP))
            &&(at.isAir()||at.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS))
            &&l.getBlockState(pos.above()).isAir()&&floor.getFluidState().isEmpty()
            &&!floor.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK);
    }
    // A villager trapped in a shallow natural hollow may scramble up the exposed
    // face. Skip overhangs, built materials and claimed plots.
    private BlockPos rim(ServerLevel l,BlockPos feet,BlockPos target){
        BlockPos best=null;
        for(var side:Direction.Plane.HORIZONTAL){
            var wall=feet.relative(side);
            if(!l.isPositionEntityTicking(wall)||Scenery.claimed(ledger.realm,wall,null))return null;
            if(walkable(l,wall)||walkable(l,wall.above())||walkable(l,wall.below()))return null;
            for(int h=0;h<=5;h++){
                var pos=wall.above(h);
                if(!l.getBlockState(feet.above(h+2)).isAir())break;
                if(h>=2&&Workplaces.safe(l,pos)){
                    if(best==null||pos.distSqr(target)<best.distSqr(target))best=pos;
                    break;
                }
                var state=l.getBlockState(pos);
                if(!state.is(net.minecraft.world.level.block.Blocks.STONE)
                    &&!state.is(net.minecraft.world.level.block.Blocks.DIRT)
                    &&!state.is(net.minecraft.world.level.block.Blocks.GRASS_BLOCK))break;
            }
        }
        return best;
    }
    private void scramble(MillVillager v,ServerLevel l){
        if(++climbTicks>48||!Workplaces.safe(l,ledge)||v.blockPosition().distSqr(ledge)>30){
            ledge=null;waypoint=null;return;
        }
        double x=ledge.getX()+.5-v.getX(),z=ledge.getZ()+.5-v.getZ();
        if(x*x+z*z<.24&&v.getY()>=ledge.getY()-.05){ledge=null;waypoint=null;return;}
        v.getLookControl().setLookAt(ledge.getX()+.5,ledge.getY()+1,ledge.getZ()+.5);
        if(climbTicks%8==1)v.swing(InteractionHand.MAIN_HAND);
        if(v.getY()<ledge.getY()+.03)v.setDeltaMovement(0,.23,0);
        else v.setDeltaMovement(x*.27,.04,z*.27);
    }
    public void tick(GoalContext ctx){
        if(finished)return;
        var l=ctx.level();var v=ctx.villager();var e=town.estate;long elapsed=l.getGameTime()-start;
        if(!valid()||town.alarmUntil>l.getGameTime()||!daytime(l)||!available(v)||!l.hasChunkAt(goal)||elapsed>=600){
            if(role!=Role.INSPECT)site.issue=elapsed>=600?"Не дошли · проверьте путь":"Смена прервана";
            finished=true;return;
        }
        if(ledge!=null){scramble(v,l);return;}
        var door=approach(job,site);
        if(v.blockPosition().distSqr(door)<=4||v.blockPosition().distSqr(goal)<=4)inside=true;
        var target=inside?goal:door;
        if(!target.equals(goal)||v.distanceToSqr(goal.getX()+.5,goal.getY(),goal.getZ()+.5)>1.8){
            ticks=0;
            if(!target.equals(waypoint)||elapsed>=nextWalk&&v.getNavigation().isDone()){
                waypoint=target;nextWalk=elapsed+80;
                Path path=walkingPath(l,v.blockPosition(),target);
                if(path!=null){
                    v.getNavManager().stop(v);localWalk=true;
                    v.getNavigation().moveTo(path,1.05);
                }else if(v.onGround()&&(ledge=rim(l,v.blockPosition(),target))!=null){
                    climbTicks=0;v.getNavManager().stop(v);v.getNavigation().stop();
                }else{
                    // Interior obstacles such as doors may require Millénaire's own driver.
                    localWalk=false;
                    v.getNavManager().navigateTo(v,target,1.0);
                }
            }
            return;
        }
        if(ticks++==0){v.getNavManager().stop(v);v.getNavigation().stop();}
        v.getLookControl().setLookAt(site.x+.5,site.y+1,site.z+.5);
        if(ticks%10==0)v.swing(InteractionHand.MAIN_HAND);
        if(ticks<40)return;
        try{
            if(role==Role.BUILD)advance(l,job,site);
            else if(e.built.contains(job))require(sound(l,job,site),"Проверьте проход и рабочее место");
            if(role==Role.INSPECT){
                e.inspector=person.id;e.inspected=day;
            }else{
                if(role==Role.WORK){
                    if(job==FIELDS){
                        require(e.supervised(day)&&e.officer(town)!=null&&town.treasury>Domain.RESERVE,"Нужен управляющий и жалованье");
                        int limit=Math.min(e.capacity()-town.publicGrain,e.built.contains(GRANARY)&&e.served(GRANARY,day)?4:3);
                        site.lastYield=harvest(l,site,limit);
                    }
                    site.worked=day;
                }
                site.visits++;site.lastWorker=person.id;site.issue="";
            }
            l.playSound(null,goal,role==Role.BUILD?SoundEvents.WOOD_PLACE:SoundEvents.VILLAGER_YES,SoundSource.NEUTRAL,.55f,1);
            l.sendParticles(ParticleTypes.HAPPY_VILLAGER,v.getX(),v.getEyeY()+.3,v.getZ(),5,.15,.15,.15,.02);
        }catch(IllegalArgumentException err){
            if(role!=Role.INSPECT)site.issue=err.getMessage();
        }
        ledger.setDirty();finished=true;
    }
}
