package ru.middleearth.marches;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import static ru.middleearth.marches.Hero.Stat.*;
import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;

final class HeroProgress {
    private static final ResourceLocation KEY=ResourceLocation.parse("marches:hero");
    static void award(ServerPlayer p,int xp){
        if(p.isSpectator()||p.isCreative())return;
        var d=Marches.ledger(p.server);
        var c=d.realm.citizen(p.getStringUUID());
        if(c.hero.level==Hero.CAP||c.origin.isEmpty())return;
        int levels=c.hero.gain(xp);
        if(levels>0){
            String text="Уровень героя "+c.hero.level+" · +"+levels+" к характеристикам · +"+levels*4+" очк. навыков";
            p.sendSystemMessage(Component.literal(text));c.note(text);
            MarketCommands.link(p,"Распределить очки","/marches hero");
        }else p.displayClientMessage(Component.literal("Опыт героя +"+xp+"   ·   "+c.hero.xp+" / "+Hero.need(c.hero.level)),true);
        d.setDirty();
    }
    static void slain(LivingDeathEvent e){
        if(e.getSource().getEntity() instanceof ServerPlayer p&&e.getEntity() instanceof Enemy
            &&StaticMap.middleEarth(p.level())&&!e.getEntity().getTags().contains("marches_actor")
            &&!p.isAlliedTo(e.getEntity()))award(p,Math.clamp(Math.round(e.getEntity().getMaxHealth()/2),5,60));
    }
    static void trade(ServerPlayer p,Realm.Citizen c){
        long time=p.server.overworld().getGameTime();
        if(time>=c.hero.nextTrade&&!p.isCreative()&&!p.isSpectator()){
            c.hero.nextTrade=time+1200;award(p,10);
        }
    }
    static void respawn(PlayerEvent.PlayerRespawnEvent e){
        if(e.getEntity() instanceof ServerPlayer p)apply(p,Marches.ledger(p.server).realm.citizen(p.getStringUUID()));
    }
    static void apply(ServerPlayer p,Realm.Citizen c){
        var h=c.hero;
        set(p,Attributes.ATTACK_DAMAGE,h.mod(c.race,STRENGTH)*.5,ADD_VALUE);
        set(p,Attributes.MAX_HEALTH,h.mod(c.race,CONSTITUTION)*2,ADD_VALUE);
        set(p,Attributes.MOVEMENT_SPEED,h.mod(c.race,DEXTERITY)*.02,ADD_MULTIPLIED_BASE);
        set(p,Attributes.KNOCKBACK_RESISTANCE,h.mod(c.race,WILLPOWER)*.04,ADD_VALUE);
        if(p.getHealth()>p.getMaxHealth())p.setHealth(p.getMaxHealth());
    }
    private static void set(ServerPlayer p,Holder<Attribute> type,double amount,AttributeModifier.Operation operation){
        var attr=p.getAttribute(type);
        if(attr==null)return;
        attr.removeModifier(KEY);
        if(amount>0)attr.addTransientModifier(new AttributeModifier(KEY,amount,operation));
    }
}
