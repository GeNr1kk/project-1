package ru.middleearth.marches;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.network.chat.Component;
import net.minecraft.core.particles.ParticleTypes;
import static net.minecraft.world.effect.MobEffects.*;
import static ru.middleearth.marches.Vocations.buff;

final class Echoes {
    static void signal(ServerPlayer p,Careers.Record a,int events){
        if(!p.isAlive()||p.isSpectator()||a.mask()==0)return;
        long t=Vocations.now(p);
        int n=Inscriptions.pick(a,events,t);
        if(n<0)return;
        var rune=Inscriptions.at(a.chosen,n);
        apply(p,a,rune.action(),t);
        Marches.ledger(p.server).setDirty();
        p.serverLevel().sendParticles(ParticleTypes.ENCHANTED_HIT,p.getX(),p.getY()+1,p.getZ(),5,.33,.43,.33,.03);
        p.displayClientMessage(Component.literal("✦ "+rune.name()).withColor(0xedc47c),true);
    }
    private static void restore(ServerPlayer p,int amount){
        var d=Duel.state(p);d.energy=Math.min(100,d.energy+amount);
    }
    static void apply(ServerPlayer p,Careers.Record a,int action,long t){
        switch(action){
            case 0 -> buff(p,MOVEMENT_SPEED,80,0);
            case 1 -> buff(p,DAMAGE_BOOST,60,0);
            case 2 -> buff(p,DAMAGE_RESISTANCE,60,0);
            case 3 -> restore(p,9);
            case 4 -> a.charge=Math.min(100,a.charge+6);
            case 5 -> p.heal(1);
            case 6 -> buff(p,REGENERATION,80,0);
            case 7 -> buff(p,ABSORPTION,100,0);
            case 8 -> buff(p,NIGHT_VISION,400,0);
            case 9 -> buff(p,SLOW_FALLING,120,0);
            case 10 -> buff(p,JUMP,100,0);
            case 11 -> buff(p,FIRE_RESISTANCE,160,0);
            case 12 -> buff(p,WATER_BREATHING,240,0);
            case 13 -> buff(p,DIG_SPEED,100,0);
            case 14 -> buff(p,INVISIBILITY,60,0);
            case 15 -> {p.removeEffect(POISON);restore(p,3);}
            case 16 -> {p.removeEffect(BLINDNESS);buff(p,NIGHT_VISION,240,0);}
            case 17 -> {p.removeEffect(WEAKNESS);a.charge=Math.min(100,a.charge+3);}
            case 18 -> {p.removeEffect(MOVEMENT_SLOWDOWN);buff(p,MOVEMENT_SPEED,40,0);}
            case 19 -> {p.clearFire();p.heal(.5f);}
            case 20 -> a.ready=Math.max(t,a.ready-20);
            case 21 -> a.ultimate=Math.max(t,a.ultimate-40);
            case 22 -> a.empowered=Math.max(a.empowered,t+60);
            case 23 -> {buff(p,MOVEMENT_SPEED,40,0);buff(p,DIG_SPEED,40,0);}
            case 24,25,26,27 -> {
                for(var q:p.serverLevel().players()){
                    if(p!=q&&(!q.isAlive()||q.isSpectator()||!p.isAlliedTo(q)||p.distanceToSqr(q)>100||!p.hasLineOfSight(q)))continue;
                    switch(action){
                        case 24->q.heal(1);
                        case 25->restore(q,5);
                        case 26->buff(q,MOVEMENT_SPEED,60,0);
                        case 27->buff(q,DAMAGE_RESISTANCE,40,0);
                    }
                }
            }
            case 28,29,30,31 -> {
                int r=action==28?9:action==31?4:5;
                var targets=p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(r),
                    m->p.distanceToSqr(m)<=r*r&&Vocations.hostile(p,m)&&p.hasLineOfSight(m));
                for(var m:targets){
                    if(action==28)buff(m,GLOWING,100,0);
                    else if(!Duel.guardian(m))switch(action){
                        case 29->buff(m,MOVEMENT_SLOWDOWN,40,0);
                        case 30->buff(m,WEAKNESS,60,0);
                        case 31->m.knockback(.65,p.getX()-m.getX(),p.getZ()-m.getZ());
                    }
                }
            }
            default -> throw new IllegalArgumentException("Unknown action "+action);
        }
    }
}
