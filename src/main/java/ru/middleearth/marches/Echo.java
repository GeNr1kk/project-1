package ru.middleearth.marches;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.decoration.ArmorStand;
import java.util.*;
import static net.minecraft.world.effect.MobEffects.*;
import static ru.middleearth.marches.Resonance.*;
import static ru.middleearth.marches.Bell.SITE;

final class Echo {
    private static ArmorStand projection;
    private static UUID student;
    private static int figure,beat,number,hits;
    private static Cast cast;
    static void discardSaved(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent event){
        if(event.loadedFromDisk()&&event.getEntity() instanceof ArmorStand a&&MARKS.contains(a.getUUID()))event.setCanceled(true);
    }
    static void clear(){
        if(projection!=null)projection.discard();
        projection=null;student=null;cast=null;
    }
    static void begin(ServerPlayer p,int i){
        var r=Marches.ledger(p.server).realm;
        Realm.require(Keeper.inside(p)&&r.citizen(p.getStringUUID()).bell.paid&&r.bell.state==Bell.State.SILENT,"Завершите историю и вернитесь в зал.");
        Realm.require(projection==null,"Дождитесь окончания отголоска.");
        var l=p.serverLevel();
        var a=new ArmorStand(l,SITE.x()+.5,SITE.y()+3,SITE.z()-2.5);
        var info=a.saveWithoutId(new net.minecraft.nbt.CompoundTag());
        info.putBoolean("Marker",false);info.putBoolean("Invisible",false);info.putBoolean("NoGravity",true);
        info.putInt("DisabledSlots",0x3f3f3f);
        a.load(info);a.setInvulnerable(true);a.setUUID(MARKS.get(i));
        Realm.require(l.addFreshEntity(a),"Образ ещё не готов.");
        projection=a;figure=i;student=p.getUUID();number=0;hits=0;beat=0;cast=null;
        p.closeContainer();
    }
    static void tick(ServerLevel l){
        if(projection==null)return;
        var p=l.getServer().getPlayerList().getPlayer(student);
        if(p==null||!p.isAlive()||!Keeper.inside(p)||projection.isRemoved()||p.isSpectator()){clear();return;}
        if(++beat==3){
            cast=Cast.aim(figure*3+number,projection.getX(),projection.getZ(),p.getX(),p.getZ());
            SpiritMotion.begin(projection,cast.id(),35);
            projection.setYRot((float)-Math.toDegrees(cast.angle()));projection.setYBodyRot(projection.getYRot());
        }
        if(beat>=3&&beat<=10)warn(l,cast,List.of(p),beat==10);
        if(beat==10){
            boolean hit=cast.hit(p.getX(),p.getZ());
            if(hit){hits++;impact(p,cast,true);}
            p.sendSystemMessage(Component.literal(cast.art().name()+(hit?" · касание":" · уклонение")));
        }
        if(beat>=13){
            beat=0;
            if(++number==3){
                p.sendSystemMessage(Component.literal("Отголосок затих. Уклонений "+(3-hits)+" / 3."));
                clear();
            }
        }
    }
    static void warn(ServerLevel l,Cast c,List<ServerPlayer> group,boolean last){
        warn(l,c,group,last,SITE);
    }
    static void warn(ServerLevel l,Cast c,List<ServerPlayer> group,boolean last,Bell.Site site){
        for(var p:group)p.displayClientMessage(Component.literal(c.art().name()+"   ·   "+(projection!=null&&p.getUUID().equals(student)?"Покиньте зону":Duel.hint(c))),true);
        for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++){
            if(Math.abs(x)+Math.abs(z)>21)continue;
            double px=site.x()+x+.5,pz=site.z()+z+.5;
            if(!c.hit(px,pz))continue;
            if(!last&&(x+z)%2!=0)continue;
            var spark=last?ParticleTypes.FLAME:switch(c.id()/3){
                case 1,7->ParticleTypes.WITCH;
                case 4,9->ParticleTypes.FLAME;
                case 2,8->ParticleTypes.END_ROD;
                default->ParticleTypes.SOUL_FIRE_FLAME;
            };
            l.sendParticles(spark,px,site.y()+3.18,pz,1,.12,last?.6:.06,.12,.008);
        }
        if(last)l.playSound(null,new net.minecraft.core.BlockPos(site.x(),site.y()+3,site.z()),net.minecraft.sounds.SoundEvents.BELL_BLOCK,
            net.minecraft.sounds.SoundSource.HOSTILE,2,.55f+c.id()%3*.22f);
    }
    static void impact(ServerPlayer p,Cast c,boolean training){
        var type=c.art().after();
        int duration=training?22:48;
        switch(type){
            case PUSH,DRAW->{
                var v=p.position().subtract(c.cx(),p.getY(),c.cz()).normalize().scale(type==After.PUSH?.78:-.68);
                p.push(v.x,.16,v.z);p.hurtMarked=true;
            }
            case BURN->{if(!training)p.igniteForSeconds(2);else p.addEffect(new MobEffectInstance(GLOWING,duration));}
            default->{
                var effect=switch(type){
                    case CHILL,SINK->MOVEMENT_SLOWDOWN;
                    case BLIND->BLINDNESS;
                    case DRAIN->HUNGER;
                    case FRAIL->WEAKNESS;
                    case VENOM->training?CONFUSION:POISON;
                    default->DIG_SLOWDOWN;
                };
                p.addEffect(new MobEffectInstance(effect,duration,type==After.SINK?4:1));
            }
        }
    }
}
