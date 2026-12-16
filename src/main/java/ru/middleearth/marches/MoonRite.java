package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.Items;
import static ru.middleearth.marches.Realm.*;

final class MoonRite {
    static final UUID ID=UUID.nameUUIDFromBytes("marches:night_weaver".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    static final BlockPos CENTER=new BlockPos(78399,74,-12846);
    static final BlockPos[] STONES={CENTER.west(5),CENTER.east(5).below(2),CENTER.south(6).below(2)};

    private static final ServerBossEvent bar=new ServerBossEvent(Component.literal("Ночная пряха"),BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.NOTCHED_10);
    private static int turn,beat;
    private static Resonance.Cast cast;
    static boolean nearby(ServerPlayer p){
        return StaticMap.middleEarth(p.level())&&p.blockPosition().distSqr(CENTER)<18*18;
    }
    static void offer(ServerPlayer p,int expected,Bell.Moon moon){
        int stage=moon.stage;
        var l=p.serverLevel();
        require(stage==expected&&stage<3&&!moon.fallen,"Знак уже принят.");
        Keeper.at(p,STONES[stage]);
        require(l.isNight()&&l.canSeeSky(p.blockPosition().above()),"Нужна ночь под открытым небом.");
        require(MarketCommands.count(p,Items.STRING)>=1,"Нужна обычная нить.");
        if(stage==2){
            for(int x=-6;x<=6;x++)for(int z=-4;z<=4;z++){
                var b=CENTER.offset(x,2,z);
                require(l.canSeeSky(b)&&l.getBlockState(b).isAir(),"Пространство для крыльев занято.");
            }
            var m=EntityType.IRON_GOLEM.create(l);
            require(m!=null&&l.getEntity(ID)==null,"Пряха уже здесь.");
            m.setUUID(ID);m.setPlayerCreated(true);m.setPersistenceRequired();m.setNoGravity(true);m.setNoAi(true);
            m.setCustomName(Component.literal("Ночная пряха"));
            m.getAttribute(Attributes.SCALE).setBaseValue(2.5);
            m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(EncounterBalance.of(7).health());
            m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            m.setHealth(m.getMaxHealth());
            m.moveTo(CENTER.getX()+.5,75,CENTER.getZ()+.5,0,0);
            require(l.addFreshEntity(m),"Призыв не удался.");
        }
        MarketCommands.remove(p,Items.STRING,1);
        moon.stage=++stage;
        if(stage==3)p.closeContainer();
    }
    static void claim(ServerPlayer p,Realm r){
        Keeper.at(p,STONES[2]);
        require(r.moon.fallen&&r.moon.paid.add(p.getStringUUID()),"Награда уже получена.");
        var c=r.citizen(p.getStringUUID());c.coins+=EncounterBalance.of(7).silver();
        c.note("Ночная пряха · над Лихолесьем рассеялась пыльца.");
    }
    static void reset(){bar.removeAllPlayers();turn=beat=0;cast=null;}
    static void tick(ServerLevel l){
        if(!(l.getEntity(ID) instanceof IronGolem m)||!m.isAlive()){reset();return;}
        var group=l.players().stream().filter(p->nearby(p)&&p.isAlive()&&!p.isSpectator()).toList();
        if(group.isEmpty()){reset();return;}
        for(var p:List.copyOf(bar.getPlayers()))if(!group.contains(p))bar.removePlayer(p);
        for(var p:group)bar.addPlayer(p);
        bar.setProgress(m.getHealth()/m.getMaxHealth());
        var hero=group.stream().min(Comparator.comparingDouble(p->m.distanceToSqr(p))).orElseThrow();
        if(++beat==6){
            cast=Resonance.Cast.aim(21+turn%3,m.getX(),m.getZ(),hero.getX(),hero.getZ());
            SpiritMotion.begin(m,cast.id(),40);
            m.setYRot((float)-Math.toDegrees(cast.angle()));m.setYBodyRot(m.getYRot());
            bar.setName(Component.literal("Ночная пряха · "+cast.art().name()));
        }
        if(cast==null){Hunt.chase(m,hero);return;}
        if(beat<14){
            for(var p:group)p.displayClientMessage(Component.literal(cast.art().name()+" · покиньте лунную пыль"),true);
            for(int x=-16;x<=16;x++)for(int z=-16;z<=16;z++){
                if((x+z)%2!=0||!cast.hit(CENTER.getX()+x+.5,CENTER.getZ()+z+.5))continue;
                var b=Scenery.surface(l,CENTER.getX()+x,CENTER.getZ()+z);
                if(b!=null&&Math.abs(b.getY()-74)<7)l.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                    b.getX()+.5,b.getY()+.35,b.getZ()+.5,1,.05,.15,.05,.015);
            }
        }else{
            for(var p:group)if(!p.isCreative()&&cast.hit(p.getX(),p.getZ())){
                p.hurt(l.damageSources().mobAttack(m),EncounterBalance.of(7).damage(cast.art().strength(),m.getHealth()<m.getMaxHealth()*.45?3:1));
                Echo.impact(p,cast,false);
            }
            l.broadcastEntityEvent(m,(byte)4);
            beat=0;turn++;cast=null;
        }
    }
}
