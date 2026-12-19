package ru.middleearth.marches.steel;

import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.effect.*;
import net.minecraft.sounds.*;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Post-damage feedback only. Does not intercept rolls, damage or cooldowns. */
public final class Steel {
    private Steel(){}
    /** The host owns player history, guardian classifications and combat styles. */
    public interface Host {
        boolean casting(ServerPlayer player);
        boolean guardian(Mob mob);
        void hit(ServerPlayer player,Style style,int count,boolean counter,Mob target);
        int school(LivingEntity actor);
        boolean animated(LivingEntity actor);
    }
    static Host host;
    public enum Style { NONE, FIST, BLADE, HEAVY, REACH, GUARD }
    public static Style style(LivingEntity actor){
        var stack=actor.getMainHandItem();
        if(stack.isEmpty())return Style.FIST;
        var path=BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        if(path.startsWith("pike_")||path.startsWith("spear_")||path.startsWith("halberd_")
                ||stack.getItem() instanceof TridentItem)return Style.REACH;
        if(stack.getItem() instanceof AxeItem||stack.is(Items.MACE)||path.startsWith("battleaxe_")
                ||path.startsWith("warhammer_")||path.startsWith("hammer_"))return Style.HEAVY;
        if(stack.getItem() instanceof SwordItem||stack.is(net.minecraft.tags.ItemTags.SWORDS)
                ||path.startsWith("scimitar_")||path.startsWith("dagger_"))
            return actor.getOffhandItem().getUseAnimation()==UseAnim.BLOCK?Style.GUARD:Style.BLADE;
        return Style.NONE;
    }
    record Cue(int actor,int step,int kind) implements CustomPacketPayload {
        static final Type<Cue> TYPE=new Type<>(ResourceLocation.parse("marches:steel_motion"));
        static final StreamCodec<RegistryFriendlyByteBuf,Cue> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Cue::actor,ByteBufCodecs.VAR_INT,Cue::step,ByteBufCodecs.VAR_INT,Cue::kind,Cue::new);
        public Type<Cue> type(){return TYPE;}
    }
    private record Beat(int start,int step,int kind){}
    private static final Map<LivingEntity,Beat> beats=Collections.synchronizedMap(new WeakHashMap<>());
    public static void network(RegisterPayloadHandlersEvent e){
        e.registrar("2").playToClient(Cue.TYPE,Cue.CODEC,(cue,ctx)->ctx.enqueueWork(()->{
            if(ctx.player().level().getEntity(cue.actor) instanceof LivingEntity actor)
                beats.put(actor,new Beat(actor.tickCount,cue.step,cue.kind));
        }));
    }
    public static int pose(LivingEntity actor,int kind){
        var beat=beats.get(actor);
        if(beat==null||beat.kind!=kind||actor.tickCount-beat.start>=9)return 0;
        return kind==0?beat.step:9-(actor.tickCount-beat.start);
    }
    public static void cue(LivingEntity actor,int step,int kind){
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(actor,new Cue(actor.getId(),step,kind));
    }
    private record Opening(UUID enemy,long end){}
    private static final Map<ServerPlayer,Opening> openings=new WeakHashMap<>();
    private static final Map<ServerPlayer,Long> guardUntil=new WeakHashMap<>();
    public static void open(ServerPlayer p,Mob m,long end){openings.put(p,new Opening(m.getUUID(),end));}
    public static boolean counter(ServerPlayer p,Mob m){
        var w=openings.get(p);
        return w!=null&&w.end>=p.level().getGameTime()&&w.enemy.equals(m.getUUID());
    }
    private static boolean ordinary(Mob m){
        return m.isAlive()&&m instanceof Enemy&&m.getMaxHealth()<=80&&!m.getTags().contains("marches_actor");
    }
    private static void block(LivingShieldBlockEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!e.getBlocked()||!e.getOriginalBlock()
            ||!(e.getBlockedDamage()>0)||!p.isBlocking()||!(e.getDamageSource().getDirectEntity() instanceof Mob foe)
            ||!ordinary(foe))return;
        long now=p.level().getGameTime();
        int age=p.getTicksUsingItem();
        boolean timely=age>=5&&age<=12&&now>=guardUntil.getOrDefault(p,0L);
        cue(p,1,timely?2:1);
        if(!timely)return;
        guardUntil.put(p,now+24);
        openings.put(p,new Opening(foe.getUUID(),now+30));
        e.setShieldDamage(e.shieldDamage()*.5f);
        repel(p,foe,.38,12);
        p.serverLevel().playSound(null,p.blockPosition(),SoundEvents.ANVIL_LAND,SoundSource.PLAYERS,.21f,1.7f);
    }
    private static void repel(ServerPlayer p,Mob foe,double force,int slow){
        if(force>0)foe.knockback(force,p.getX()-foe.getX(),p.getZ()-foe.getZ());
        if(slow>0)foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,slow,0,false,false));
        cue(foe,1,3);
    }
    private record Stroke(ServerLevel level,Vec3 origin,Vec3 side,long tick,int weight){}
    private record Rhythm(UUID target,long tick,int sequence,Style style){}
    private static final List<Stroke> active=new ArrayList<>();
    private static final Map<ServerPlayer,Rhythm> rhythm=new WeakHashMap<>();
    public static void install(Host callbacks){
        if(host!=null)throw new IllegalStateException("Steel already installed");
        host=Objects.requireNonNull(callbacks);
        NeoForge.EVENT_BUS.addListener(Steel::hit);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,Steel::block);
        NeoForge.EVENT_BUS.addListener(Steel::animate);
        NeoForge.EVENT_BUS.addListener(Steel::reset);
    }
    private static void reset(ServerStoppedEvent e){active.clear();rhythm.clear();openings.clear();guardUntil.clear();}
    public static int sequence(ServerPlayer p){
        var last=rhythm.get(p);
        return last==null||p.level().getGameTime()-last.tick>32?0:last.sequence;
    }
    private static void hit(LivingDamageEvent.Post event){
        var src=event.getSource();
        if(!(event.getNewDamage()>0)||!src.is(DamageTypes.PLAYER_ATTACK)
                ||!(src.getDirectEntity() instanceof ServerPlayer p)||p.isSpectator()||host.casting(p)
                ||!(event.getEntity() instanceof Mob mob)||mob.getTags().contains("marches_actor")
                ||!(mob instanceof Enemy||mob.getTarget()==p||host.guardian(mob)))return;
        var l=p.serverLevel();
        long now=l.getGameTime();
        var last=rhythm.get(p);
        if(last!=null&&now-last.tick<4)return; // one trace per swing, including sweeping hits
        var style=style(p);
        if(style==Style.NONE)return;
        int count=last!=null&&last.style==style&&last.target.equals(mob.getUUID())&&now-last.tick<=32?last.sequence%3+1:1;
        rhythm.put(p,new Rhythm(mob.getUUID(),now,count,style));
        cue(p,count,0);
        var window=openings.remove(p);
        boolean counter=window!=null&&window.end>=now&&window.enemy.equals(mob.getUUID());
        host.hit(p,style,count,counter,mob);
        if(ordinary(mob)){
            if(counter)repel(p,mob,style==Style.GUARD?.58:.35,18);
            else switch(style){
                case HEAVY -> {if(count==3||event.getNewDamage()>=7)repel(p,mob,.36,10);}
                case REACH -> {if(p.distanceToSqr(mob)>=4)repel(p,mob,.29,0);}
                case FIST -> {if(count==3)repel(p,mob,.22,6);}
                case BLADE -> {if(count==3)repel(p,mob,.12,16);}
                case GUARD -> {if(count==3)repel(p,mob,.24,8);}
                default -> {}
            }
        }
        if(counter)l.sendParticles(ParticleTypes.ENCHANTED_HIT,mob.getX(),mob.getEyeY(),mob.getZ(),8,.22,.25,.22,.06);
        var delta=mob.position().subtract(p.position()).multiply(1,0,1).normalize();
        var side=new Vec3(-delta.z,0,delta.x).scale(count==2?-1:1);
        var origin=mob.position().add(0,Math.min(1.55,mob.getBbHeight()*.6),0).subtract(delta.scale(mob.getBbWidth()*.45));
        int weight=event.getNewDamage()>=7?3:count;
        if(active.size()<64)active.add(new Stroke(l,origin,side,now,weight));
    }
    private static void animate(ServerTickEvent.Post e){
        active.removeIf(s->{
            if(s.level.getServer()!=e.getServer())return false;
            long age=s.level.getGameTime()-s.tick;
            if(age<0||age>=4)return true;
            double t=age/3.-.5;
            var point=s.origin.add(s.side.scale(t*(.5+s.weight*.22))).add(0,-t*(s.weight==3?.94:.44),0);
            s.level.sendParticles(ParticleTypes.CRIT,point.x,point.y,point.z,1,.015,.01,.015,.012);
            if(age==2&&s.weight==3)
                s.level.sendParticles(ParticleTypes.SWEEP_ATTACK,point.x,point.y,point.z,1,0,0,0,0);
            return age==3;
        });
    }
}
