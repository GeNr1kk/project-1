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
    static void protect(LivingIncomingDamageEvent event){
        var victim=event.getEntity();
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
                // Pull aggression off a registered resident only while there is a nearby post.
                var mob=(Mob)event.getSource().getEntity();
                if(mob.getTarget()==victim){
                    for(int i=0;i<posts(t);i++){
                        var sentry=l.getEntity(Scenery.residentId(t.id,key(t,i)));
                        if(sentry instanceof Mob guard&&guard.isAlive()&&guard.distanceToSqr(victim)<=24*24){
                            mob.setTarget(null);
                            break;
                        }
                    }
                }
            }
            return;
        }
    }
}
