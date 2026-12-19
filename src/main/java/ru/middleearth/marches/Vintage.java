package ru.middleearth.marches;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.Level;
import static net.minecraft.world.effect.MobEffects.*;

final class Vintage extends Item {
    final Cellar.Drink drink;
    Vintage(Cellar.Drink d){super(new Item.Properties().stacksTo(16));drink=d;}
    @Override public UseAnim getUseAnimation(ItemStack stack){return UseAnim.DRINK;}
    @Override public int getUseDuration(ItemStack stack,LivingEntity e){return 32;}
    @Override public InteractionResultHolder<ItemStack> use(Level l,Player p,InteractionHand hand){
        return ItemUtils.startUsingInstantly(l,p,hand);
    }
    static ItemStack bottle(Cellar.Cask c,int grade){
        var d=c.drink();
        var stack=new ItemStack(Marches.item("marches:"+d.id()),c.amount());
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.putInt("vintage",grade));
        stack.set(DataComponents.LORE,new ItemLore(List.of(
            Component.literal(Craft.quality[grade]+" · Хмель +"+d.strength).withColor(0xe2b86f),
            Component.literal(d.benefit+" · "+(d==Cellar.Drink.ALE?"сразу":d.duration(grade)+" с")).withColor(0xb4cd87))));
        return stack;
    }
    static void product(ServerPlayer p,Craft.Lot lot){
        var stack=new ItemStack(Marches.item(lot.recipe().product.item()),lot.amount());
        if(lot.grade()>0&&stack.getMaxStackSize()==1){
            if(stack.isDamageableItem())stack.set(DataComponents.MAX_DAMAGE,stack.getMaxDamage()*(100+15*lot.grade())/100);
            stack.set(DataComponents.LORE,new ItemLore(List.of(Component.literal(Craft.quality[lot.grade()]+" · "+p.getGameProfile().getName()).withColor(0xe5bd80))));
        }
        p.getInventory().add(stack);
    }
    @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity e){
        if(!(e instanceof ServerPlayer p)||p.isSpectator())return stack;
        var ledger=Marches.ledger(p.server);var cellar=ledger.realm.citizen(p.getStringUUID()).craft.cellar;
        long now=Wards.time(p);
        int grade=Math.clamp(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getInt("vintage"),0,2);
        int n=cellar.sip(drink,now);
        if(n<60&&now>=cellar.hangover){
            var effect=switch(drink){
                case ALE->SATURATION;case CIDER->MOVEMENT_SPEED;case MEAD->REGENERATION;
                case WINE->NIGHT_VISION;case STOUT->DIG_SPEED;case CORDIAL->DAMAGE_RESISTANCE;
            };
            p.addEffect(new MobEffectInstance(effect,drink==Cellar.Drink.ALE?1:drink.duration(grade)*20,0));
        }
        effects(p,cellar,now);
        p.displayClientMessage(Component.literal(cellar.state(now)+" · "+n+"/100").withColor(0xe7c589),true);
        ledger.setDirty();
        if(!p.isCreative()){
            stack.shrink(1);
            if(stack.isEmpty())return new ItemStack(Items.GLASS_BOTTLE);
            MarketCommands.give(p,Items.GLASS_BOTTLE,1);
        }
        return stack;
    }
    static void effects(ServerPlayer p,Cellar cellar,long now){
        int n=cellar.level(now);
        if(n>=35)p.addEffect(new MobEffectInstance(MOVEMENT_SLOWDOWN,50,n>=80?1:0));
        if(n>=60)p.addEffect(new MobEffectInstance(WEAKNESS,60,0));
        if(n>=80)p.addEffect(new MobEffectInstance(DIG_SLOWDOWN,60,1));
        if(n==0&&now<cellar.hangover)p.addEffect(new MobEffectInstance(DIG_SLOWDOWN,60,0));
    }
}
