package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.phys.*;
import static ru.middleearth.marches.Sanctum.*;
import static ru.middleearth.marches.Realm.require;

final class Hunt {
    private static final Map<Integer,Hunt> fights=new HashMap<>();
    private static final Map<IronGolem,ServerPlayer> targets=new HashMap<>();
    private final ServerBossEvent bar;
    private final int kind;
    private Resonance.Cast cast;
    private int beat,turn;
    private Hunt(int n){
        kind=n;
        bar=new ServerBossEvent(Component.literal(Bell.LEGENDS.get(n).name()),BossEvent.BossBarColor.values()[n%7],BossEvent.BossBarOverlay.NOTCHED_10);
    }
    static void reset(){
        for(var fight:fights.values())fight.bar.removeAllPlayers();
        fights.clear();targets.clear();
    }
    static void summon(ServerLevel l,int n){
        var b=pos(n,0,3,-3);
        var id=IDS.get(n);
        require(l.getEntity(id)==null,"Хранитель уже здесь.");
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)for(int y=0;y<9;y++)
            require(l.getBlockState(b.offset(x,y,z)).isAir(),"Освободите место призыва.");
        var m=EntityType.IRON_GOLEM.create(l);
        require(m!=null,"Призыв недоступен.");
        m.setUUID(id);m.setPersistenceRequired();m.setPlayerCreated(true);m.setNoAi(true);
        m.setCustomName(Component.literal(Bell.LEGENDS.get(n).name()));
        m.getAttribute(Attributes.SCALE).setBaseValue(1.85);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(EncounterBalance.of(n).health());
        m.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        m.setHealth(m.getMaxHealth());
        m.moveTo(b.getX()+.5,b.getY(),b.getZ()+.5,0,0);
        require(l.addFreshEntity(m),"Не удалось призвать хранителя.");
    }
    // Open on the closest hero, then rotate through the living party between casts.
    static ServerPlayer focus(IronGolem mob,List<ServerPlayer> group,int turn){
        if(group.size()==1)return group.getFirst();
        var heroes=group.stream().filter(p->!p.isCreative()).sorted(Comparator.comparing(ServerPlayer::getUUID)).toList();
        if(heroes.isEmpty())return group.getFirst();
        if(turn==0)return heroes.stream().min(Comparator.comparingDouble(mob::distanceToSqr)).orElseThrow();
        return heroes.get(Math.floorMod(turn-1,heroes.size()));
    }
    static void chase(IronGolem m,ServerPlayer p){
        if(p==null)targets.remove(m);else targets.put(m,p);
    }
    // Called while the original entity box is restored. Never use the extended ray box for movement.
    static void walk(IronGolem m,int n){
        if(Arms.broken(m))return;
        var p=targets.get(m);
        if(p==null||!p.isAlive()||p.isSpectator()||p.level()!=m.level()||m.distanceToSqr(p)>42*42)return;
        var home=n==7?MoonRite.CENTER.above():pos(n,0,3,0);
        double x=p.getX()-m.getX(),z=p.getZ()-m.getZ(),distance=Math.hypot(x,z);
        double angle=Math.atan2(x,z);
        float yaw=(float)-Math.toDegrees(angle);
        m.setYRot(yaw);m.setYHeadRot(yaw);m.setYBodyRot(yaw);
        double speed=switch(n){case 1,6,7->.175;case 0,3,4,9->.102;default->.135;};
        if(m.getHealth()<m.getMaxHealth()*.4)speed*=1.25;
        double reach=switch(n){case 3->6.0;case 5->5.7;case 6->4.2;case 8->4.3;case 0,2,4,7->3.4;default->2.7;};
        // Close on an archer, circle a braced shield and keep a long weapon at its reach.
        if(p.getUseItem().getUseAnimation()==net.minecraft.world.item.UseAnim.BOW){speed*=1.24;reach*=.66;}
        else if(p.isBlocking())reach+=.5;
        else if(ru.middleearth.marches.steel.Steel.style(p)==ru.middleearth.marches.steel.Steel.Style.REACH)reach*=.79;
        double steer=distance<reach?Math.PI:distance<reach+.85?Math.PI/2:0;
        int sign=((m.tickCount/(p.isBlocking()?42:90)+n)%2==0?1:-1);
        if(p.isBlocking()&&distance>reach&&distance<reach+3)steer=1.13;
        for(double offset:new double[]{0,.5,-.5,1,-1,1.56,-1.56,2,-2}){
            double a=angle+sign*(steer+offset),dx=Math.sin(a)*speed,dz=Math.cos(a)*speed;
            double nx=m.getX()+dx,nz=m.getZ()+dz;
            if(Math.hypot(nx-home.getX()-.5,nz-home.getZ()-.5)>(n==0?6:n==7?9:8.6))continue;
            var box=m.getBoundingBox().move(dx,0,dz);
            if(m.level().getBlockCollisions(m,box).iterator().hasNext())continue;
            if(n!=7&&!m.level().getBlockState(BlockPos.containing(nx,m.getY()-.1,nz)).isSolid())continue;
            m.move(MoverType.SELF,new Vec3(dx,0,dz));
            break;
        }
    }
    static void tick(ServerLevel l){
        targets.clear();
        for(int n:SLOTS){
            if(l.getEntity(IDS.get(n)) instanceof IronGolem m&&m.isAlive()){
                var players=l.players().stream().filter(p->inside(n,p)&&p.isAlive()&&!p.isSpectator()).toList();
                if(!players.isEmpty()){
                    fights.computeIfAbsent(n,Hunt::new).update(l,m,players);
                    continue;
                }
            }
            var old=fights.remove(n);
            if(old!=null)old.bar.removeAllPlayers();
        }
    }
    private void update(ServerLevel l,IronGolem m,List<ServerPlayer> players){
        for(var p:List.copyOf(bar.getPlayers()))if(!players.contains(p))bar.removePlayer(p);
        for(var p:players)bar.addPlayer(p);
        float ratio=m.getHealth()/m.getMaxHealth();
        int phase=ratio>.66?1:ratio>.33?2:3;
        bar.setProgress(ratio);
        var target=focus(m,players,turn);
        var balance=EncounterBalance.of(kind);
        if(cast==null&&++beat<balance.pursuit(phase)){
            bar.setName(Component.literal(Bell.LEGENDS.get(kind).name()+"  ·  "+phase+" / 3"));
            chase(m,target);return;
        }
        if(cast==null){
            cast=Resonance.Cast.aim(kind*3+turn%3,m.getX(),m.getZ(),target.getX(),target.getZ());
            beat=0;
            m.setYRot((float)-Math.toDegrees(cast.angle()));m.setYBodyRot(m.getYRot());
            SpiritMotion.begin(m,cast.id(),balance.windup()*5);
            bar.setName(Component.literal(Bell.LEGENDS.get(kind).name()+" · "+cast.art().name()));
        }else beat++;
        Echo.warn(l,cast,players,beat==balance.windup(),Bell.SITES.get(kind));
        if(beat<balance.windup())return;
        l.broadcastEntityEvent(m,(byte)4);
        for(var p:players)if(!p.isCreative()&&cast.hit(p.getX(),p.getZ())){
            Duel.impact(p,m,cast,phase);
        }
        turn++;beat=0;cast=null;
    }
}
