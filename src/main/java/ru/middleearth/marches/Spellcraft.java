package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

final class Spellcraft {
    enum Spell {
        STAR("star","Звёздный луч",11,55), MEND("mend","Исцеление",10,160), VEIL("veil","Покров света",12,240);
        final String id,label;
        final int dc,cooldown;
        Spell(String id,String label,int dc,int cooldown){this.id=id;this.label=label;this.dc=dc;this.cooldown=cooldown;}
    }
    record Cast(int spell,int face,int bonus) implements CustomPacketPayload {
        static final Type<Cast> TYPE=new Type<>(ResourceLocation.parse("marches:cast"));
        static final StreamCodec<RegistryFriendlyByteBuf,Cast> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Cast::spell,ByteBufCodecs.VAR_INT,Cast::face,ByteBufCodecs.VAR_INT,Cast::bonus,Cast::new);
        public Type<Cast> type(){return TYPE;}
    }
    static void network(RegisterPayloadHandlersEvent event){
        event.registrar("1").playToClient(Cast.TYPE,Cast.CODEC,(packet,ctx)->ctx.enqueueWork(()->FateScreen.receive(packet)));
    }
    private record Pending(Spell spell,Check check,int due,Level level,LivingEntity target){}
    private static final Map<ServerPlayer,Pending> pending=new WeakHashMap<>();
    static void register(){
        for(Spell spell:Spell.values())Marches.ITEMS.register(spell.id,()->new Item(new Item.Properties().stacksTo(1)){
            @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
                if(player instanceof ServerPlayer p)cast(p,spell,this);
                return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
            }
        });
    }
    static void cast(ServerPlayer p,Spell spell,Item item){
        if(pending.containsKey(p)||p.isSpectator()||p.getCooldowns().isOnCooldown(item))return;
        LivingEntity target=p;
        if(spell==Spell.STAR){
            var eye=p.getEyePosition();var ray=p.getLookAngle().scale(24);
            var hit=ProjectileUtil.getEntityHitResult(p,eye,eye.add(ray),p.getBoundingBox().expandTowards(ray).inflate(1),
                e->e instanceof LivingEntity mob && mob instanceof Enemy && mob.isAlive() && !p.isAlliedTo(mob) && p.hasLineOfSight(mob),576);
            if(hit==null){p.displayClientMessage(net.minecraft.network.chat.Component.literal("Наведите луч на враждебное существо"),true);return;}
            target=(LivingEntity)hit.getEntity();
        }
        var roll=Check.roll(p.serverLevel().getRandom()::nextLong,2+Math.min(4,p.experienceLevel/10),spell.dc);
        pending.put(p,new Pending(spell,roll,p.server.getTickCount()+12,p.level(),target));
        p.getCooldowns().addCooldown(item,spell.cooldown);
        PacketDistributor.sendToPlayer(p,new Cast(spell.ordinal(),roll.face(),roll.bonus()));
    }
    static void tick(ServerTickEvent.Post e){
        var it=pending.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();var p=entry.getKey();var a=entry.getValue();
            if(p.server!=e.getServer()||p.isRemoved()||!p.isAlive()||p.level()!=a.level){it.remove();continue;}
            if(p.server.getTickCount()<a.due)continue;
            it.remove();
            if(!a.check.passed())continue;
            boolean crit=a.check.face()==20;
            var t=a.target;
            if(!t.isAlive()||p.level()!=t.level()||p.distanceToSqr(t)>625||(p!=t&&!p.hasLineOfSight(t)))continue;
            switch(a.spell){
                case MEND -> p.heal(crit?10:5);
                case VEIL -> p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,crit?200:120,crit?1:0));
                case STAR -> {
                    var from=p.getEyePosition();var delta=t.getBoundingBox().getCenter().subtract(from);
                    for(int i=1;i<=24;i++){
                        var v=from.add(delta.scale(i/24.0));
                        p.serverLevel().sendParticles(ParticleTypes.END_ROD,v.x,v.y,v.z,1,.03,.03,.03,0);
                    }
                    t.hurt(p.damageSources().indirectMagic(p,p),crit?12:6);
                }
            }
            p.serverLevel().sendParticles(ParticleTypes.ENCHANTED_HIT,t.getX(),t.getY()+1,t.getZ(),20,.4,.5,.4,.05);
        }
    }
}
