package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.MarketCommands.*;
import static ru.middleearth.marches.Wards.time;

final class WaysideInn {
    static final String NAME="Под чёрной луной";
    static final class Site {
        long room,board,desk;
        String host="",name=NAME,keeper="Бран";
    }
    static final class Stay {
        long room,until,bed;
        Long previous;
        String dimension;
        float angle;
        boolean forced;
    }
    static final class Guest {
        Stay stay;
        Map<Long,Map<Integer,String>> parcels=new HashMap<>();
    }
    static void checkOut(ServerPlayer p,Citizen c){
        var guest=c.guest;
        var stay=guest.stay;
        if(stay==null||time(p)<stay.until)return;
        var respawn=p.getRespawnPosition();
        if(respawn!=null&&p.getRespawnDimension().location().toString().equals(Marches.ledger(p.server).realm.dimension)
            &&respawn.distSqr(BlockPos.of(stay.bed))<=1){
            var key=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(stay.dimension));
            p.setRespawnPosition(key,stay.previous==null?null:BlockPos.of(stay.previous),stay.angle,stay.forced,false);
        }
        if(p.isSleeping())p.stopSleepInBed(true,true);
        guest.stay=null;
        c.note("Срок аренды истёк. Оставленные вещи выдаст трактирщик.");
        say(p,c.journal.getLast());
        Marches.ledger(p.server).setDirty();
    }
    static void near(Site inn,ServerPlayer p,Realm r){
        require(here(p,r)&&BlockPos.of(inn.desk).distToCenterSqr(p.position())<=36,"Подойдите к стойке трактира.");
    }
    static void book(Site inn,ServerPlayer p,Realm r,Citizen c){
        long room=inn.room;
        near(inn,p,r);checkOut(p,c);
        var a=r.justice.rooms.get(room);
        require(a!=null&&c.guest.stay==null,"Дождитесь окончания текущей аренды.");
        var l=p.serverLevel();
        for(long pos:new long[]{a.door,a.chest,a.bed})Wards.use(l,a,BlockPos.of(pos));
        var foot=BlockPos.of(a.bed);
        var bed=l.getBlockState(foot);
        var head=foot.relative(bed.getValue(BedBlock.FACING));
        var state=l.getBlockState(head);
        require(state.is(bed.getBlock())&&state.getValue(BedBlock.PART)==BedPart.HEAD&&
            !state.getValue(BedBlock.OCCUPIED)&&l.isEmptyBlock(head.above())&&l.isEmptyBlock(foot.above()),"Кровать недоступна.");
        var stay=new Stay();
        stay.room=room;stay.bed=a.bed;stay.until=time(p)+24000;
        if(p.getRespawnPosition()!=null)stay.previous=p.getRespawnPosition().asLong();
        stay.dimension=p.getRespawnDimension().location().toString();
        stay.angle=p.getRespawnAngle();stay.forced=p.isRespawnForced();
        a.lease(c,p.getStringUUID(),r.towns.get(a.town),time(p));
        c.guest.stay=stay;
        p.setRespawnPosition(l.dimension(),head,0,false,false);
        c.note(inn.name+" · Ночлег оплачен. Дверь комнаты у дальней стены.");
    }
    static void luggage(ServerPlayer p,Citizen c,Justice.Room a,boolean reclaim){
        var ledger=Marches.ledger(p.server);
        var bags=c.guest.parcels;
        var contents=bags.getOrDefault(a.id,new HashMap<>());
        require(!reclaim||!contents.isEmpty(),"Вещей на хранении нет.");
        var slots=new SimpleContainer(27){
            @Override public boolean stillValid(net.minecraft.world.entity.player.Player who){
                if(who!=p||!here(p,ledger.realm))return false;
                boolean renting=a.rent.getOrDefault(p.getStringUUID(),0L)>time(p);
                var inn=ledger.realm.inns.get(a.id);
                return inn!=null&&renting!=reclaim&&BlockPos.of(reclaim?inn.desk:a.chest).distToCenterSqr(p.position())<=36;
            }
            @Override public boolean canPlaceItem(int slot,ItemStack stack){return !reclaim;}
        };
        try{
            for(var e:contents.entrySet())
                slots.setItem(e.getKey(),ItemStack.parse(p.registryAccess(),TagParser.parseTag(e.getValue())).orElseThrow());
        }catch(Exception ex){throw new IllegalArgumentException("Не удалось открыть багаж. Вещи сохранены.");}
        slots.addListener(container->{
            Map<Integer,String> saved=new HashMap<>();
            for(int i=0;i<27;i++){
                var stack=container.getItem(i);
                if(!stack.isEmpty())saved.put(i,stack.save(p.registryAccess()).toString());
            }
            if(saved.isEmpty())bags.remove(a.id);else bags.put(a.id,saved);
            ledger.setDirty();
        });
        p.openMenu(new SimpleMenuProvider((id,inv,who)->ChestMenu.threeRows(id,inv,slots),
            Component.literal(reclaim?"Трактирщик · забытые вещи":"Личный сундук постояльца")));
    }
    static void command(ServerPlayer p,Realm r,String[] args){
        if(args.length==2&&args[1].equals("found")){
            install(p,r);return;
        }
        var inn=r.inns.values().stream().min(Comparator.comparingDouble(i->BlockPos.of(i.desk).distToCenterSqr(p.position()))).orElse(null);
        require(inn!=null,"Пока нет открытых трактиров.");
        say(p,inn.name+" · стойка "+BlockPos.of(inn.desk).toShortString()+" · доска "+BlockPos.of(inn.board).toShortString());
        if(here(p,r)&&BlockPos.of(inn.desk).distToCenterSqr(p.position())<=36)BookMenu.inn(p,inn);
    }
    private static void install(ServerPlayer p,Realm r){
        var a=new Justice.Room();a.tier=2;
        require(Wards.admin(p,a),"Установка доступна строителю города в творческом режиме.");
        var t=local(p,r);
        require(r.inns.keySet().stream().noneMatch(k->r.justice.rooms.get(k).town.equals(t.id)),"Здесь уже есть трактир.");
        var o=p.blockPosition().south(11);
        require(t.distance(o.getX(),o.getZ()+7)<=58&&InnNetwork.place(p.serverLevel(),Marches.ledger(p.server),t,o),
            "Нужна свободная ровная площадка 27 × 25 к югу, высотой 20 блоков, в пределах города.");
        say(p,"Открыт трактир «"+InnNetwork.find(r,t).name+"».");
    }
}
