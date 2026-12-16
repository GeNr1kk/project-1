package ru.middleearth.marches;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.IronGolem;
import net.neoforged.neoforge.event.server.*;
import net.neoforged.neoforge.event.entity.living.*;
import static ru.middleearth.marches.Bell.*;
import static ru.middleearth.marches.BellVault.pos;
import static ru.middleearth.marches.Realm.require;

final class Keeper {
    static final String NAME="Безымянный Звонарь";
    static final String TAG="marches_bellkeeper";
    static void prepare(ServerStartingEvent event){
        var server=event.getServer();
        for(var level:server.getAllLevels())if(StaticMap.middleEarth(level)){
            var data=Marches.ledger(server);
            var b=data.realm.bell;
            if(b.state!=State.UNSEEN)return;
            var hash=BellVault.fingerprint(level);
            if(!b.admissible(hash)){
                b.state=State.OCCUPIED;
                data.setDirty();
                com.mojang.logging.LogUtils.getLogger().warn("Bell vault skipped, terrain differs: {}",hash);
                return;
            }
            var mob=EntityType.IRON_GOLEM.create(level);
            if(mob==null)return;
            mob.setUUID(ID);
            mob.setPlayerCreated(true);
            mob.setPersistenceRequired();
            mob.setNoAi(true);
            mob.addTag(TAG);
            mob.setCustomName(Component.literal(NAME));
            mob.getAttribute(Attributes.SCALE).setBaseValue(2.35);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(EncounterBalance.of(0).health());
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            mob.setHealth(mob.getMaxHealth());
            mob.moveTo(SITE.x()+.5,SITE.y()+3,SITE.z()-2.5,0,0);
            BellVault.build(level);
            if(!level.addFreshEntity(mob))throw new IllegalStateException("Could not place unique Bell Keeper");
            b.state=State.SEALED;
            data.setDirty();
            com.mojang.logging.LogUtils.getLogger().info("Bell vault sealed before play: {} at {}",ID,mob.blockPosition());
        }
    }
    static boolean inside(Entity p){
        return StaticMap.middleEarth(p.level())&&Math.abs(p.getBlockX()-SITE.x())<=14&&
            Math.abs(p.getBlockZ()-SITE.z())<=14&&p.getBlockY()>=SITE.y()+2&&p.getBlockY()<SITE.y()+14;
    }
    static int slot(Entity mob){
        var id=mob.getUUID();
        return ID.equals(id)?0:MoonRite.ID.equals(id)?7:Sanctum.IDS.indexOf(id);
    }
    static boolean engaged(ServerPlayer p,Entity mob){
        int n=slot(mob);
        if(n<0||!mob.isAlive()||mob.level()!=p.level())return false;
        if(n==7)return MoonRite.nearby(p);
        if(n!=0)return Sanctum.inside(n,p);
        var r=Marches.ledger(p.server).realm;
        return inside(p)&&r.bell.state==State.AWAKE&&r.citizen(p.getStringUUID()).bell.clues==2;
    }
    // Support requires recent damage by a real combatant in this arena.
    static void support(ServerPlayer p,LivingEntity mob,ServerPlayer ally){
        if(p.isCreative()||p.isSpectator()||!engaged(p,mob))return;
        int n=slot(mob);
        var d=Marches.ledger(p.server);
        var team=d.realm.guardians.get(n);
        if(team==null||team.contains(p.getStringUUID()))return;
        long cutoff=mob.level().getGameTime()-190;
        boolean recent=false;
        for(String id:team){
            if(ally!=null&&!id.equals(ally.getStringUUID()))continue;
            String key="marches_hit_"+id;
            if(!mob.getPersistentData().contains(key)||mob.getPersistentData().getLong(key)<cutoff)continue;
            recent=true;
            break;
        }
        if(recent&&d.realm.credit(n,p.getStringUUID())){
            d.setDirty();
            p.sendSystemMessage(Component.literal("Помощь в бою зачтена · "+Bell.LEGENDS.get(n).name()));
        }
    }
    static void credit(LivingDamageEvent.Post e){
        if(!(e.getNewDamage()>0)||!(e.getSource().getEntity() instanceof ServerPlayer p))return;
        var mob=e.getEntity();
        int n=slot(mob);
        if(n<0)return;
        mob.getPersistentData().putLong("marches_hit_"+p.getStringUUID(),mob.level().getGameTime()+10);
        var data=Marches.ledger(p.server);
        if(data.realm.credit(n,p.getStringUUID()))data.setDirty();
    }
    static void hurt(LivingIncomingDamageEvent e){
        var mob=e.getEntity();
        if(slot(mob)<0)return;
        // Keep the ten-tick damage interval per attacker, including their arrows.
        if(e.getSource().getEntity() instanceof ServerPlayer attacker){
            if(mob.getPersistentData().getLong("marches_hit_"+attacker.getStringUUID())>mob.level().getGameTime()){
                e.setCanceled(true);return;
            }
            e.setInvulnerabilityTicks(10);
        }
        int n=Sanctum.IDS.indexOf(e.getEntity().getUUID());
        if(n>=0){
            if(!(e.getSource().getEntity() instanceof ServerPlayer p)||!Sanctum.inside(n,p))e.setCanceled(true);
            else e.setAmount(e.getAmount()*EncounterBalance.of(n).incoming());
            return;
        }
        if(MoonRite.ID.equals(e.getEntity().getUUID())){
            if(!(e.getSource().getEntity() instanceof ServerPlayer p)||!MoonRite.nearby(p))e.setCanceled(true);
            return;
        }
        if(!ID.equals(e.getEntity().getUUID())||!(e.getEntity().level() instanceof ServerLevel level))return;
        var r=Marches.ledger(level.getServer()).realm;
        if(r.bell.state!=State.AWAKE||!(e.getSource().getEntity() instanceof ServerPlayer player)
            ||!inside(player)||r.citizen(player.getStringUUID()).bell.clues!=2)e.setCanceled(true);
    }
    static void died(LivingDeathEvent e){
        int n=Sanctum.IDS.indexOf(e.getEntity().getUUID());
        if(n>=0&&e.getEntity().level() instanceof ServerLevel world&&!e.isCanceled()){
            var data=Marches.ledger(world.getServer());
            Sanctum.progress(data.realm,n).fallen=true;
            data.realm.report(Bell.LEGENDS.get(n).name()+" · хранитель повержен.");
            data.setDirty();
            for(var player:world.players())if(Sanctum.inside(n,player)&&data.realm.eligible(n,player.getStringUUID()))
                player.sendSystemMessage(Component.literal("Вернитесь к последней печати за наградой · /marches bestiary"));
            return;
        }
        if(MoonRite.ID.equals(e.getEntity().getUUID())&&e.getEntity().level() instanceof ServerLevel l&&!e.isCanceled()){
            var data=Marches.ledger(l.getServer());
            data.realm.moon.fallen=true;
            data.realm.report("Над поляной Лихолесья рассеялась пыльца Ночной пряхи.");
            data.setDirty();MoonRite.reset();return;
        }
        if(!ID.equals(e.getEntity().getUUID())||!(e.getEntity().level() instanceof ServerLevel level)||e.isCanceled())return;
        var d=Marches.ledger(level.getServer());
        if(d.realm.bell.finish(d.realm)){
            for(var id:d.realm.guardians.getOrDefault(0,java.util.Set.of()))
                d.realm.citizen(id).bell.witnessed=true;
            for(var p:level.players())if(inside(p)){
                p.sendSystemMessage(Component.literal("Последний звон стих. Читайте архив у северной печати · /marches lair"));
            }
            d.setDirty();
        }
    }
    static void move(ServerPlayer p,BlockPos target){
        for(int r=0;r<=3;r++)for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)for(int y:new int[]{0,1,-1,2,-2}){
            var b=target.offset(x,y,z);
            if(Workplaces.safe(p.serverLevel(),b)){
                p.connection.teleport(b.getX()+.5,b.getY(),b.getZ()+.5,180,0);
                return;
            }
        }
        throw new IllegalArgumentException("Место выхода занято.");
    }
    static void at(ServerPlayer p,BlockPos place){
        require(StaticMap.middleEarth(p.level())&&p.blockPosition().distSqr(place)<=16,"Подойдите ближе к знаку.");
    }
    static BlockPos surface(int clue){
        return switch(clue){
            case 0->pos(-12,60,-12);
            case 1->pos(-12,60,10);
            default->pos(0,60,0);
        };
    }
    static void ring(ServerPlayer p,Realm r,Realm.Citizen c){
        int i=r.bell.seals;
        require(i<3&&inside(p),"Вернитесь в зал.");
        at(p,BellVault.altar(i));
        r.bell.seal(c,i);
        BellVault.light(p.serverLevel(),i);
        p.serverLevel().playSound(null,BellVault.altar(i),net.minecraft.sounds.SoundEvents.BELL_BLOCK,
            net.minecraft.sounds.SoundSource.BLOCKS,1.3f,.65f+.2f*i);
    }
    private static final ServerBossEvent bar=new ServerBossEvent(Component.literal(NAME),BossEvent.BossBarColor.PURPLE,BossEvent.BossBarOverlay.NOTCHED_10);
    private static int beat,cycle;
    private static Resonance.Cast cast;
    static void stop(ServerStoppedEvent e){bar.removeAllPlayers();beat=cycle=0;cast=null;Echo.clear();MoonRite.reset();Hunt.reset();}
    static void pulse(net.minecraft.server.MinecraftServer s){
        if(s.getTickCount()%5!=0)return;
        for(var l:s.getAllLevels())if(StaticMap.middleEarth(l)){
            Hunt.tick(l);MoonRite.tick(l);Echo.tick(l);
            var players=l.players().stream().filter(p->inside(p)&&p.isAlive()&&!p.isSpectator()).toList();
            if(players.isEmpty()||!(l.getEntity(ID) instanceof IronGolem mob)||!mob.isAlive()||
                    Marches.ledger(s).realm.bell.state!=State.AWAKE){
                bar.removeAllPlayers();beat=cycle=0;cast=null;return;
            }
            for(var p:java.util.List.copyOf(bar.getPlayers()))if(!players.contains(p))bar.removePlayer(p);
            for(var p:players)bar.addPlayer(p);
            int phase=mob.getHealth()>mob.getMaxHealth()*.66?1:mob.getHealth()>mob.getMaxHealth()*.33?2:3;
            bar.setProgress(mob.getHealth()/mob.getMaxHealth());
            bar.setName(Component.literal(NAME+"   ·   "+switch(phase){case 1->"Гул";case 2->"Раскол";default->"Последний звон";}));
            var target=Hunt.focus(mob,players,cast==null?cycle:cycle-1);
            if(!inside(mob)||mob.getY()<SITE.y()+3)mob.teleportTo(SITE.x()+.5,SITE.y()+3,SITE.z()-2.5);
            float angle=(float)Math.toDegrees(Math.atan2(target.getZ()-mob.getZ(),target.getX()-mob.getX()))-90;
            mob.setYRot(angle);mob.setYHeadRot(angle);mob.setYBodyRot(angle);
            int period=phase==1?16:phase==2?14:12;
            if(cast==null&&beat+1<period-6)Hunt.chase(mob,target);
            if(++beat>=period-6){
                if(cast==null){
                    int id=cycle++%3;
                    cast=Resonance.Cast.aim(id,mob.getX(),mob.getZ(),target.getX(),target.getZ());
                    SpiritMotion.begin(mob,cast.id(),30);
                }
                Echo.warn(l,cast,players,beat>=period);
            }
            if(beat>=period){
                l.broadcastEntityEvent(mob,(byte)4);
                for(var p:players)if(!p.isCreative()&&cast.hit(p.getX(),p.getZ())){
                    p.hurt(l.damageSources().mobAttack(mob),EncounterBalance.of(0).damage(cast.art().strength(),phase));
                    Echo.impact(p,cast,false);
                }
                beat=0;cast=null;
            }
        }
    }
}
