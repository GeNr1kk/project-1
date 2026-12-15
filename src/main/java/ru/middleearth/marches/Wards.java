package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.*;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Justice.*;
import static ru.middleearth.marches.MarketCommands.*;

public final class Wards {
    static long time(ServerPlayer p){return p.server.overworld().getGameTime();}
    static String type(Level l,BlockPos pos){return BuiltInRegistries.BLOCK.getKey(l.getBlockState(pos).getBlock()).toString();}
    static Plot lot(Realm r,String actor,BlockPos pos){
        var c=r.citizens.get(actor);
        if(c!=null)for(var q:c.plots)if(Math.abs(q.x-pos.getX())<=6&&Math.abs(q.z-pos.getZ())<=6
            &&pos.getY()>=q.y-4&&pos.getY()<=q.y+12)return q;
        return null;
    }
    static BlockPos aim(ServerPlayer p){
        var hit=p.pick(5,1,false);
        require(hit instanceof BlockHitResult&&hit.getType()==HitResult.Type.BLOCK,"Посмотрите на дверь, кровать или сундук вблизи.");
        return ((BlockHitResult)hit).getBlockPos();
    }
    static void issue(ServerPlayer p,Room room){
        var key=new ItemStack(Items.TRIPWIRE_HOOK);
        key.set(DataComponents.CUSTOM_NAME,Component.literal("Ключ · комната №"+room.id));
        CustomData.update(DataComponents.CUSTOM_DATA,key,tag->tag.putString("marches_room",room.token));
        p.getInventory().placeItemBackInInventory(key);
    }
    static boolean key(ItemStack stack,Room room){
        return stack.is(Items.TRIPWIRE_HOOK)&&room.token.equals(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY)
            .copyTag().getString("marches_room"));
    }
    static void command(ServerPlayer p,Realm r,Citizen c,String[] a){
        require(here(p,r),"Отправляйтесь в Средиземье.");
        require(c.law.seconds==0,"Дождитесь освобождения.");
        if(a.length==1){CourtMenu.open(p,null,null);return;}
        var at=aim(p);
        var room=r.justice.at(at.asLong());
        if(a[1].equals("claim")||a[1].equals("city")||a[1].equals("add")){
            require(room==null,"Объект уже зарегистрирован.");
            room=a[1].equals("add")?r.justice.rooms.get(c.law.selected):new Room();
            require(room!=null,"Выберите комнату командой /marches justice select.");
            if(room.id==0){
                room.owner=a[1].equals("city")?"":p.getStringUUID();
                room.tier=a.length>2?number(a,2,1,3):2;
            }
            bind(p,r,room,at);
            c.law.selected=room.id;
            say(p,"Зарегистрировано · комната №"+room.id+" · "+at.toShortString());
            return;
        }
        require(room!=null,"Сначала зарегистрируйте объект.");
        require(!r.inns.containsKey(room.id),"Комната трактира закреплена за хозяином.");
        require(admin(p,room),"Требуется право владельца.");
        switch(a[1]){
            case "key" -> {require(room.door!=0,"В комнате нет двери.");issue(p,room);}
            case "rotate" -> {room.rotate();say(p,"Старые ключи отозваны.");}
            case "select" -> {c.law.selected=room.id;say(p,"Выбрана комната №"+room.id);}
            case "release" -> {r.justice.release(room);say(p,"Регистрация комнаты снята.");}
            default -> throw new IllegalArgumentException("Команды · claim, add, select, key, rotate, release.");
        }
    }
    static boolean admin(ServerPlayer p,Room room){
        return room.civic()?p.isCreative()&&(p.hasPermissions(2)||p.server.isSingleplayerOwner(p.getGameProfile())):room.owner.equals(p.getStringUUID());
    }
    static void bind(ServerPlayer p,Realm r,Room room,BlockPos target){
        require(admin(p,room),"Только хозяин участка или строитель города.");
        var l=p.serverLevel();var s=l.getBlockState(target);
        BlockPos a=target,b=null;
        boolean door=s.getBlock() instanceof DoorBlock,bed=s.getBlock() instanceof BedBlock;
        if(door){
            require(room.door==0,"В комнате уже есть дверь.");
            if(s.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER)a=a.below();
            b=a.above();
            require(l.getBlockState(a).is(s.getBlock())&&l.getBlockState(b).is(s.getBlock())&&
                l.getBlockState(a).getValue(DoorBlock.HALF)==DoubleBlockHalf.LOWER&&
                l.getBlockState(b).getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER,"Повреждённая дверь.");
        }else if(bed){
            require(room.bed==0&&room.door!=0,"Сначала выберите комнату с дверью и без кровати.");
            var dir=s.getValue(BedBlock.FACING);
            if(s.getValue(BedBlock.PART)==BedPart.HEAD)a=a.relative(dir.getOpposite());
            b=a.relative(dir);
            require(l.getBlockState(a).is(s.getBlock())&&l.getBlockState(b).is(s.getBlock()),"Повреждённая кровать.");
        }else{
            require(l.getBlockEntity(a) instanceof ChestBlockEntity&&room.chest==0,"Выберите обычный или двойной сундук.");
            if(s.getValue(ChestBlock.TYPE)!=ChestType.SINGLE){
                b=a.relative(ChestBlock.getConnectedDirection(s));
                require(l.getBlockEntity(b) instanceof ChestBlockEntity&&l.getBlockState(b).is(s.getBlock()),"Не найдена вторая половина.");
            }
        }
        var plot=lot(r,room.owner,a);
        for(var pos:b==null?List.of(a):List.of(a,b)){
            if(room.civic())require(!Scenery.claimed(r,pos,null),"Частный участок.");
            else require(plot!=null&&lot(r,room.owner,pos)==plot,"Регистрация возможна только на своём участке.");
            long anchor=room.door!=0?room.door:room.chest;
            if(anchor!=0)require(pos.distSqr(BlockPos.of(anchor))<=100,"Слишком далеко от комнаты.");
        }
        String town=room.civic()?r.nearest(a.getX(),a.getZ()).id:plot.town;
        require(room.town.isEmpty()||room.town.equals(town),"Комната относится к другому городу.");
        r.justice.attach(room,b==null?new long[]{a.asLong()}:new long[]{a.asLong(),b.asLong()});
        room.town=town;
        if(door){
            room.door=a.asLong();room.doorType=type(l,a);
            ((DoorBlock)s.getBlock()).setOpen(p,l,s,a,false);
        }else if(bed){room.bed=a.asLong();room.bedType=type(l,a);}
        else{room.chest=a.asLong();room.second=b==null?0:b.asLong();room.chestType=type(l,a);}
    }
    static boolean cache(Level l,BlockPos pos){
        return l.getBlockEntity(pos) instanceof ChestBlockEntity chest&&CityStores.LOOT.equals(chest.getLootTable());
    }
    static Room find(Realm r,ServerLevel l,BlockPos pos){
        var room=r.justice.at(pos.asLong());
        if(room==null&&cache(l,pos)&&!Scenery.claimed(r,pos,null)){
            var s=l.getBlockState(pos);
            if(s.getValue(ChestBlock.TYPE)!=ChestType.SINGLE)return null;
            room=new Room();room.tier=1+Math.floorMod(pos.hashCode(),3);
            room.town=r.nearest(pos.getX(),pos.getZ()).id;
            room.chest=pos.asLong();room.chestType=type(l,pos);
            r.justice.attach(room,pos.asLong());Marches.ledger(l.getServer()).setDirty();
        }
        return room;
    }
    static Domain.Use use(Level l,Room room,BlockPos at){
        var s=l.getBlockState(at);var block=s.getBlock();
        if(block instanceof DoorBlock&&type(l,at).equals(room.doorType)){
            var base=BlockPos.of(room.door);
            if((at.equals(base)||at.equals(base.above()))&&l.getBlockState(base).is(block)&&l.getBlockState(base.above()).is(block))
                return Domain.Use.DOOR;
        }
        if(block instanceof BedBlock&&type(l,at).equals(room.bedType))return Domain.Use.BED;
        if(block instanceof ChestBlock&&type(l,at).equals(room.chestType)){
            long other=room.chest==at.asLong()?room.second:room.chest;
            if(s.getValue(ChestBlock.TYPE)==ChestType.SINGLE?other==0:at.relative(ChestBlock.getConnectedDirection(s)).asLong()==other)
                return Domain.Use.STORAGE;
        }
        throw new IllegalArgumentException("Состав комнаты изменился. Снимите регистрацию через release.");
    }
    static void touch(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var at=e.getPos();var l=p.serverLevel();
        var block=l.getBlockState(at).getBlock();
        if(block instanceof LecternBlock){
            var realm=Marches.ledger(p.server).realm;
            if(here(p,realm))for(var inn:realm.inns.values())if(inn.board==at.asLong()){
                e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
                if(e.getHand()==InteractionHand.MAIN_HAND)BookMenu.open(p);
                return;
            }
        }
        if(!(block instanceof ChestBlock||block instanceof DoorBlock||block instanceof BedBlock))return;
        var r=Marches.ledger(p.server).realm;
        if(!here(p,r))return;
        var room=find(r,l,at);
        if(room==null)return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        if(e.getHand()!=InteractionHand.MAIN_HAND||p.isSpectator()||!p.isAlive()||p.containerMenu!=p.inventoryMenu)return;
        try{
            require(r.citizen(p.getStringUUID()).law.seconds==0,"Вы под стражей.");
            var use=use(l,room,at);
            boolean permit=room.allowed(p.getStringUUID(),use,lot(r,room.owner,at),
                key(p.getMainHandItem(),room)||key(p.getOffhandItem(),room),time(p));
            if(r.inns.containsKey(room.id)){
                // The tenant must be able to leave even if the lease expired inside.
                if(use==Domain.Use.DOOR&&p.getZ()>BlockPos.of(room.door).getZ()+.5){
                    toggle(p,room);return;
                }
                require(room.rent.getOrDefault(p.getStringUUID(),0L)>time(p),"Снимите комнату у трактирщика.");
                if(use==Domain.Use.STORAGE){WaysideInn.luggage(p,r.citizen(p.getStringUUID()),room,false);return;}
                if(use==Domain.Use.BED)require(l.dimensionType().bedWorks(),"В этом измерении сон недоступен.");
            }
            if(!permit){
                require(room.civic(),"Частная собственность · обратитесь к хозяину.");
                if(use==Domain.Use.BED)throw new IllegalArgumentException("Оформите аренду у двери.");
                CourtMenu.open(p,at,null);
            }else if(use==Domain.Use.DOOR)toggle(p,room);
            else if(use==Domain.Use.BED)l.getBlockState(at).useWithoutItem(l,p,new BlockHitResult(p.position(),Direction.UP,at,false));
            else{
                var provider=l.getBlockState(at).getMenuProvider(l,at);
                if(provider!=null)p.openMenu(provider);
            }
        }catch(IllegalArgumentException ex){say(p,ex.getMessage());}
    }
    static void toggle(ServerPlayer p,Room room){
        var at=BlockPos.of(room.door);var l=p.serverLevel();var s=l.getBlockState(at);
        boolean open=!s.getValue(DoorBlock.OPEN);
        ((DoorBlock)s.getBlock()).setOpen(p,l,s,at,open);
        var ledger=Marches.ledger(p.server);
        if(open)ledger.realm.justice.closing.put(room.id,time(p)+80);
        else ledger.realm.justice.closing.remove(room.id);
        ledger.setDirty();
    }
    static void closeDoors(ServerLevel l,Marches.Ledger data,long now){
        var book=data.realm.justice;
        var it=book.closing.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();
            if(entry.getValue()>now)continue;
            var room=book.rooms.get(entry.getKey());
            if(room!=null){
                var pos=BlockPos.of(room.door);
                if(!l.hasChunkAt(pos))continue;
                var state=l.getBlockState(pos);
                if(state.getBlock() instanceof DoorBlock block&&type(l,pos).equals(room.doorType)&&state.getValue(DoorBlock.OPEN)){
                    if(!l.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                        new AABB(pos).expandTowards(0,1,0)).isEmpty())continue;
                    block.setOpen(null,l,state,pos,false);
                }
            }
            it.remove();data.setDirty();
        }
    }
    public static boolean secured(Level l,BlockPos pos){
        if(!(l instanceof ServerLevel sl)||!sl.hasChunkAt(pos))return false;
        var b=l.getBlockState(pos).getBlock();
        if(!(b instanceof ChestBlock||b instanceof DoorBlock||b instanceof BedBlock))return false;
        var r=Marches.ledger(sl.getServer()).realm;
        return sl.dimension().location().toString().equals(r.dimension)&&(r.justice.at(pos.asLong())!=null||cache(l,pos));
    }
    private static boolean kept(Level l,BlockPos at){
        return secured(l,at)||l.getBlockState(at.above()).getBlock() instanceof DoorBlock&&secured(l,at.above());
    }
    static void broken(BlockEvent.BreakEvent e){
        if(e.getLevel() instanceof ServerLevel l&&kept(l,e.getPos())){
            e.setCanceled(true);
            e.getPlayer().displayClientMessage(Component.literal("Действует печать. Сначала снимите регистрацию."),true);
        }
    }
    static void blast(ExplosionEvent.Detonate e){e.getAffectedBlocks().removeIf(at->kept(e.getLevel(),at));}
    static void piston(PistonEvent.Pre e){
        if(!(e.getLevel() instanceof ServerLevel l))return;
        var h=e.getStructureHelper();
        if(kept(l,e.getFaceOffsetPos())||h!=null&&h.resolve()&&
           (h.getToPush().stream().anyMatch(pos->kept(l,pos))||h.getToDestroy().stream().anyMatch(pos->kept(l,pos))))e.setCanceled(true);
    }
    static void place(BlockEvent.EntityPlaceEvent e){
        if(!(e.getLevel() instanceof ServerLevel l)||!(l.getBlockState(e.getPos()).getBlock() instanceof ChestBlock))return;
        for(var dir:Direction.Plane.HORIZONTAL){
            var adjacent=e.getPos().relative(dir);
            if(l.getBlockState(adjacent).getBlock() instanceof ChestBlock&&secured(l,adjacent)){
                e.setCanceled(true);return;
            }
        }
    }
}
