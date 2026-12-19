package ru.middleearth.marches;

import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.UseAnim;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import ru.middleearth.marches.steel.Steel;

public final class Duel {
    private Duel(){}
    private static final Map<ServerPlayer,Tempo> actors=new WeakHashMap<>();
    private static final Map<LivingEntity,Integer> display=Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ServerPlayer,Integer> sent=new WeakHashMap<>();
    static Tempo state(ServerPlayer p){return actors.computeIfAbsent(p,k->new Tempo());}
    record Input(int direction) implements CustomPacketPayload{
        static final Type<Input> TYPE=new Type<>(ResourceLocation.parse("marches:duel_input"));
        static final StreamCodec<RegistryFriendlyByteBuf,Input> CODEC=StreamCodec.composite(ByteBufCodecs.VAR_INT,Input::direction,Input::new);
        public Type<Input> type(){return TYPE;}
    }
    record Meter(int id,int data) implements CustomPacketPayload{
        static final Type<Meter> TYPE=new Type<>(ResourceLocation.parse("marches:duel_meter"));
        static final StreamCodec<RegistryFriendlyByteBuf,Meter> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Meter::id,ByteBufCodecs.VAR_INT,Meter::data,Meter::new);
        public Type<Meter> type(){return TYPE;}
    }
    static void network(RegisterPayloadHandlersEvent e){
        var r=e.registrar("2");
        r.playToServer(Input.TYPE,Input.CODEC,(msg,c)->c.enqueueWork(()->{
            if(c.player() instanceof ServerPlayer p)action(p,msg.direction);
        }));
        r.playToClient(Meter.TYPE,Meter.CODEC,(msg,c)->c.enqueueWork(()->{
            if(c.player().level().getEntity(msg.id) instanceof LivingEntity m)display.put(m,msg.data);
        }));
    }
    static void install(){
        Arms.install();
        Vocations.install();
        NeoForge.EVENT_BUS.addListener(Duel::tick);
        NeoForge.EVENT_BUS.addListener(Duel::incoming);
        NeoForge.EVENT_BUS.addListener(Duel::shield);
        NeoForge.EVENT_BUS.addListener(Duel::loose);
    }
    public static boolean casting(ServerPlayer p){return state(p).casting;}
    static int meter(LivingEntity e){return display.getOrDefault(e,100);}
    public static int school(LivingEntity e){
        if(e instanceof MordorHost m)return m.is(AshWildlife.EAST)?5:m.is(AshWildlife.MORGUL)?8:4;
        return (meter(e)>>9)&15;
    }
    private static void tick(ServerTickEvent.Post event){
        for(var p:event.getServer().getPlayerList().getPlayers()){
            if(p.isSpectator()||!p.isAlive())continue;
            long t=p.level().getGameTime();var s=state(p);
            s.tick(t,p.isBlocking(),p.isSprinting());
            if(t%2!=0)continue;
            var c=Marches.ledger(p.server).realm.citizen(p.getStringUUID());
            int data=s.energy|(s.broken>t?128:0)|(s.ready>t?256:0)|(Tempo.culture(c.oath,c.race)<<9);
            var a=c.hero.career;
            if(a.current()!=null){
                data|=(a.charge+1)<<13;
                if(t<a.ready)data|=1<<20;
                if(t<a.ultimate)data|=1<<21;
            }
            if(sent.getOrDefault(p,-1)!=data||t%80==0){
                sent.put(p,data);PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Meter(p.getId(),data));
            }
        }
    }
    private static boolean armed(ServerPlayer p){
        return switch(Steel.style(p)){case BLADE,GUARD,HEAVY,REACH->true;default->false;};
    }
    static boolean action(ServerPlayer p,int direction){
        if(!p.isAlive()||p.isSpectator()||p.isSleeping()||p.isPassenger()||p.isUsingItem()
                ||p.containerMenu!=p.inventoryMenu||p.isFallFlying()||p.isSwimming())return false;
        var s=state(p);long t=p.level().getGameTime();
        if(direction==5||direction==6)return Vocations.use(p,direction==6);
        if(direction==4)return Arms.prime(p);
        if(direction==0){
            if(!armed(p)||p.getAttackStrengthScale(0)<.8f||!s.begin(t,0))return false;
            Steel.cue(p,1,4);return true;
        }
        if(!p.onGround()||p.isInWater()||direction<1||direction>3)return false;
        var v=Vec3.directionFromRotation(0,p.getYRot()).yRot(direction==1?(float)Math.PI/2:direction==2?-(float)Math.PI/2:(float)Math.PI);
        var box=p.getBoundingBox().expandTowards(v.scale(1.2));
        if(!p.level().getWorldBorder().isWithinBounds(box)||!p.level().noCollision(p,box)
            ||p.level().noCollision(p,p.getBoundingBox().move(v.scale(1.2)).move(0,-.6,0))||!s.begin(t,direction))return false;
        p.setDeltaMovement(v.scale(.53));p.hurtMarked=true;
        Steel.cue(p,direction,4+direction);
        return true;
    }
    private static boolean front(ServerPlayer p,Entity source){
        return p.getLookAngle().multiply(1,0,1).normalize().dot(source.position().subtract(p.position()).multiply(1,0,1).normalize())>.35;
    }
    private static boolean enemy(Mob m){
        return (m instanceof Enemy||Keeper.slot(m)>=0)&&!m.getTags().contains("marches_actor");
    }
    private static void incoming(LivingIncomingDamageEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&e.getSource().getDirectEntity() instanceof Mob m&&enemy(m)){
            var s=state(p);long t=p.level().getGameTime();
            if(Arms.broken(m)&&Keeper.slot(m)<0){e.setCanceled(true);return;}
            if(s.form!='A'&&s.dodge>t){e.setCanceled(true);return;}
            if(s.form=='P'&&s.parry>t&&armed(p)&&!p.isUsingItem()&&front(p,m)){
                s.parry=0;Steel.open(p,m,t+24);e.setCanceled(true);
                Steel.cue(p,1,2);clash(p);
            }
        }else if(e.getEntity() instanceof Mob m&&enemy(m)&&e.getSource().getDirectEntity() instanceof ServerPlayer p){
            var s=state(p);long t=p.level().getGameTime();
            if(t<s.broken||t<s.parry||t<s.dodge){e.setCanceled(true);return;}
            if(s.energy<10)e.setAmount(e.getAmount()*.72f);
        }
    }
    public static boolean guardian(Mob mob){return Keeper.slot(mob)>=0;}
    static String hint(Resonance.Cast c){
        return switch(Tempo.form(c.id())){case 'H'->"Точный блок";case 'P'->"Парирование";default->"Покиньте зону";};
    }
    static void impact(ServerPlayer p,Mob boss,Resonance.Cast cast,int phase){
        int slot=Keeper.slot(boss);
        if(slot<0||cast.id()/3!=slot)return;
        var s=state(p);
        s.form=Tempo.form(cast.id());s.pressure=Tempo.pressure(cast.id(),phase);
        try{
            if(p.hurt(p.damageSources().mobAttack(boss),EncounterBalance.of(slot).damage(cast.art().strength(),phase)*(Arms.broken(boss)?.8f:1f)))
                Echo.impact(p,cast,false);
        }finally{s.form='P';s.pressure=0;}
    }
    static void clash(ServerPlayer p){
        p.serverLevel().sendParticles(ParticleTypes.CRIT,p.getX(),p.getEyeY()-.25,p.getZ(),8,.26,.18,.26,.09);
        p.playSound(SoundEvents.SHIELD_BLOCK,.7f,1.55f);
    }
    private static void breakGuard(ServerPlayer p){
        p.stopUsingItem();p.getCooldowns().addCooldown(net.minecraft.world.item.Items.SHIELD,36);
        Steel.cue(p,1,3);p.playSound(SoundEvents.SHIELD_BREAK,.6f,.78f);
    }
    private static void shield(LivingShieldBlockEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!e.getBlocked()||!e.getOriginalBlock()
                ||!(e.getDamageSource().getDirectEntity() instanceof Mob m)||!enemy(m))return;
        var s=state(p);long t=p.level().getGameTime();
        boolean exact=p.getTicksUsingItem()>=5&&p.getTicksUsingItem()<=12;
        if(s.form=='A'){e.setBlocked(false);e.setBlockedDamage(0);return;}
        int cost=s.pressure>0?(exact?Math.max(6,s.pressure/2):s.pressure):exact?6:Math.min(55,8+(int)e.getBlockedDamage()*2);
        if(!s.defend(t,cost)){
            e.setBlocked(false);e.setBlockedDamage(0);breakGuard(p);
        }else if(s.pressure>0){
            if(s.form=='H'&&!exact)e.setBlockedDamage(e.getBlockedDamage()*.5f);
            if(exact){Steel.open(p,m,t+34);clash(p);}
            Steel.cue(p,1,exact?2:1);
        }
    }
    public static void hit(ServerPlayer p,Steel.Style style,int count,boolean counter,Mob m){
        var s=state(p);long t=p.level().getGameTime();
        int cost=switch(style){case HEAVY->16;case BLADE->9;case GUARD->10;case REACH->11;default->6;};
        s.energy=Math.max(0,s.energy-cost);s.recover=t+19;
        if(counter)s.energy=Math.min(100,s.energy+14+(Vocations.recordOf(p).trained(Mastery.Perk.PARRY)?6:0));
        if(Keeper.slot(m)>=0&&(counter||count==3))Steel.cue(m,1,3);
    }
    private static void loose(ArrowLooseEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getCharge()<3||!e.hasAmmo()||p.isCreative())return;
        var s=state(p);long t=p.level().getGameTime();
        if(!s.spend(t,6+Math.min(20,e.getCharge())/3)){e.setCanceled(true);return;}
        Steel.cue(p,1,8);
    }
}