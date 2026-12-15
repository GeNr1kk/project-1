package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.Mob;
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
        var l=p.serverLevel();var o=p.blockPosition().south(2);
        for(var b:BlockPos.betweenClosed(o.offset(-6,0,0),o.offset(6,7,11))){
            require(l.hasChunkAt(b)&&l.isEmptyBlock(b)&&!Scenery.claimed(r,b,null)&&r.justice.at(b.asLong())==null
                &&l.getWorldBorder().isWithinBounds(b)&&!l.isOutsideBuildHeight(b),"Нужна пустая площадка 13 × 12 × 8 к югу. Помеха "+b.toShortString());
            if(b.getY()==o.getY())require(l.getBlockState(b.below()).isFaceSturdy(l,b.below(),Direction.UP),"Нужен ровный пол.");
        }
        var inn=new Site();
        var desk=o.offset(-3,0,4);var board=o.offset(4,0,3);
        var door=o.offset(3,0,6);var bed=o.offset(4,0,9);var chest=o.offset(1,0,9);
        for(var b:List.of(door,bed,chest))require(t.distance(b.getX(),b.getZ())<=58&&r.nearest(b.getX(),b.getZ())==t,"Выберите место ближе к центру города.");
        var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("lotr:bree_innkeeper"));
        var entity=type==null?null:type.create(l);
        require(entity instanceof Mob,"Нет трактирщика LOTR.");
        var host=(Mob)entity;
        host.setNoAi(true);host.setPersistenceRequired();host.setInvulnerable(true);
        host.setCustomName(Component.literal("Бран · трактирщик"));host.setCustomNameVisible(true);
        host.moveTo(desk.getX()+.5,desk.getY(),desk.getZ()+.5,180,0);
        require(l.addFreshEntity(host),"Не удалось разместить трактирщика.");
        inn.host=host.getStringUUID();inn.desk=desk.asLong();inn.board=board.asLong();
        for(int x=-6;x<=6;x++)for(int z=0;z<=11;z++){
            boolean side=Math.abs(x)==6;
            for(int y=0;y<5;y++){
                Block b=null;
                if(side||z==0||z==11){
                    b=y==0?Blocks.STONE_BRICKS:Blocks.SPRUCE_PLANKS;
                    if(side?z%5==0||z==11:x%3==0)b=Blocks.DARK_OAK_LOG;
                    else if(y==1||y==2)b=Blocks.ORANGE_STAINED_GLASS;
                    if(z==0&&x==0&&y<2)b=null;
                }else if((x==0&&z>=6||x>0&&z==6)&&!(x==3&&z==6&&y<2))b=Blocks.DARK_OAK_PLANKS;
                else if(y==4)b=Blocks.SPRUCE_PLANKS;
                else if(y==3&&z%4==0)b=Blocks.DARK_OAK_LOG;
                if(b!=null)l.setBlock(o.offset(x,y,z),b.defaultBlockState(),2);
            }
            for(int y=5;y<=7-Math.abs(x)/3;y++)l.setBlock(o.offset(x,y,z),Blocks.DEEPSLATE_TILES.defaultBlockState(),2);
        }
        for(int x=-5;x<=-1;x++)l.setBlock(o.offset(x,0,3),Blocks.DARK_OAK_PLANKS.defaultBlockState(),2);
        for(int x:new int[]{-4,-2})for(int z:new int[]{6,9}){
            l.setBlock(o.offset(x,0,z),Blocks.DARK_OAK_FENCE.defaultBlockState(),2);
            l.setBlock(o.offset(x,1,z),Blocks.SPRUCE_PRESSURE_PLATE.defaultBlockState(),2);
            l.setBlock(o.offset(x,0,z+1),Blocks.SPRUCE_STAIRS.defaultBlockState(),2);
        }
        for(int x:new int[]{-4,3})for(int z:new int[]{4,8})
            l.setBlock(o.offset(x,2,z),Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true),2);
        l.setBlock(o.offset(-2,1,3),Blocks.LANTERN.defaultBlockState(),2);
        l.setBlock(board,Blocks.LECTERN.defaultBlockState().setValue(LecternBlock.FACING,Direction.NORTH),2);
        for(var pos:List.of(o,door)){
            var s=Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.SOUTH);
            l.setBlock(pos,s,2);l.setBlock(pos.above(),s.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),2);
        }
        var s=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.SOUTH);
        l.setBlock(bed,s,2);l.setBlock(bed.south(),s.setValue(BedBlock.PART,BedPart.HEAD),2);
        l.setBlock(chest,Blocks.CHEST.defaultBlockState(),2);
        Wards.bind(p,r,a,door);Wards.bind(p,r,a,bed);Wards.bind(p,r,a,chest);
        inn.room=a.id;r.inns.put(a.id,inn);
        say(p,inn.name+" · Вход "+o.toShortString());
    }
}
