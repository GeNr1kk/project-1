package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.effect.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.item.UseAnim;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import ru.middleearth.marches.steel.Steel;

final class Arms {
    enum Move {
        CUT("Косой разрез",16,18), CRUSH("Раскол",24,43), PIN("Пригвождение",18,23),
        BASH("Удар щитом",17,31), HOOK("Хук",12,20), AIM("Точный выстрел",14,26);
        final String title;final int cost,pressure;
        Move(String name,int cost,int pressure){title=name;this.cost=cost;this.pressure=pressure;}
    }
    private record Prepared(Move move,long expires){}
    private record Contact(long tick,Move move,boolean counter,boolean finish,int force){}
    private static final Map<ServerPlayer,Prepared> pending=new WeakHashMap<>();
    private static final Map<Mob,Resolve> posture=new WeakHashMap<>();
    private static final Map<Mob,Contact> contacts=new WeakHashMap<>();
    private static final String AIM="marches_draw";
    static void install(){
        NeoForge.EVENT_BUS.addListener(Arms::before);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,Arms::arrow);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH,Arms::after);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,Arms::release);
        NeoForge.EVENT_BUS.addListener(Arms::stop);
    }
    private static void stop(ServerStoppedEvent e){pending.clear();posture.clear();contacts.clear();}
    private static Move move(ServerPlayer p){
        if(p.getMainHandItem().getUseAnimation()==UseAnim.BOW)return Move.AIM;
        return switch(Steel.style(p)){
            case HEAVY->Move.CRUSH;case BLADE->Move.CUT;case REACH->Move.PIN;
            case GUARD->Move.BASH;case FIST->Move.HOOK;default->null;
        };
    }
    static boolean prime(ServerPlayer p){
        long t=p.level().getGameTime();
        var s=Duel.state(p);var move=move(p);
        if(move==null||t<s.ready||t<s.skillReady||!s.spend(t,move.cost))return false;
        s.skillReady=t+62;s.ready=t+8;
        pending.put(p,new Prepared(move,t+48));
        p.displayClientMessage(Component.literal("✦ "+move.title).withColor(0xE0BC72),true);
        Steel.cue(p,1,9);
        return true;
    }
    private static boolean prepared(ServerPlayer p,Move move,long t){
        var a=pending.get(p);return a!=null&&a.move==move&&t<a.expires;
    }
    private static void release(ArrowLooseEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!event.hasAmmo()||event.getCharge()<18)return;
        long t=p.level().getGameTime();
        if(!prepared(p,Move.AIM,t)||move(p)!=Move.AIM)return;
        pending.remove(p);Duel.state(p).aimTick=t;
    }
    static void arrow(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event){
        if(event.getEntity() instanceof AbstractArrow arrow&&!event.loadedFromDisk()
                &&arrow.getOwner() instanceof ServerPlayer p){
            var s=Duel.state(p);
            if(s.aimTick==p.level().getGameTime()){
                arrow.getPersistentData().putBoolean(AIM,true);s.aimTick=-1;
            }
        }
    }
    static boolean broken(Mob mob){
        var state=posture.get(mob);
        return state!=null&&state.open(mob.level().getGameTime());
    }
    private static boolean eligible(Mob m){
        return !m.getTags().contains("marches_actor")&&(m instanceof Enemy||Keeper.slot(m)>=0);
    }
    private static void before(LivingDamageEvent.Pre e){
        if(!(e.getEntity() instanceof Mob m)||!eligible(m)||!(e.getNewDamage()>0)
                ||!(e.getSource().getEntity() instanceof ServerPlayer p)||p.isSpectator())return;
        var direct=e.getSource().getDirectEntity();
        boolean bow=direct instanceof AbstractArrow;
        if(Duel.casting(p))return;
        if(!bow&&(direct!=p||!e.getSource().is(DamageTypes.PLAYER_ATTACK)))return;
        long t=p.level().getGameTime();
        var s=Duel.state(p);
        var kind=bow?Move.AIM:move(p);
        if(kind==null||!bow&&kind==Move.AIM)return;
        boolean special=bow?direct.getPersistentData().getBoolean(AIM):prepared(p,kind,t);
        boolean critical=!bow&&Steel.counter(p,m);
        int slot=Keeper.slot(m);
        boolean boss=slot>=0,late=boss&&EncounterBalance.of(slot).late();
        boolean open=broken(m),low=m.getHealth()<=m.getMaxHealth()*(boss?.12f:.28f);
        boolean finisher=low&&open&&(bow?special:s.energy>=8);
        boolean full=t>=s.nextImpact;
        if(!full&&!bow)return;
        int force=bow?9:switch(kind){case CRUSH->22;case HOOK->7;case BASH->15;default->12;};
        force+=critical?24:0;
        if(Vocations.recordOf(p).trained(Mastery.Perk.FORCE))force+=3;
        if(special)force+=kind.pressure;
        float factor=Resolve.bonus(late,boss,critical,special,open,finisher);
        e.setNewDamage(e.getNewDamage()*factor);
        contacts.put(m,new Contact(t,special?kind:null,critical,finisher,force));
    }
    private static void after(LivingDamageEvent.Post e){
        if(!(e.getEntity() instanceof Mob m)||!(e.getSource().getEntity() instanceof ServerPlayer p))return;
        var hit=contacts.remove(m);long t=p.level().getGameTime();
        if(hit==null||hit.tick!=t||!(e.getNewDamage()>0))return;
        var s=Duel.state(p);
        if(hit.move==Move.AIM)e.getSource().getDirectEntity().getPersistentData().remove(AIM);
        else if(hit.move!=null)pending.remove(p);
        s.nextImpact=t+5;
        int slot=Keeper.slot(m);
        boolean boss=slot>=0;
        int cap=Resolve.capacity(slot,m.getMaxHealth());
        var g=posture.computeIfAbsent(m,x->new Resolve());
        boolean cracked=g.apply(t,hit.force,cap,boss?(EncounterBalance.of(slot).late()?24:34):30);
        if(cracked){
            Steel.cue(m,1,3);
            if(!boss&&m.isAlive()){
                m.getNavigation().stop();
                m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,24,3,false,false));
            }
        }
        if(hit.move!=null&&!boss&&m.isAlive()){
            switch(hit.move){
                case PIN,AIM -> m.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,36,2,false,false));
                case BASH,HOOK -> m.knockback(hit.move==Move.BASH?.82:.49,p.getX()-m.getX(),p.getZ()-m.getZ());
                case CUT -> m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,44,0,false,false));
                case CRUSH -> m.getNavigation().stop();
            }
        }
        if(hit.finish){
            g.openUntil=t;Steel.cue(p,1,10);
            p.serverLevel().sendParticles(ParticleTypes.SWEEP_ATTACK,m.getX(),m.getY()+1,m.getZ(),2,.2,.17,.2,0);
        }
        String title=hit.finish?"Добивание":cracked?"Стойка сломлена":hit.counter?"Критический ответ":
            hit.move!=null?hit.move.title:null;
        if(title!=null){
            p.displayClientMessage(Component.literal("✦ "+title).withColor(hit.finish?0xff9674:0xE5C27D),true);
            p.serverLevel().playSound(null,m.blockPosition(),cracked?SoundEvents.SHIELD_BREAK:SoundEvents.PLAYER_ATTACK_CRIT,
                    SoundSource.PLAYERS,.62f,hit.finish?.71f:1.1f);
            p.serverLevel().sendParticles(ParticleTypes.CRIT,m.getX(),m.getY()+1,m.getZ(),10,.34,.28,.34,.05);
        }else if(m.isAlive()&&g.stress>0)
            p.displayClientMessage(Component.literal("Стойка врага  "+(cap-g.stress)+" / "+cap).withColor(0xCFB897),true);
        if(Boolean.getBoolean("marches.combatTrial"))
            com.mojang.logging.LogUtils.getLogger().info("STEEL slot={} move={} response={} break={} finish={} damage={}",slot,hit.move,hit.counter,cracked,hit.finish,e.getNewDamage());
    }
}