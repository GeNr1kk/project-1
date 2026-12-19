package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import static ru.middleearth.marches.Realm.*;

/** Assign standing positions without modifying the atlas or loading distant chunks. */
final class Workplaces {
    static BlockPos pos(Place p){return new BlockPos(p.x(),p.y(),p.z());}
    static Place place(BlockPos p){return new Place(p.getX(),p.getY(),p.getZ());}
    static boolean safe(ServerLevel level,BlockPos at){
        if(!level.hasChunkAt(at))return false;
        var floor=level.getBlockState(at.below());
        return (floor.isFaceSturdy(level,at.below(),Direction.UP)||floor.is(Blocks.DIRT_PATH))&&!floor.is(BlockTags.LEAVES)
            &&!floor.is(Blocks.MAGMA_BLOCK)&&floor.getFluidState().isEmpty()
            &&level.getBlockState(at).isAir()&&level.getBlockState(at.above()).isAir();
    }
    private static boolean matches(Profession job,Block b){
        return switch(job){
            case SMITH -> b==Blocks.SMITHING_TABLE||b==Blocks.ANVIL||b==Blocks.BLAST_FURNACE;
            case GROWER -> b==Blocks.COMPOSTER;
            case BREWER -> b==Blocks.BREWING_STAND;
            case FARMER -> b==Blocks.COMPOSTER||b==Blocks.HAY_BLOCK;
            case BUILDER,CARPENTER,MILLHAND -> b==Blocks.CRAFTING_TABLE;
            case OVENKEEPER -> b==Blocks.FURNACE;
            case TOOLMAKER -> b==Blocks.ANVIL;
            case SADDLER -> b==Blocks.CAULDRON;
            case MASON,MINER -> b==Blocks.STONECUTTER;
            case MILLER -> b==Blocks.GRINDSTONE;
            case COOK -> b==Blocks.SMOKER||b==Blocks.FURNACE;
            case INNKEEPER -> b==Blocks.SMOKER||b==Blocks.BARREL;
            default -> false;
        };
    }
    private record Site(BlockPos at,BlockPos fixture){}
    // One bounded walk from the marketplace, shared by all new assignments in this town.
    private static List<BlockPos> streets(ServerLevel level,BlockPos center){
        Set<BlockPos> visited=new LinkedHashSet<>();
        Queue<BlockPos> queue=new ArrayDeque<>();
        if(safe(level,center)){visited.add(center);queue.add(center);}
        while(!queue.isEmpty()&&visited.size()<480){
            var from=queue.remove();
            for(var dir:Direction.Plane.HORIZONTAL){
                var next=from.relative(dir);
                if(next.distSqr(center)>14*14)continue;
                if(!safe(level,next)){
                    if(level.getBlockState(from.above(2)).isAir()&&safe(level,next.above()))next=next.above();
                    else if(safe(level,next.below())&&level.getBlockState(next.above()).isAir())next=next.below();
                    else continue;
                }
                if(visited.add(next))queue.add(next);
            }
        }
        return List.copyOf(visited);
    }
    private static Site choose(ServerLevel l,Profession job,BlockPos center,Set<BlockPos> used,
                               List<BlockPos> streets,Moria hall,int index,Place mill){
        if(hall!=null){
            for(int n=0;n<16;n++){
                var at=hall.lane(2+(3*index+n)%16,index%2==0?-1:1);
                if(Moria.floor(l,at)&&!used.contains(at))return new Site(at,null);
            }
            return null;
        }
        if(mill!=null){
            var stone=pos(mill);
            if(!l.hasChunkAt(stone)||!l.getBlockState(stone).is(Blocks.GRINDSTONE))return null;
            for(var d:Direction.Plane.HORIZONTAL){
                var at=stone.relative(d);
                if(!used.contains(at)&&safe(l,at))return new Site(at,stone);
            }
            return null;
        }
        Site yard=null;
        for(var at:streets){
            if(used.contains(at))continue;
            for(var d:Direction.Plane.HORIZONTAL){
                var block=at.relative(d);
                if(l.hasChunkAt(block)&&matches(job,l.getBlockState(block).getBlock()))return new Site(at,block);
            }
            if(yard==null&&at.distSqr(center)>=9&&used.stream().noneMatch(p->p.distSqr(at)<4))
                yard=new Site(at,null);
        }
        return yard;
    }
    static Map<String,Duty> prepare(ServerLevel l,Marches.Ledger data,Map<String,Scenery.Actor> actors,boolean millenaire){
        var duties=new HashMap<String,Duty>();
        int hour=Routine.clock(data.realm.hour,l.getDayTime());
        for(var t:data.realm.towns.values()){
            if(t.external||t.residents.isEmpty())continue;
            if(!actors.containsKey("mar_local_"+t.residents.getFirst().id)
                    &&t.residents.stream().noneMatch(v->actors.containsKey("mar_local_"+v.id)))continue;
            boolean minas=t.id.equals(MinasBakery.CITY);
            var hall=Moria.of(t.id);
            BlockPos center=minas?MinasBakery.STATION:t.meeting==null?null:pos(t.meeting);
            var used=new HashSet<BlockPos>();
            if(center!=null)used.add(center);
            for(var v:t.residents)if(v.workplace!=null)used.add(pos(v.workplace));
            if(center==null)center=Scenery.surface(l,t.x,t.z);
            if(center==null||!l.hasChunkAt(center))continue;
            boolean changed=false;
            if(!minas&&hall==null&&(!safe(l,center)||Scenery.claimed(data.realm,center,null))){
                var better=MarketSites.nearby(l,data.realm,center);
                if(better!=null){
                    center=better;used.add(center);t.meeting=place(center);changed=true;
                }
            }
            changed|=Households.survey(l,data.realm,t,center);
            List<BlockPos> streets=null;
            for(int i=0;i<t.residents.size();i++){
                var v=t.residents.get(i);
                var job=Profession.of(t,v);
                String key="mar_local_"+v.id;
                var actor=actors.get(key);
                if(actor==null||job==null)continue;
                v.atWorkHour=-1;v.activity=null;
                if(job==Profession.BAKER)continue;
                if(!v.employer.isEmpty()){
                    if(v.workplace!=null){
                        used.remove(pos(v.workplace));v.leaveWorkplace();changed=true;
                    }
                    continue;
                }
                if(millenaire&&NorthTrade.city(t.id)&&NorthMarkets.assigned(t,v))continue;
                Place mill=job==Profession.MILLER?t.completedSites.get(BuildingUse.MILL):null;
                if(v.workplace!=null){
                    var at=pos(v.workplace);
                    if(!l.hasChunkAt(at)||(v.fixture!=null&&!l.hasChunkAt(pos(v.fixture))))continue;
                    if(!safe(l,at)||Scenery.claimed(data.realm,at,null)||(hall!=null&&!Moria.floor(l,at))||(mill!=null&&!mill.equals(v.fixture))
                            ||(v.fixture!=null&&!v.fixtureBlock.equals(blockId(l,pos(v.fixture))))){
                        used.remove(at);v.leaveWorkplace();changed=true;
                    }
                }
                if(v.workplace==null){
                    if(l.getGameTime()<v.retryWorkAt)continue;
                    v.retryWorkAt=l.getGameTime()+100;
                    if(streets==null&&hall==null&&mill==null)streets=streets(l,center);
                    var site=choose(l,job,center,used,streets,hall,i,mill);
                    if(site==null)continue;
                    v.workplace=place(site.at);used.add(site.at);
                    if(site.fixture!=null){v.fixture=place(site.fixture);v.fixtureBlock=blockId(l,site.fixture);}
                    changed=true;
                }
            }
            for(var v:t.residents){
                var job=Profession.of(t,v);
                String key="mar_local_"+v.id;
                var actor=actors.get(key);
                if(actor==null||job==null&&!v.minor())continue;
                var plan=Routine.plan(v,job,hour);
                if(job==Profession.INNKEEPER&&plan==Routine.WORK&&t.inn!=null)plan=Routine.SUPPER;
                BlockPos at=switch(plan){
                    case WORK -> v.workplace==null||job==Profession.MILLER&&t.grows()&&!t.millOperating?null:pos(v.workplace);
                    case SLEEP -> v.lodging==null?null:pos(v.lodging.entrance());
                    case SUPPER -> t.innDoor!=null?pos(t.innDoor):Households.evening(l,data.realm,t,v);
                    case DELIVER -> GoodsDelivery.receiver(l,t,center);
                    default -> null;
                };
                if(at==null||!safe(l,at))continue;
                String name=actor.name();
                if(plan==Routine.DELIVER)name+=" · несёт "+v.parcel.good().label+" ×"+v.parcel.amount();
                actors.put(key,new Scenery.Actor(key,actor.type(),name,at.getX(),at.getZ(),actor.group(),actor.anchor()));
                duties.put(key,new Duty(data,t,v,job,at,plan));
            }
            if(changed){
                data.setDirty();t.linked=false;
                if(millenaire){
                    if(minas)MinasCity.register(l,t);
                    else AtlasVillages.sync(l,t);
                }
            }
        }
        return duties;
    }
    private static String blockId(ServerLevel l,BlockPos p){
        return BuiltInRegistries.BLOCK.getKey(l.getBlockState(p).getBlock()).toString();
    }
    record Duty(Marches.Ledger data,Town town,Resident person,Profession job,BlockPos at,Routine plan,People.Visit visit){
        Duty(Marches.Ledger data,Town town,Resident person,Profession job,BlockPos at,Routine plan){
            this(data,town,person,job,at,plan,null);
        }
        // Older villages used the heightmap for spawning. A worker can be trapped on
        // a roof or in a closed room. Try the street before recovering at the market.
        private BlockPos approach(ServerLevel l,Mob mob){
            if(WestRoad.town(town.id)||NorthTrade.city(town.id)||CityCourts.assigned(town,person)||town.id.equals(MinasBakery.CITY)&&plan==Routine.SLEEP&&MinasHomes.home(person)!=null){
                if(++person.stalled>=8&&safe(l,at)){
                    mob.getNavigation().stop();
                    mob.teleportTo(at.getX()+.5,at.getY(),at.getZ()+.5);
                    person.stalled=0;
                }
                return at;
            }
            if(town.meeting==null)return at;
            long now=l.getGameTime();
            double distance=mob.blockPosition().distSqr(at);
            if(now-person.lastWalk>40||distance<person.closest){
                person.stalled=0;person.closest=distance;
            }else person.stalled++;
            person.lastWalk=now;
            if(person.stalled<8)return at;
            if(person.stalled>=18&&safe(l,at)&&!Scenery.claimed(data.realm,at,null)){
                mob.getNavigation().stop();
                mob.teleportTo(at.getX()+.5,at.getY(),at.getZ()+.5);
                person.stalled=0;person.closest=Double.MAX_VALUE;
                return at;
            }
            var street=pos(town.meeting);
            if(!safe(l,street)||mob.blockPosition().distSqr(street)>=24*24)return at;
            if(mob.getBlockY()>=Math.max(street.getY(),at.getY())+4){
                if(mob.blockPosition().distSqr(street)>4){
                    mob.getNavigation().stop();
                    mob.teleportTo(street.getX()+.5,street.getY(),street.getZ()+.5);
                }
                person.stalled=0;person.closest=Double.MAX_VALUE;
                return at;
            }
            return mob.blockPosition().distSqr(street)>4?street:at;
        }
        void perform(ServerLevel l,Mob mob){
            if(visit!=null){People.visit(l,mob,this);return;}
            Streets.cancel(mob);
            int hour=Routine.clock(data.realm.hour,l.getDayTime());
            if(plan==Routine.SLEEP&&mob.isSleeping()&&mob.getSleepingPos().filter(pos(person.lodging.rest())::equals).isPresent()){
                person.activity=person.lodging.bed()?"Спит дома":"Спит на ночлеге";return;
            }
            if(mob.isNoAi())mob.setNoAi(false);
            if(mob.getTarget()!=null)return;
            if(Delving.CITY.equals(town.id)&&Math.abs(mob.getY()-at.getY())>4)
                mob.teleportTo(at.getX()+.5,at.getY(),at.getZ()+.5);
            boolean guest=plan==Routine.SUPPER&&mob.getTags().contains("marches_inn");
            if(plan==Routine.DELIVER){
                person.activity="Доставка · "+person.parcel.good().label+" ×"+person.parcel.amount();
                GoodsDelivery.show(l,mob,person.parcel);
            }
            if(!guest&&(mob.blockPosition().distSqr(at)>2||Math.abs(mob.getY()-at.getY())>.55
                    ||plan==Routine.WORK&&person.fixture!=null&&mob.blockPosition().distSqr(pos(person.fixture))>4)){
                if(plan==Routine.WORK)person.activity="Идёт к рабочему месту";
                if(plan==Routine.SLEEP)person.activity="Идёт домой";
                if(plan==Routine.SUPPER)person.activity="Идёт в трактир";
                Moria.schedule(mob,approach(l,mob));return;
            }
            person.stalled=0;person.closest=Double.MAX_VALUE;
            mob.getNavigation().stop();
            if(plan==Routine.SLEEP){Households.sleep(l,mob,person);return;}
            if(plan==Routine.DELIVER){
                if(l.getGameTime()<person.retryDelivery){person.activity="Ожидает места на складе";return;}
                if(Routine.deliver(person,hour,p->GoodsDelivery.accept(l,town,p))){
                    data.setDirty();person.activity="Партия сдана";mob.swing(InteractionHand.MAIN_HAND);
                }else{
                    person.retryDelivery=l.getGameTime()+100;person.activity="Склад недоступен или заполнен";
                }
                return;
            }
            if(plan==Routine.SUPPER){
                if(!guest){
                    var seat=Households.evening(l,data.realm,town,person);
                    if(seat==null)return;
                    mob.teleportTo(seat.getX()+.5,seat.getY(),seat.getZ()+.5);
                    Households.rememberDoor(mob,at);mob.addTag("marches_inn");
                }
                mob.setNoAi(true);
                var focus=job==Profession.INNKEEPER&&town.innDoor!=null?pos(town.innDoor):pos(town.inn);
                if(job!=Profession.INNKEEPER){
                    int best=0;
                    for(var other:town.residents)if(other!=person){
                        int affinity=Society.affinity(person,other);
                        if(affinity<=best)continue;
                        var friend=l.getEntity(Scenery.residentId(town.id,"mar_local_"+other.id));
                        if(friend!=null&&friend.getTags().contains("marches_inn")&&friend.distanceToSqr(mob)<64){
                            best=affinity;focus=friend.blockPosition();
                        }
                    }
                }
                float yaw=(float)Math.toDegrees(Math.atan2(focus.getZ()+.5-mob.getZ(),focus.getX()+.5-mob.getX()))-90;
                mob.setYRot(yaw);mob.setYHeadRot(yaw);mob.setYBodyRot(yaw);
                if(job!=Profession.INNKEEPER){
                    if(Routine.eat(town,person,hour)){
                        data.setDirty();mob.swing(InteractionHand.MAIN_HAND);
                        l.sendParticles(ParticleTypes.HAPPY_VILLAGER,mob.getX(),mob.getY()+1.6,mob.getZ(),3,.2,.15,.2,.03);
                    }
                    person.activity=person.lastSupperDay==hour/24?"Ужинает в трактире":"В трактире · хлеб закончился";
                    return;
                }
                person.activity="Принимает гостей";
            }
            if(plan==Routine.WORK&&person.fixture!=null){
                var target=pos(person.fixture);
                mob.getLookControl().setLookAt(target.getX()+.5,target.getY()+.5,target.getZ()+.5);
            }
            if(plan==Routine.WORK)People.craft(l,mob,this);
            person.atWorkHour=hour;
            if(!NorthTrade.city(town.id)&&!Delving.CITY.equals(town.id)&&job.order(town,person,hour)){
                data.setDirty();
                l.sendParticles(ParticleTypes.HAPPY_VILLAGER,mob.getX(),mob.getY()+1.6,mob.getZ(),4,.2,.15,.2,.03);
            }
            if((l.getGameTime()/20+person.home)%4==0)mob.swing(InteractionHand.MAIN_HAND);
        }
    }
}
