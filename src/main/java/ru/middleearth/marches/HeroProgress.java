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
import static ru.middleearth.marches.Paths.Effect.*;
import static net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.*;

final class HeroProgress {
    private static final ResourceLocation KEY=ResourceLocation.parse("marches:hero");
    static void reward(ServerPlayer p,Chronicle.Source source,int base){
        var c=Marches.ledger(p.server).realm.citizen(p.getStringUUID());
        award(p,source==Chronicle.Source.ERRAND?c.errandXp(base):c.history.xp(source,base));
    }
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
            &&!p.isAlliedTo(e.getEntity())){
            var c=Marches.ledger(p.server).realm.citizen(p.getStringUUID());
            BookMenu.event(p,RedBook.Task.HUNT);
            reward(p,Chronicle.Source.HUNT,Math.clamp(Math.round(e.getEntity().getMaxHealth()/2)+(e.getEntity() instanceof MordorHost host?host.huntBonus():0),5,60)+c.hero.paths.points(KILL));
        }
    }
    static void trade(ServerPlayer p,Realm.Citizen c,boolean discounted){
        long time=p.server.overworld().getGameTime();
        if(time>=c.hero.nextTrade&&!p.isCreative()&&!p.isSpectator()){
            BookMenu.event(p,RedBook.Task.TRADE);
            c.hero.nextTrade=time+1200;award(p,c.marketXp(discounted));
        }
    }
    static void respawn(PlayerEvent.PlayerRespawnEvent e){
        if(e.getEntity() instanceof ServerPlayer p)apply(p,Marches.ledger(p.server).realm.citizen(p.getStringUUID()));
    }
    static void apply(ServerPlayer p,Realm.Citizen c){
        var h=c.hero;var paths=h.paths;
        set(p,Attributes.MOVEMENT_EFFICIENCY,paths.bonus(ROUGH)/100,ADD_VALUE);
        set(p,Attributes.WATER_MOVEMENT_EFFICIENCY,paths.bonus(SWIM)/100,ADD_VALUE);
        set(p,Attributes.OXYGEN_BONUS,paths.bonus(OXYGEN),ADD_VALUE);
        set(p,Attributes.MINING_EFFICIENCY,paths.bonus(DIG),ADD_VALUE);
        set(p,Attributes.JUMP_STRENGTH,paths.bonus(JUMP)/100,ADD_MULTIPLIED_BASE);
        set(p,Attributes.ATTACK_DAMAGE,h.mod(c.race,STRENGTH)*.5+paths.bonus(DAMAGE)+(h.career.trained(Mastery.Perk.POWER)?.5:0)+(h.career.has(Careers.Trait.POWER)?1:0),ADD_VALUE);
        set(p,Attributes.MAX_HEALTH,h.mod(c.race,CONSTITUTION)*2+paths.bonus(HEALTH)+(h.career.trained(Mastery.Perk.HEALTH)?2:0)+(h.career.has(Careers.Trait.GRIT)?4:0),ADD_VALUE);
        set(p,Attributes.MOVEMENT_SPEED,h.mod(c.race,DEXTERITY)*.02+paths.bonus(RUN)/100+(h.career.trained(Mastery.Perk.STEP)?.03:0)+(h.career.has(Careers.Trait.STEP)?.06:0),ADD_MULTIPLIED_BASE);
        set(p,Attributes.KNOCKBACK_RESISTANCE,h.mod(c.race,WILLPOWER)*.04+paths.bonus(RESIST)/100+(h.career.trained(Mastery.Perk.RESIST)?.08:0)+(h.career.has(Careers.Trait.WILL)?.1:0),ADD_VALUE);
        set(p,Attributes.ATTACK_SPEED,paths.bonus(SPEED)/100+(h.career.trained(Mastery.Perk.SPEED)?.05:0)+(h.career.has(Careers.Trait.SPEED)?.1:0),ADD_MULTIPLIED_BASE);
        set(p,Attributes.SWEEPING_DAMAGE_RATIO,paths.bonus(SWEEP)/100+(h.career.trained(Mastery.Perk.SWEEP)?.1:0),ADD_VALUE);
        set(p,Attributes.ARMOR,paths.bonus(ARMOR)+(h.career.trained(Mastery.Perk.ARMOR)?1:0)+(h.career.has(Careers.Trait.ARMOR)?2:0),ADD_VALUE);
        set(p,Attributes.ARMOR_TOUGHNESS,paths.bonus(TOUGH)+(h.career.trained(Mastery.Perk.TOUGH)?1:0),ADD_VALUE);
        set(p,Attributes.SAFE_FALL_DISTANCE,paths.bonus(FALL)+(h.career.trained(Mastery.Perk.FALL)?2:0),ADD_VALUE);
        set(p,Attributes.BLOCK_BREAK_SPEED,paths.bonus(MINE)/100+(h.career.trained(Mastery.Perk.DIG)?.15:0),ADD_MULTIPLIED_BASE);
        set(p,Attributes.BLOCK_INTERACTION_RANGE,paths.bonus(REACH),ADD_VALUE);
        set(p,Attributes.SUBMERGED_MINING_SPEED,paths.bonus(WATER)/100,ADD_VALUE);
        set(p,Attributes.SNEAKING_SPEED,paths.bonus(SNEAK)/100+(h.career.trained(Mastery.Perk.SNEAK)?.1:0),ADD_VALUE);
        if(p.getHealth()>p.getMaxHealth())p.setHealth(p.getMaxHealth());
    }
    private static void set(ServerPlayer p,Holder<Attribute> type,double amount,AttributeModifier.Operation operation){
        var attr=p.getAttribute(type);
        if(attr==null)return;
        attr.removeModifier(KEY);
        if(amount>0)attr.addTransientModifier(new AttributeModifier(KEY,amount,operation));
    }
}
