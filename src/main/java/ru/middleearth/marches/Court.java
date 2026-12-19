package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.block.ChestBlock;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Justice.*;
import static ru.middleearth.marches.MarketCommands.*;
import static ru.middleearth.marches.Wards.time;

final class Court {
    static Town district(ServerPlayer p,Realm r){
        require(here(p,r)&&!r.towns.isEmpty(),"Суд работает в Средиземье.");
        try{return local(p,r);}catch(IllegalArgumentException ex){return r.nearest(p.getBlockX(),p.getBlockZ());}
    }
    static boolean market(ServerPlayer p,Realm r,Town t){
        try{return local(p,r)==t;}catch(IllegalArgumentException ex){return false;}
    }
    static List<String> witnesses(ServerPlayer p,Entity except){
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(14),
            e->e!=except&&e!=p&&e.isAlive()&&!e.isSleeping()&&e.getTags().contains("marches_actor")
                &&!e.getTags().contains("marches_young")&&e.distanceToSqr(p)<=196&&e.hasLineOfSight(p))
            .stream().sorted(Comparator.comparingDouble(e->e.distanceToSqr(p))).limit(6)
            .map(e->e.getName().getString()).toList();
    }
    static void crime(ServerPlayer p,Citizen c,Town t,Offence what,String detail,Entity except){
        var seen=witnesses(p,except);
        record(c,t,what,detail,seen,time(p));
    }
    static String source(ItemStack stack){
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getString("marches_stolen");
    }
    static ItemStack marked(ItemStack stack,Town t){
        var marked=stack.copy();
        if(!source(stack).isEmpty())return marked;
        CustomData.update(DataComponents.CUSTOM_DATA,marked,tag->tag.putString("marches_stolen",t.id));
        var old=marked.getOrDefault(DataComponents.LORE,ItemLore.EMPTY);
        if(old.lines().size()<256)marked.set(DataComponents.LORE,old.withLineAdded(
            Component.literal("Краденое · "+t.name).withStyle(net.minecraft.ChatFormatting.RED)));
        return marked;
    }
    static int value(ItemStack stack){
        for(var g:Good.values())if(stack.is(Marches.item(g.item)))return Math.max(1,g.base/3);
        return stack.is(Items.EMERALD)?5:1;
    }
    static int fence(ServerPlayer p,Citizen c,Realm r,Town town,ItemStack expected){
        require(market(p,r,town),"Скупщик ждёт у рынка.");
        var held=p.getMainHandItem();
        require(!source(held).isEmpty()&&ItemStack.matches(held,expected),"Возьмите помеченную стопку в основную руку.");
        int paid=value(held)*held.getCount();
        c.coins+=paid;
        c.note("Скупщик · "+held.getHoverName().getString()+" ×"+held.getCount()+" · "+paid+" серебра");
        held.shrink(held.getCount());
        p.getInventory().setChanged();
        return paid;
    }
    static Container storage(ServerPlayer p,Room room){
        var pos=BlockPos.of(room.chest);var l=p.serverLevel();
        var s=l.getBlockState(pos);
        require(Wards.use(l,room,pos)==Domain.Use.STORAGE,"Сундук изменился.");
        var chest=ChestBlock.getContainer((ChestBlock)s.getBlock(),s,l,pos,false);
        require(chest!=null&&chest.getContainerSize()==(room.second==0?27:54),"Проверьте обе половины и крышку сундука.");
        return chest;
    }
    static int next(Container inv,int from){
        for(int i=0;i<inv.getContainerSize();i++){
            int k=Math.floorMod(from+i,inv.getContainerSize());
            if(!inv.getItem(k).isEmpty())return k;
        }
        return -1;
    }
    static void take(ServerPlayer p,Citizen c,Town t,Container inv,int slot,ItemStack expected){
        require(slot>=0&&slot<inv.getContainerSize()&&!expected.isEmpty()&&ItemStack.matches(inv.getItem(slot),expected),
            "Содержимое изменилось. Осмотрите сундук ещё раз.");
        var stack=marked(expected.copyWithCount(1),t);
        require(p.getInventory().getFreeSlot()!=-1||p.getInventory().getSlotWithRemainingSpace(stack)!=-1,"Освободите место в сумке.");
        inv.removeItem(slot,1);inv.setChanged();
        p.getInventory().placeItemBackInInventory(stack);
        crime(p,c,t,Offence.THEFT,expected.getHoverName().getString(),null);
    }
    static String actorId(Entity actor){
        return actor.getTags().stream().filter(s->s.startsWith("mar_")&&!s.equals("mar_gate_clerk"))
            .sorted().findFirst().orElse(actor.getStringUUID());
    }
    static String tag(Entity actor,String prefix){
        for(String s:actor.getTags())if(s.startsWith(prefix))return s.substring(prefix.length());
        return "";
    }
    static Trip convoy(Realm r,Entity actor){
        String k=tag(actor,"marches_trip_");
        return r.trips.stream().filter(j->k.equals(Integer.toString(j.id))).findFirst().orElse(null);
    }
    static boolean cargo(Trip trip){
        return trip!=null&&trip.kind==Passage.ROAD&&trip.owner.isEmpty()&&trip.escort.isEmpty()&&trip.load>=2&&trip.good!=null;
    }
    static int difficulty(Trip trip){return trip==null?13:15+Math.clamp(trip.guards,0,4);}
    static int stealth(Citizen c){return c.fateBonus(Paths.Effect.LOCK)+Math.min(3,c.hero.paths.points(Paths.Effect.SNEAK)/10);}
    static int raid(Realm r,Trip trip){
        require(cargo(trip),"Доступны только гружёные торговые обозы без сопровождения игрока.");
        int n=Math.min(3,trip.load-1);
        int refund=Math.min(trip.paid,Math.max(0,n*trip.price));
        var destination=r.towns.get(trip.to);
        require(destination!=null,"Рейс завершён.");
        trip.load-=n;trip.paid-=refund;destination.treasury+=refund;
        return n;
    }
    static Check steal(ServerPlayer p,Citizen c,Town t,Realm r,Entity actor){
        var trip=convoy(r,actor);
        boolean raid=!tag(actor,"marches_trip_").isEmpty();
        require(actor.isAlive()&&actor.getTags().contains("marches_actor")&&!actor.getTags().contains("marches_young")
            &&(raid?cargo(trip):actor instanceof LivingEntity),"Цель недоступна или охраняется.");
        long now=time(p);
        var key=raid?"convoy:"+trip.id:actorId(actor);
        var pockets=r.justice.emptyPockets;
        require(now>=c.law.nextTheft,"Дождитесь следующей попытки.");
        require(pockets.getOrDefault(key,0L)<=now,"Здесь уже ничего нет.");
        require(p.getInventory().getFreeSlot()!=-1,"Нужна свободная ячейка.");
        var loot=raid?Marches.item(trip.good.item):switch(Math.floorMod(key.hashCode(),3)){
            case 0->Items.BREAD;case 1->Items.LEATHER;default->Items.IRON_NUGGET;};
        require(loot!=Items.AIR,"Груз недоступен.");
        var check=Check.roll(p.serverLevel().getRandom()::nextLong,stealth(c),difficulty(trip));
        c.law.nextTheft=now+160;
        if(check.passed()){
            var stack=marked(new ItemStack(loot,raid?raid(r,trip):1),t);
            p.getInventory().placeItemBackInInventory(stack);
            pockets.entrySet().removeIf(e->e.getValue()<=now);
            pockets.put(key,now+24000);
        }
        crime(p,c,t,raid?Offence.RAID:Offence.POCKET,(check.passed()?"Успех · ":"Неудача · ")+actor.getName().getString(),
            check.passed()&&!raid?actor:null);
        return check;
    }
    static void custody(ServerPlayer p,Marches.Ledger data,Citizen c){
        var law=c.law;
        if(!p.isAlive()||p.isSpectator())return;
        for(var l:p.server.getAllLevels())if(l.dimension().location().toString().equals(data.realm.dimension)){
            if(p.level()!=l||p.distanceToSqr(law.x,law.y,law.z)>6.25){
                p.stopRiding();p.teleportTo(l,law.x,law.y,law.z,p.getYRot(),p.getXRot());
            }
            if(serve(law)){
                c.note("Срок отбыт.");p.closeContainer();say(p,"Срок отбыт. Вы свободны.");
            }else{
                p.displayClientMessage(Component.literal("Под стражей · "+law.seconds+" с"),true);
                if(!(p.containerMenu instanceof CourtMenu))CourtMenu.open(p,null,null);
            }
            data.setDirty();return;
        }
    }
}
