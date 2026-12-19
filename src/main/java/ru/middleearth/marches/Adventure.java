package ru.middleearth.marches;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import static ru.middleearth.marches.Tales.*;

final class Adventure {
    static boolean eligible(ServerPlayer p){
        return p.isAlive()&&!p.isSpectator()&&!p.isCreative()&&StaticMap.middleEarth(p.level());
    }
    static void hunt(LivingDeathEvent event){
        if(event.isCanceled()||!(event.getSource().getEntity() instanceof ServerPlayer p)||!eligible(p)
            ||!(event.getEntity() instanceof MordorHost m)||!m.getTags().contains("marches_wild"))return;
        advance(p,Kind.HUNT);
    }
    static void advance(ServerPlayer p,Kind kind){
        var ledger=Marches.ledger(p.server);
        var c=ledger.realm.citizen(p.getStringUUID());var log=c.tales;
        if(log.active==null||log.active.kind()!=kind||!eligible(p))return;
        int before=log.step;log.advance(kind,Wards.time(p));
        if(before!=log.step){
            ledger.setDirty();
            p.displayClientMessage(Component.literal(kind.title+" · "+log.step+"/"+kind.count+
                (log.step==kind.count?" · Вернитесь за наградой":"")).withColor(0xe1bf79),false);
        }
    }
    static void tick(ServerPlayer p,Marches.Ledger d,Realm.Citizen c,long now){
        var log=c.tales;var a=log.active;
        if(a==null)return;
        if(log.expire(now)){
            d.setDirty();p.displayClientMessage(Component.literal(a.kind().title+" · срок истёк"),false);return;
        }
        if(!eligible(p))return;
        var r=d.realm;var town=r.towns.get(a.home());
        if(town==null)return;
        var k=a.kind();var at=goal(r,a,log.step);
        if(k==Kind.HERD&&log.step==0&&p.isShiftKeyDown()){
            for(var mob:p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,p.getBoundingBox().inflate(12),
                m->m.isAlive()&&m.getTags().contains("marches_wild")&&(m instanceof WildBeast||Range.horse(m)&&!((net.minecraft.world.entity.animal.horse.Horse)m).isTamed())))
                if(p.hasLineOfSight(mob)&&p.distanceToSqr(mob)<=144){advance(p,k);break;}
        }
        if(at==null)return;
        int x=p.getBlockX(),z=p.getBlockZ();
        if(log.step<k.count&&k.good==null&&at.near(x,z)&&p.onGround()&&(k!=Kind.NIGHT||p.serverLevel().isNight())){
            advance(p,k);return;
        }
        if(log.tracking&&c.rings.tracking==null&&c.pages.pin.isEmpty()&&p.tickCount%100<20){
            int distance=(int)Math.hypot(at.x()-x,at.z()-z);
            p.displayClientMessage(Component.literal(k.title+" · "+(at.near(x,z)?"Откройте /marches tales":distance+" бл. · X "+at.x()+" Z "+at.z())).withColor(0xe1bf79),true);
        }
    }
}