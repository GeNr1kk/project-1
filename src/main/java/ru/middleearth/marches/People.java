package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;

import net.minecraft.world.phys.AABB;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Workplaces.*;
import static ru.middleearth.marches.CivicDay.Act;
import static ru.middleearth.marches.RoadCycle.Sky;

/** A short-lived plan for actors already selected by the district budgets. */
final class People {
    record Visit(Act act,Resident partner,BlockPos focus,String label) {}
    record Neighbour(Resident person,BlockPos home,String key,Profession job) {}

    private static Sky weather(ServerLevel l,BlockPos p){
        if(!l.hasChunkAt(p)||!l.canSeeSky(p.above()))return Sky.CLEAR;
        if(l.isRainingAt(p))return Sky.RAIN;
        return RoadCycle.sky(l.getBiome(p).unwrapKey().orElseThrow().location().getPath(),p.getY(),l.getDayTime());
    }
    private static boolean close(BlockPos a,BlockPos b){
        return b!=null&&a.distSqr(b)<=48*48&&Math.abs(a.getY()-b.getY())<=6;
    }
    private static BlockPos spot(ServerLevel l,Realm r,BlockPos center,int seed,Set<BlockPos> taken,boolean indoors){
        if(center==null||!l.hasChunkAt(center))return null;
        for(int ring=0;ring<=3;ring++){
            int count=Math.max(1,ring*8);
            for(int i=0;i<count;i++){
                int n=(seed+i)%count;
                int dx=ring==0?0:n/(2*ring), k=ring==0?0:n%(2*ring)-ring;
                var q=center.offset(switch(dx){case 0->k;case 1->ring;case 2->-k;default->-ring;},
                    0,switch(dx){case 0->-ring;case 1->k;case 2->ring;default->-k;});
                if(taken.contains(q)||!safe(l,q)||Scenery.claimed(r,q,null))continue;
                if(indoors&&l.canSeeSky(q.above()))continue;
                if(!ringClear(l,q))continue;
                return q;
            }
        }
        return null;
    }
    private static boolean ringClear(ServerLevel l,BlockPos p){
        for(var dir:Direction.Plane.HORIZONTAL)if(safe(l,p.relative(dir)))return true;
        return false;
    }
    private static BlockPos gathering(Town t,BlockPos home){
        if(t.meeting!=null&&close(home,pos(t.meeting)))return pos(t.meeting);
        var sites=MarketSites.sites.get(t.id);
        return sites!=null&&close(home,pos(sites.getFirst()))?pos(sites.getFirst()):null;
    }
    private static Neighbour partner(List<Neighbour> local,Neighbour n,boolean kinOnly){
        Neighbour best=null;int score=Integer.MIN_VALUE;
        for(var b:local){
            if(b==n||!close(n.home,b.home))continue;
            boolean kin=Society.kin(n.person,b.person);
            if(kinOnly&&!kin)continue;
            int value=Society.affinity(n.person,b.person)+(kin?80:0)
                    +(Lineage.parentOf(b.person,n.person)?100:0)-(int)n.home.distManhattan(b.home);
            if(value>score){score=value;best=b;}
        }
        return best;
    }
    // Only rooms that were successfully furnished can receive visitors.
    private static Citadel.Room publicRoom(ServerLevel l,Town t,Neighbour n,Act act,int hour){
        if(!t.id.equals(MinasBakery.CITY)||t.citadel.isEmpty())return null;
        int h=hour%24;
        boolean pupil=n.person.minor()&&h>=9&&h<14&&(act==Act.LEARN||act==Act.PLAY);
        if(!pupil&&(n.person.minor()||h<8||h>=19||act!=Act.TALK&&act!=Act.REST&&act!=Act.MARKET))return null;
        Citadel.Room best=null;
        double distance=Double.POSITIVE_INFINITY;
        for(var room:Citadel.rooms.values()){
            if(room.page()==null||!t.citadel.contains(room.fit().key().asLong()))continue;
            if(pupil!=(room.page()==TownWindow.Page.CITY_SCHOOL))continue;
            var desk=room.fit().station();
            if(!close(n.home,desk)||!l.hasChunkAt(desk)||!l.getBlockState(desk).is(room.fit().blocks().get(desk).getBlock()))continue;
            double d=desk.distSqr(n.home);
            if(d<distance){distance=d;best=room;}
        }
        return best;
    }
    static void schedule(ServerLevel l,Marches.Ledger data,int hour,Map<String,Scenery.Actor> actors,
                         Map<String,Duty> duties,Map<Resident,Restoration.Local> selected){
        var groups=new LinkedHashMap<Town,List<Neighbour>>();
        for(var t:data.realm.towns.values()){
            if(!t.fixedCity||t.external)continue;
            for(var v:t.residents){
                if(!v.employer.isEmpty()||v.lodging==null)continue;
                String key="mar_local_"+v.id;
                var actor=actors.get(key);
                if(actor==null||!actor.group().equals("marches_town_"+t.id))continue;
                if(Restoration.managed(v)&&!selected.containsKey(v))continue;
                var home=pos(v.lodging.entrance());
                if(!safe(l,home)||l.players().stream().noneMatch(p->p.blockPosition().distSqr(home)<72*72))continue;
                var job=Profession.of(t,v);
                if(!v.minor()&&(job==null||job==Profession.BAKER))continue;
                groups.computeIfAbsent(t,x->new ArrayList<>()).add(new Neighbour(v,home,key,job));
            }
        }
        var occupied=new HashSet<BlockPos>();
        var threats=new HashSet<BlockPos>();
        if(!groups.isEmpty())for(var p:l.players())
            for(var m:l.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(66,24,66),
                    m->m.getTarget()!=null&&m.getTarget().isAlive()&&!m.getTags().contains("marches_actor")
                        &&(m.getTarget() instanceof net.minecraft.world.entity.player.Player||m.getTarget().getTags().contains("marches_actor"))))
                threats.add(m.blockPosition());
        for(var group:groups.entrySet()){
            var town=group.getKey();
            var list=group.getValue();
            list.sort(Comparator.comparing(n->n.person.id));
            var inn=InnNetwork.find(data.realm,town);
            var counter=inn==null?town.inn==null?null:pos(town.inn):BlockPos.of(inn.desk).north(5);
            boolean warning=Watch.responding(l,town)>0;
            for(var n:list){
                var v=n.person;
                int seed=CivicDay.seed(v);
                var old=duties.get(n.key);
                if(v.activeAt>0&&l.getGameTime()-v.activeAt>60)v.activity=null;
                var actor=actors.get(n.key);
                var entity=l.getEntity(Scenery.residentId(town.id,n.key));
                var here=entity==null?n.home:entity.blockPosition();
                var relative=partner(list,n,true);
                var market=gathering(town,n.home);
                var sky=weather(l,here);
                if(sky==Sky.CLEAR&&market!=null)sky=weather(l,market);
                if(warning||threats.stream().anyMatch(q->q.distSqr(here)<18*18))v.shelterUntil=l.getGameTime()+120;
                if(town.alarmAt!=null&&town.alarmUntil>l.getGameTime()&&pos(town.alarmAt).distSqr(here)<=24*24)
                    v.shelterUntil=Math.max(v.shelterUntil,town.alarmUntil);
                var act=CivicDay.plan(town,v,n.job,hour,sky,v.shelterUntil>l.getGameTime(),relative!=null);
                v.activeAt=l.getGameTime();v.dayAction=act;
                if(act==Act.SLEEP){
                    if(old==null||old.plan()!=Routine.SLEEP)
                        duties.put(n.key,new Duty(data,town,v,n.job,n.home,Routine.SLEEP));
                    continue;
                }
                if(act==Act.DELIVERY){
                    if(old==null){
                        var at=market==null?null:GoodsDelivery.receiver(l,town,market);
                        if(at!=null&&close(n.home,at))duties.put(n.key,new Duty(data,town,v,n.job,at,Routine.DELIVER));
                        else v.activity="Груз готов · ждёт приёмки";
                    }
                    continue;
                }
                if(act==Act.WORK){
                    if(old!=null&&old.plan()==Routine.WORK)continue;
                    if(v.workplace==null||!safe(l,pos(v.workplace)))continue;
                    if(n.job==Profession.INNKEEPER)continue;
                    duties.put(n.key,new Duty(data,town,v,n.job,pos(v.workplace),Routine.WORK));
                    continue;
                }
                var other=relative!=null?relative:partner(list,n,false);
                var center=n.home;
                var hall=publicRoom(l,town,n,act,hour);
                if(hall!=null){
                    center=hall.fit().station();
                    act=Act.PUBLIC;
                }
                switch(act){
                    case MARKET -> {if(market!=null)center=market;else act=Act.TALK;}
                    case INN -> {
                        if(close(n.home,counter))center=counter;
                        else if(town.innDoor!=null&&old!=null&&old.plan()==Routine.SUPPER)continue;
                        else act=relative!=null?Act.FAMILY:Act.TALK;
                    }
                    case LEARN -> {
                        var mentor=list.stream().filter(b->!b.person.minor()&&b.person.workplace!=null
                            &&close(n.home,pos(b.person.workplace))&&b.person.job.equals(v.apprenticeship)).findFirst();
                        if(mentor.isPresent()){other=mentor.get();center=pos(other.person.workplace);}
                        else act=Act.PLAY;
                    }
                    case REST -> {
                        if(entity!=null&&safe(l,here))center=here;
                        else if(market!=null&&seed%2==0)center=market;
                    }
                    default -> {}
                }
                if(act==Act.FAMILY&&relative!=null){
                    var kin=l.getEntity(Scenery.residentId(town.id,relative.key));
                    if(kin!=null&&close(n.home,kin.blockPosition())&&kin.blockPosition().distSqr(relative.home)<=9)
                        center=kin.blockPosition();
                    else if(Lineage.parentOf(relative.person,v)||!Lineage.parentOf(v,relative.person)&&relative.person.id.compareTo(v.id)<0)center=relative.home;
                }
                if(act==Act.PLAY){
                    var play=Citadel.play(v);
                    if(play!=null)center=play;
                    else if(relative!=null)center=relative.home;
                }
                if(act==Act.TALK){
                    if(market!=null&&sky!=Sky.FOG)center=market;
                    else if(other!=null&&other.person.id.compareTo(v.id)<0)center=other.home;
                }
                boolean shelter=act==Act.REFUGE||act==Act.SHELTER;
                if(shelter&&v.lodging.bed())center=pos(v.lodging.rest());
                if(act==Act.MARKET&&sky!=Sky.CLEAR&&sky!=Sky.FOG){
                    act=Act.SHELTER;shelter=true;center=n.home;
                }
                if(v.visitRetry>l.getGameTime()&&v.missedVisit!=null&&pos(v.missedVisit).distSqr(center)<25&&!shelter){
                    center=n.home;act=Act.HOME;
                }
                var place=spot(l,data.realm,center,seed+(act==Act.PLAY?(int)(l.getGameTime()/120%64):0),occupied,shelter);
                if(place==null&&shelter&&close(n.home,counter))place=spot(l,data.realm,counter,seed,occupied,true);
                if(place==null){place=n.home;if(!shelter)act=Act.HOME;}
                v.dayAction=act;

                occupied.add(place);
                String label=act==Act.TALK?CivicDay.custom(town.culture).meeting():act.label;
                if(act==Act.PUBLIC&&hall!=null)label=switch(hall.page()){
                    case CITY_SCHOOL->"На занятиях в школе";
                    case CITY_ARCHIVE->"Читает летопись";
                    case CITY_REGISTRY->"В городской управе";
                    case CITY_COUNCIL->"На заседании совета";
                    default->"У стола снабжения";
                };
                var visit=new Visit(act,other==null?null:other.person,center,label);
                duties.put(n.key,new Duty(data,town,v,n.job,place,Routine.FREE,visit));
                actors.put(n.key,new Scenery.Actor(n.key,actor.type(),actor.name(),place.getX(),place.getZ(),actor.group(),actor.anchor()));
            }
        }
    }

    static void visit(ServerLevel l,Mob mob,Duty d){
        var event=d.visit();
        var v=d.person();
        var act=event.act;
        boolean danger=act==Act.REFUGE;
        if(mob.isNoAi())mob.setNoAi(false);
        if(mob.getTarget()!=null){
            if(!danger)return;
            mob.setTarget(null);
        }
        // A conversation can start on the street. Never grant destination
        // effects (food, study, trade) for meeting someone away from the venue.
        boolean street=false;
        if(act==Act.TALK&&safe(l,mob.blockPosition())){
            for(var guest:d.town().residents){
                if(guest==v||guest.dayAction!=Act.TALK||l.getGameTime()-guest.activeAt>40)continue;
                var neighbour=l.getEntity(Scenery.residentId(d.town().id,"mar_local_"+guest.id));
                if(neighbour instanceof Mob peer&&peer.isAlive()&&!peer.isSleeping()&&peer.getTarget()==null
                        &&mob.distanceToSqr(peer)<=25&&mob.hasLineOfSight(peer)){
                    street=true;break;
                }
            }
        }
        if(street)Streets.cancel(mob);
        else if(!Streets.arrive(l,mob,d))return;
        mob.getNavigation().stop();
        v.activity=event.label;
        if(danger||act==Act.SHELTER){
            v.activity=l.canSeeSky(mob.blockPosition().above())?"Ищет укрытие":danger?"В укрытии · тревога":"Под крышей";
            return;
        }
        int hour=Routine.clock(d.data().realm.hour,l.getDayTime());
        if(act==Act.MARKET&&CivicDay.buyBread(d.town(),v,hour)){
            d.data().setDirty();mob.swing(InteractionHand.MAIN_HAND);
            l.playSound(null,d.at(),SoundEvents.ITEM_PICKUP,SoundSource.NEUTRAL,.22f,.82f);
        }
        boolean meal=act==Act.INN||act==Act.FAMILY;
        if(meal&&Routine.eat(d.town(),v,hour)){
            d.data().setDirty();mob.swing(InteractionHand.MAIN_HAND);
            l.sendParticles(ParticleTypes.HAPPY_VILLAGER,mob.getX(),mob.getEyeY(),mob.getZ(),2,.16,.05,.16,0);
        }
        if(act==Act.PLAY&&Math.floorMod(l.getGameTime()/20+CivicDay.seed(v),5)==0)mob.getJumpControl().jump();
        if(act==Act.MARKET||act==Act.LEARN||act==Act.PUBLIC){
            mob.getLookControl().setLookAt(event.focus.getCenter());
            if((l.getGameTime()/20+v.home)%4==0)mob.swing(InteractionHand.MAIN_HAND);
        }
        if(act==Act.HOME||act==Act.REST)return;
        var other=event.partner;
        int range=act==Act.INN||act==Act.TALK?6:3;
        Entity friend=other==null?null:l.getEntity(Scenery.residentId(d.town().id,"mar_local_"+other.id));
        if(friend==null||range==6&&other.dayAction!=act||!friend.isAlive()||mob.distanceToSqr(friend)>range*range||!mob.hasLineOfSight(friend)){
            if(act==Act.FAMILY||act==Act.LEARN)return;
            friend=null;
            for(var peer:l.getEntitiesOfClass(Mob.class,mob.getBoundingBox().inflate(range,1,range),
                    m->m!=mob&&m.distanceToSqr(mob)<=range*range&&m.getTags().contains("marches_actor")&&!m.isSleeping()&&mob.hasLineOfSight(m))){
                for(var tag:peer.getTags())if(tag.startsWith("mar_local_")){
                    String id=tag.substring("mar_local_".length());
                    for(var guest:d.town().residents)if(guest.id.equals(id)&&(range==3||guest.dayAction==act)){other=guest;friend=peer;break;}
                }
                if(friend!=null)break;
            }
        }
        if(friend instanceof Mob peer&&other!=null&&!peer.isSleeping()&&peer.getTarget()==null&&other.dayAction!=Act.REFUGE){
            mob.getLookControl().setLookAt(peer,35,25);
            if(act==Act.LEARN)v.activity="Обучение ремеслу · наставник "+other.name;
            else if(act==Act.FAMILY||act==Act.TALK)v.activity=event.label+" · "+other.name;
            if((act==Act.TALK||act==Act.INN)&&other.dayAction==act){
                var scene=CivicDay.gathering(d.town().id,hour,act==Act.INN);
                v.activity=scene.label+" · "+other.name;
                long beat=l.getGameTime()/20;
                boolean lead=v.id.compareTo(other.id)<0;
                if(v.nextGesture<=l.getGameTime()){
                    v.nextGesture=l.getGameTime()+40;
                    switch(scene){
                        case SONG -> {
                            if(lead){
                                int note=new int[]{0,3,7,5,3,0,-2,0}[(int)((beat/2)&7)];
                                l.playSound(null,mob.blockPosition(),SoundEvents.NOTE_BLOCK_HARP.value(),
                                    SoundSource.NEUTRAL,.19f,(float)Math.pow(2,note/12.0));
                                l.sendParticles(ParticleTypes.NOTE,mob.getX(),mob.getEyeY()+.4,mob.getZ(),0,(note+12)/24.,0,0,1);
                            }
                        }
                        case TALES -> {if(lead)mob.swing(InteractionHand.MAIN_HAND);}
                        case DANCE -> {
                            if(mob.onGround()&&l.getBlockState(mob.blockPosition().above(2)).isAir()
                                    &&lead==((beat/2&1)==0))mob.getJumpControl().jump();
                        }
                        case TOAST -> {
                            mob.swing(InteractionHand.MAIN_HAND);
                            if(lead)l.playSound(null,mob.blockPosition(),SoundEvents.GLASS_HIT,SoundSource.NEUTRAL,.16f,1.3f);
                        }
                    }
                }
            }
            boolean shared=meal&&v.lastSupperDay==hour/24&&other.lastSupperDay==hour/24;
            if(CivicDay.converse(v,other,hour,shared)){
                d.data().setDirty();mob.swing(InteractionHand.MAIN_HAND);
                var effect=Society.kin(v,other)?ParticleTypes.HEART:ParticleTypes.HAPPY_VILLAGER;
                l.sendParticles(effect,peer.getX(),peer.getEyeY()+.35,peer.getZ(),1,.1,.02,.1,0);
            }
        }
    }
    static void craft(ServerLevel l,Mob mob,Duty d){
        var v=d.person();
        var job=d.job();
        if(job==null||!d.town().fixedCity)return;
        var fixture=v.fixture==null?null:pos(v.fixture);
        if(fixture==null&&v.lodging!=null){
            var plan=BY_BED.get(pos(v.lodging.rest()));
            if(plan!=null)fixture=Quarters.selected(d.town(),plan.key()).station();
        }
        if(fixture==null||fixture.distSqr(mob.blockPosition())>9||!l.hasChunkAt(fixture)){
            v.activity=job.station+" · за работой";
            return;
        }
        mob.getLookControl().setLookAt(fixture.getCenter());
        long tick=l.getGameTime()/20+CivicDay.seed(v);
        var particle=switch(job){
            case SMITH,TOOLMAKER->ParticleTypes.CRIT;
            case COOK,OVENKEEPER,BAKER,INNKEEPER->ParticleTypes.SMOKE;
            case FARMER,GROWER->ParticleTypes.COMPOSTER;
            case MILLHAND,MILLER,BREWER->ParticleTypes.POOF;
            default->ParticleTypes.ASH;
        };
        v.activity=switch(job){
            case SMITH,TOOLMAKER->tick%6<4?"Обрабатывает металл":"Осматривает изделие";
            case COOK,OVENKEEPER,BAKER,INNKEEPER->tick%6<4?"Готовит у печи":"Проверяет припасы";
            case MASON,MINER,BUILDER->tick%6<4?"Обтёсывает камень":"Проверяет кладку";
            case CARPENTER->"Подгоняет доски";case SADDLER->"Сшивает кожу";
            case MILLER,MILLHAND->"Просеивает муку";case BREWER->"Готовит солод";default->"Сортирует урожай";
        };
        if(tick%6==0||tick%6==2){
            mob.swing(InteractionHand.MAIN_HAND);
            if(tick%12==0){
                var sound=switch(job){
                    case SMITH,TOOLMAKER -> SoundEvents.ANVIL_USE;
                    case COOK,BAKER,OVENKEEPER,INNKEEPER -> SoundEvents.FURNACE_FIRE_CRACKLE;
                    case BUILDER,MASON,MINER -> SoundEvents.STONE_HIT;
                    default -> SoundEvents.WOOD_HIT;
                };
                l.playSound(null,fixture,sound,SoundSource.BLOCKS,.17f,1.05f);
            }
            l.sendParticles(particle,fixture.getX()+.5,fixture.getY()+1.05,fixture.getZ()+.5,3,.12,.06,.12,.02);
        }
    }
    private static final Map<BlockPos,Quarters.Fit> BY_BED=new HashMap<>();
    static {
        for(var f:Quarters.plans.values())if(f.bed()!=null)BY_BED.put(f.bed(),f);
        for(var f:Quarters.alternatives())BY_BED.put(f.bed(),f);
    }
}
