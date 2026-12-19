package ru.middleearth.paths;

import com.google.gson.Gson;
import java.util.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import static net.minecraft.commands.Commands.literal;

@Mod("marches_paths")
public final class Marches {
    static boolean solo(){return !ModList.get().isLoaded("marches");}
    public Marches(){
        if(!solo())return;
        Vocations.install();
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(Marches::commands);
        bus.addListener(Marches::kill);
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e)->restore(e));
        bus.addListener((PlayerEvent.PlayerRespawnEvent e)->restore(e));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e)->restore(e));
    }
    static final class Ledger extends SavedData {
        static final Gson JSON=new Gson();
        Realm realm=new Realm();
        public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup){
            tag.putByteArray("players",JSON.toJson(realm).getBytes(StandardCharsets.UTF_8));return tag;
        }
        static Ledger read(CompoundTag tag,HolderLookup.Provider lookup){
            Ledger l=new Ledger();
            l.realm=Objects.requireNonNull(JSON.fromJson(new String(tag.getByteArray("players"),StandardCharsets.UTF_8),Realm.class));
            return l;
        }
    }
    static Ledger ledger(MinecraftServer s){
        return s.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Ledger::new,Ledger::read),"marches_paths");
    }
    static void restore(PlayerEvent e){
        if(e.getEntity() instanceof ServerPlayer p)HeroProgress.apply(p,Vocations.citizen(p));
    }
    static void kill(LivingDeathEvent e){
        if(!(e.getSource().getEntity() instanceof ServerPlayer p)||p.isSpectator()||p.isCreative()
            ||!(e.getEntity() instanceof Enemy)||p.isAlliedTo(e.getEntity()))return;
        var h=Vocations.citizen(p).hero;
        int levels=h.gain(Math.clamp(Math.round(e.getEntity().getMaxHealth()/2),5,60)+h.paths.points(Paths.Effect.KILL));
        ledger(p.server).setDirty();
        if(levels>0)p.sendSystemMessage(Component.literal("Уровень "+h.level+" · H — навыки · /paths stats — характеристики"));
    }
    static void commands(RegisterCommandsEvent e){
        var root=literal("paths").executes(ctx->{LoreMenu.paths(ctx.getSource().getPlayerOrException());return 1;});
        for(boolean ult:new boolean[]{false,true})root.then(literal(ult?"ultimate":"invoke").executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();
            return p.isAlive()&&!p.isSpectator()&&Vocations.use(p,ult)?1:0;
        }));
        var stats=literal("stats").executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();var c=Vocations.citizen(p);var h=c.hero;
            p.sendSystemMessage(Component.literal("Уровень "+h.level+" · опыт "+h.xp+"/"+Hero.need(h.level)+" · очков "+h.points));
            for(var stat:Hero.Stat.values())p.sendSystemMessage(Component.literal(stat.ru+" "+h.score(c.race,stat)+"  /paths stats "+stat.name().toLowerCase(Locale.ROOT)));
            return 1;
        });
        for(var stat:Hero.Stat.values())stats.then(literal(stat.name().toLowerCase(Locale.ROOT)).executes(ctx->{
            var p=ctx.getSource().getPlayerOrException();var c=Vocations.citizen(p);
            int[] add=new int[Hero.Stat.values().length];add[stat.ordinal()]=1;
            if(p.isSpectator()||!c.hero.allocate(c.race,add))return 0;
            ledger(p.server).setDirty();HeroProgress.apply(p,c);
            p.sendSystemMessage(Component.literal(stat.ru+" "+c.hero.score(c.race,stat)+" · очков "+c.hero.points));return 1;
        }));
        e.getDispatcher().register(root.then(stats));
    }
}
final class Realm {
    final Map<String,Citizen> heroes=new HashMap<>();
    Citizen citizen(String id){return heroes.computeIfAbsent(id,k->new Citizen());}
    static final class Citizen {
        Hero hero=new Hero();
        transient String race="Человек";
        transient boolean choosingOrigin;
        int fateBonus(Paths.Effect e){return hero.paths.points(e);}
    }
}
final class Duel {
    private static final Map<ServerPlayer,Tempo> states=new WeakHashMap<>();
    static Tempo state(ServerPlayer p){
        var t=states.computeIfAbsent(p,k->new Tempo());long now=Vocations.now(p);
        if(now>t.recover){t.energy+=Math.min(100-t.energy,now-t.recover);t.recover=now;}
        return t;
    }
}
