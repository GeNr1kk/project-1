package ru.middleearth.marches;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.effect.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import ru.middleearth.marches.steel.Steel;
import static ru.middleearth.marches.Careers.*;
import static ru.middleearth.marches.Mastery.Perk.*;

final class Vocations {
    static void install(){
        NeoForge.EVENT_BUS.addListener(Vocations::impact);
        NeoForge.EVENT_BUS.addListener(Vocations::empower);
    }
    static long now(ServerPlayer p){return p.server.overworld().getGameTime();}
    static Realm.Citizen citizen(ServerPlayer p){return Marches.ledger(p.server).realm.citizen(p.getStringUUID());}
    static Careers.Record recordOf(ServerPlayer p){return citizen(p).hero.career;}
    static boolean fail(ServerPlayer p,String msg){
        p.displayClientMessage(Component.literal(msg).withColor(0xebb787),true);return false;
    }
    static boolean select(ServerPlayer p,Realm.Citizen c,int id){
        if(!p.isAlive()||p.isSleeping()||p.isSpectator()||c.choosingOrigin||c.race.isBlank()
                ||id<0||id>=specs.size())return false;
        if(!c.hero.career.choose(specs.get(id).key(),now(p)))return false;
        HeroProgress.apply(p,c);
        p.playNotifySound(SoundEvents.ENCHANTMENT_TABLE_USE,SoundSource.PLAYERS,.8f,.8f);
        return true;
    }
    static boolean hostile(ServerPlayer p,Mob m){
        return m.isAlive()&&!p.isAlliedTo(m)&&!m.getTags().contains("marches_actor")&&(Duel.guardian(m)?Keeper.engaged(p,m):m instanceof Enemy||m.getTarget()==p);
    }
    static void empower(LivingDamageEvent.Pre e){
        if(e.getNewDamage()<=0)return;
        if(e.getEntity() instanceof ServerPlayer target&&e.getSource().getEntity() instanceof Mob){
            var a=recordOf(target);
            if(a.trained(HOLD)&&target.onGround()&&!target.isSprinting())e.setNewDamage(e.getNewDamage()*.94f);
            if(a.trained(LAST)&&target.getHealth()<target.getMaxHealth()*.4f)e.setNewDamage(e.getNewDamage()*.88f);
        }
        if(!(e.getSource().getEntity() instanceof ServerPlayer p)||!(e.getEntity() instanceof Mob m)||!hostile(p,m))return;
        var a=recordOf(p);
        float scale=a.empowered>now(p)?(a.trained(STRIKE)?1.5f:1.35f):1;
        if(a.trained(ARROW)&&e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow)scale+=.08f;
        if(a.trained(FINISH)&&m.getHealth()<.3f*m.getMaxHealth()
                ||a.trained(AMBUSH)&&m.getHealth()>=m.getMaxHealth()
                ||a.trained(HUNT)&&p.distanceToSqr(m)>64
                ||a.trained(DESPERATE)&&p.getHealth()<p.getMaxHealth()*.4f)scale+=.12f;
        if(a.trained(RUSH)&&p.isSprinting())scale+=.1f;
        if(a.trained(DUEL)&&p.distanceToSqr(m)<=9)scale+=.08f;
        // Stacked damage perks retain value, with diminishing returns past +50%.
        if(scale>1.5f)scale=1.5f+(scale-1.5f)*.5f;
        e.setNewDamage(e.getNewDamage()*scale);
    }
    static void impact(LivingDamageEvent.Post e){
        if(!(e.getNewDamage()>0))return;
        if(e.getSource().getEntity() instanceof ServerPlayer p&&e.getEntity() instanceof Mob m
                &&(m instanceof Enemy||Duel.guardian(m))&&!p.isAlliedTo(m)&&!m.getTags().contains("marches_actor")){
            var a=recordOf(p);a.empowered=0;
            boolean direct=e.getSource().getDirectEntity()==p;
            if(a.mask()!=0&&now(p)>=a.nextRune)
                Echoes.signal(p,a,Inscriptions.strike(direct,p.level().isNight(),m.getHealth()/m.getMaxHealth(),
                    p.distanceToSqr(m),p.isSprinting(),p.isShiftKeyDown(),p.onGround(),a.charge,Duel.state(p).energy));
            if(direct||e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow)gain(p,direct?10:13);
        }else if(e.getEntity() instanceof ServerPlayer p&&e.getSource().getEntity() instanceof LivingEntity enemy){
            var a=recordOf(p);
            if(enemy!=p&&a.mask()!=0&&now(p)>=a.nextRune)
                Echoes.signal(p,a,Inscriptions.wound(p.getArmorValue()>=10,p.level().isNight(),
                    p.getHealth()<p.getMaxHealth()*.5,p.distanceToSqr(enemy)<=16));
            gain(p,7);
        }
    }
    static void gain(ServerPlayer p,int amount){
        var a=recordOf(p);long t=now(p);
        a.combat=t+140;
        if(a.current()==null||t<a.nextGain)return;
        a.nextGain=t+10;
        int earned=Mastery.earned(a.xp()),old=rank(a.xp()),before=a.charge;
        a.gain(income(a.current(),amount,a.xp(),affinity(citizen(p).hero.paths,a.current().role()),a.trained(FLOW)));
        Marches.ledger(p.server).setDirty();
        if(earned<Mastery.earned(a.xp()))
            p.displayClientMessage(Component.literal(specialtyNotice(a)).withColor(0xffce7b),true);
        else if(rank(a.xp())!=old||before<100&&a.charge==100)
            p.displayClientMessage(Component.literal(a.current().name()+"  ◆  "+rank(a.xp())+"   "+a.current().role().resource()+" "+a.charge+"/100").withColor(0xe5c889),true);
    }
    private static String specialtyNotice(Careers.Record a){
        return a.current().name()+"  ·  +1 очко специализации";
    }
    static void buff(LivingEntity e,net.minecraft.core.Holder<MobEffect> fx,int duration,int amp){
        e.addEffect(new MobEffectInstance(fx,duration,amp,false,true));
    }
    static boolean use(ServerPlayer p,boolean ult){
        var a=recordOf(p);var s=a.current();long t=now(p);
        if(s==null)return fail(p,"Выберите путь героя в меню U");
        var role=s.role();var tempo=Duel.state(p);
        if(t<a.ready||ult&&t<a.ultimate)return fail(p,"Восстановление  "+((Math.max(a.ready,ult?a.ultimate:0)-t+19)/20)+" с");
        if(ult&&a.charge<100)return fail(p,role.resource()+"  "+a.charge+" / 100");
        if(t<tempo.ready||!tempo.spend(t,ult?(a.trained(RESERVE)?20:25):(a.trained(COST)?12:15)))return fail(p,"Нужно восстановить стойку и выносливость");
        boolean hurt=p.getHealth()<p.getMaxHealth();
        int rank=rank(a.xp()),duration=(ult?200:100)+(a.trained(LONG)?40:0);
        a.ready=t+120-(rank-1)*10-(a.trained(READY)?10:0);tempo.ready=t+8;
        if(ult){a.charge=a.trained(RETURN)?12:0;a.ultimate=t+(a.trained(CYCLE)?520:600);}
        Marches.ledger(p.server).setDirty();
        String id=role.key();
        float power=(4+rank+Math.min(5,citizen(p).hero.level/10))*(ult?2.2f:1);
        double range=(a.trained(REACH)?2:0)+switch(id){
            case "hunter","bow"->24;
            case "scout"->20;
            case "frost","sage"->12;
            default->ult?8:5;
        };
        var allies=new ArrayList<ServerPlayer>();allies.add(p);
        for(var q:p.serverLevel().players())if(q!=p&&q.isAlive()&&!q.isSpectator()&&p.isAlliedTo(q)
                &&p.distanceToSqr(q)<=(a.trained(TEAM)?196:100)&&p.hasLineOfSight(q))allies.add(q);
        var mobs=p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(range),
            m->hostile(p,m)&&p.distanceToSqr(m)<=range*range&&p.hasLineOfSight(m));
        mobs.sort(Comparator.comparingDouble(m->p.distanceToSqr(m)));
        int count=0;
        for(var m:mobs){
            double aim=p.getLookAngle().dot(m.getEyePosition().subtract(p.getEyePosition()).normalize());
            if(aim<switch(id){case "bow"->ult?.65:.92;case "hunter"->.92;case "knight","frost","knife"->.35;default->-1;})continue;
            if(++count>(id.equals("hunter")||id.equals("knife")?1:(ult?10:5)+(a.trained(COUNT)?2:0)))break;
            float hit=power*(a.trained(HIT)?1.12f:1);
            boolean control=!Duel.guardian(m);
            switch(id){
                case "blade","monk","guard"->{
                    if(control)m.knockback(id.equals("monk")?1.6:.7,p.getX()-m.getX(),p.getZ()-m.getZ());
                    if(id.equals("guard"))hit*=.4f;
                }
                case "hunter","scout"->{buff(m,MobEffects.GLOWING,duration,0);hit*=id.equals("hunter")?1.65f:0;}
                case "knife"->hit*=m.getHealth()<m.getMaxHealth()*(ult?.7:.4)?2.5f:1.35f;
                case "shade"->{if(control){m.setTarget(null);buff(m,MobEffects.BLINDNESS,duration,0);}hit*=.5f;}
                case "flame"->{if(control)m.igniteForSeconds((ult?8:4)+(a.trained(FIRE)?3:0));}
                case "sage"->{if(control)buff(m,MobEffects.WEAKNESS,duration,1);}
                case "frost","rune","wild","smith"->{if(control)buff(m,MobEffects.MOVEMENT_SLOWDOWN,duration/2,id.equals("wild")?5:2);}
                case "chief","song","healer"->hit=0;
                case "bow","knight"->{}
                default->throw new IllegalStateException(id);
            }
            if(ult&&control)switch(id){
                case "hunter"->buff(m,MobEffects.MOVEMENT_SLOWDOWN,160,2);
                case "wild"->buff(m,MobEffects.WEAKNESS,160,1);
                case "frost"->buff(m,MobEffects.MOVEMENT_SLOWDOWN,100,6);
            }
            if(hit>0){
                tempo.casting=true;
                try{m.hurt(p.damageSources().playerAttack(p),hit);}
                finally{tempo.casting=false;}
            }
            p.serverLevel().sendParticles(ParticleTypes.ENCHANTED_HIT,m.getX(),m.getY()+1,m.getZ(),10,.35,.4,.35,.03);
        }
        for(var q:allies){
            int level=ult?1:0;
            if(a.trained(CLEANSE))q.removeEffect(MobEffects.POISON);
            if(a.trained(SHELTER))buff(q,MobEffects.ABSORPTION,80,0);
            if(a.trained(RALLY)){var d=Duel.state(q);d.energy=Math.min(100,d.energy+5);}
            if(p==q&&a.trained(HASTE))buff(p,MobEffects.MOVEMENT_SPEED,80,0);
            float heal=power*(a.trained(HEALING)?1.2f:1);
            if(ult)switch(id){
                case "blade"->{if(p==q)buff(q,MobEffects.DAMAGE_BOOST,160,1);}
                case "guard"->buff(q,MobEffects.ABSORPTION,200,1);
                case "knight"->buff(q,MobEffects.DAMAGE_RESISTANCE,200,0);
                case "chief"->{var d=Duel.state(q);d.energy=Math.min(100,d.energy+35);}
                case "shade"->{if(p==q)buff(q,MobEffects.MOVEMENT_SPEED,160,2);}
                case "scout"->buff(q,MobEffects.SLOW_FALLING,300,0);
                case "rune","smith"->buff(q,MobEffects.FIRE_RESISTANCE,id.equals("rune")?400:600,0);
                case "flame"->{if(p==q)buff(q,MobEffects.FIRE_RESISTANCE,240,0);}
                case "sage"->{q.removeEffect(MobEffects.BLINDNESS);q.removeEffect(MobEffects.WEAKNESS);}
                case "healer"->buff(q,MobEffects.REGENERATION,160,1);
                case "song"->buff(q,MobEffects.DAMAGE_BOOST,200,0);
                case "monk"->{if(p==q)tempo.energy=Math.min(100,tempo.energy+60);}
            }
            if(q!=p&&Set.of("guard","rune","chief","knight","scout","sage","healer","song","wild","smith").contains(id))
                for(var enemy:mobs)if(Duel.guardian(enemy))Keeper.support(p,enemy,q);
            switch(id){
                case "guard","rune"->buff(q,MobEffects.DAMAGE_RESISTANCE,duration,level);
                case "chief"->{buff(q,MobEffects.DAMAGE_BOOST,duration,level);buff(q,MobEffects.MOVEMENT_SPEED,duration,level);}
                case "knight"->buff(q,MobEffects.ABSORPTION,duration,level);
                case "scout"->buff(q,MobEffects.MOVEMENT_SPEED,duration,level+1);
                case "sage"->q.removeEffect(MobEffects.POISON);
                case "healer"->{q.heal(heal);q.removeEffect(MobEffects.WITHER);}
                case "song"->{q.heal(heal*.45f);var d=Duel.state(q);d.energy=Math.min(100,d.energy+(ult?55:25)+(a.trained(RESTORE)?10:0));}
                case "wild"->buff(q,MobEffects.REGENERATION,duration,level);
                case "smith"->buff(q,MobEffects.DIG_SPEED,duration,level);
            }
        }
        if(id.equals("shade"))buff(p,MobEffects.INVISIBILITY,duration,0);
        if(id.equals("monk"))buff(p,MobEffects.MOVEMENT_SPEED,duration,1);
        switch(s.gift()){
            case STRIKE->a.empowered=t+120;
            case VIGOR->tempo.energy=Math.min(100,tempo.energy+(a.trained(VIGOR)?22:15));
            case WIND->buff(p,MobEffects.MOVEMENT_SPEED,a.trained(WIND)?180:100,1);
            case WARD->buff(p,MobEffects.ABSORPTION,160,a.trained(WARD)?1:0);
            case HEAL->allies.forEach(q->q.heal(a.trained(HEAL)?4:2));
            case MARK,BURN,ROOT->{
                int radius=s.gift()==Gift.MARK?(a.trained(MARK)?28:20):5;
                for(var m:p.serverLevel().getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(radius),
                    m->hostile(p,m)&&p.hasLineOfSight(m)&&p.distanceToSqr(m)<=radius*radius)){
                    if(s.gift()==Gift.MARK)buff(m,MobEffects.GLOWING,120,0);
                    else if(!Duel.guardian(m)){
                        if(s.gift()==Gift.BURN)m.igniteForSeconds(a.trained(BURN)?7:4);
                        else buff(m,MobEffects.MOVEMENT_SLOWDOWN,a.trained(ROOT)?140:80,2);
                    }
                }
            }
        }
        if(!ult&&Set.of("song","healer","chief","scout").contains(id))gain(p,12);
        Echoes.signal(p,a,Inscriptions.cast(ult,allies.size()>1,!mobs.isEmpty(),p.isShiftKeyDown(),hurt));
        Steel.cue(p,1,ult?10:9);
        p.serverLevel().sendParticles(ult?ParticleTypes.TOTEM_OF_UNDYING:ParticleTypes.ENCHANT,p.getX(),p.getY()+1,p.getZ(),ult?55:20,.6,.7,.6,.25);
        p.serverLevel().playSound(null,p.blockPosition(),ult?SoundEvents.TOTEM_USE:SoundEvents.ENCHANTMENT_TABLE_USE,SoundSource.PLAYERS,.55f,1);
        p.displayClientMessage(Component.literal((ult?role.ultimate():role.skill())+"   ◆   "+role.resource()+" "+a.charge+"/100").withColor(0xf6cf86),true);
        return true;
    }
}
