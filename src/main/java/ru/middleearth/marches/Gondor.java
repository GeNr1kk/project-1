package ru.middleearth.marches;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static ru.middleearth.marches.GondorPlan.*;

final class Gondor {
    static final ResourceKey<Level> KEY=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse("marches:gondor"));
    static final ResourceKey<Level> ARDA=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse("marches:arda"));
    static final ResourceKey<Level> WEST=ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse("marches:westlands"));
    static final String TAG="arda_home";
    // One assignment per address, even while its resident's chunk is unloaded.
    static final class Roster extends net.minecraft.world.level.saveddata.SavedData {
        final java.util.Set<Long> occupied=new java.util.HashSet<>();
        static Roster read(net.minecraft.nbt.CompoundTag tag,net.minecraft.core.HolderLookup.Provider lookup){
            var data=new Roster();
            for(long address:tag.getLongArray("homes"))data.occupied.add(address);
            return data;
        }
        @Override public net.minecraft.nbt.CompoundTag save(net.minecraft.nbt.CompoundTag tag,net.minecraft.core.HolderLookup.Provider lookup){
            tag.putLongArray("homes",occupied.stream().mapToLong(Long::longValue).toArray());
            return tag;
        }
    }
    static int gallery(ServerPlayer p){
        var l=p.server.getLevel(WEST);
        if(l==null)return 0;
        l.getChunk(63,63);
        if(!l.getBlockState(new BlockPos(1008,90,1022)).is(net.minecraft.world.level.block.Blocks.STONE_BRICKS))return 0;
        p.stopRiding();p.teleportTo(l,1008.5,91,1022.5,180,0);p.fallDistance=0;
        p.sendSystemMessage(Component.literal("36 жилищ · 6 рядов с запада на восток, шаг 32 блока. Следующий ряд к югу."));
        return 1;
    }
    static int visit(ServerPlayer p,ResourceKey<Level> key){
        var l=p.server.getLevel(key);
        if(l==null){p.sendSystemMessage(Component.literal("Для испытания нужен набор данных Arda в отдельном мире."));return 0;}
        l.getChunk(0,0);
        if(!l.getBlockState(new BlockPos(0,Y,0)).isSolidRender(l,new BlockPos(0,Y,0)))return 0;
        p.stopRiding();p.teleportTo(l,.5,Y+1,.5,90,0);p.fallDistance=0;
        p.sendSystemMessage(Component.literal("Гондор · На западе Белый город, на востоке мост и две деревни. Таверна у дороги."));
        return 1;
    }
    static void tick(ServerTickEvent.Post event){
        var server=event.getServer();
        if(server.getTickCount()%40!=0)return;
        settle(server.getLevel(KEY));
        settle(server.getLevel(ARDA));
        settle(server.getLevel(WEST));
    }
    private static void settle(net.minecraft.server.level.ServerLevel l){
        if(l==null||l.players().isEmpty())return;
        var roster=l.getDataStorage().computeIfAbsent(new Roster.Factory<>(Roster::new,Roster::read),"arda_roster");
        if(roster.occupied.size()>=ADDRESSES)return;
        var plan=new GondorPlan(l.getSeed());
        for(var h:plan.homes){
            var pos=new BlockPos(h.x(),Y+1,h.z());
            if(roster.occupied.contains(pos.asLong())||!l.hasChunkAt(pos)||l.getNearestPlayer(h.x(),Y+1,h.z(),52,false)==null)continue;
            var id=java.util.UUID.nameUUIDFromBytes(("arda:"+h.x()+":"+h.z()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if(l.getEntity(id)!=null||!l.getBlockState(pos.below()).is(net.minecraft.world.level.block.Blocks.OAK_PLANKS)
                ||!l.getBlockState(pos).isAir()||!l.getBlockState(pos.above()).isAir())continue;
            var type=EntityType.byString("lotr:gondor_"+h.job()).orElse(null);
            if(type==null||!(type.create(l) instanceof Mob m))continue;
            m.setUUID(id);m.setPersistenceRequired();m.moveTo(h.x()+.5,Y+1,h.z()+.5,0,0);
            m.restrictTo(pos,5);m.getPersistentData().putString(TAG,h.job());
            if(h.district()==3)m.setCustomName(Component.literal("Хозяин «Семёрки звёзд»"));
            if(l.addFreshEntity(m)){roster.occupied.add(pos.asLong());roster.setDirty();}
        }
    }
    static void serve(PlayerInteractEvent.EntityInteract e){
        if(!(e.getEntity() instanceof ServerPlayer p)||(!p.level().dimension().equals(KEY)&&!p.level().dimension().equals(ARDA)&&!p.level().dimension().equals(WEST))
            ||!e.getTarget().getPersistentData().getString(TAG).equals("bartender"))return;
        e.setCanceled(true);e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        if(e.getHand()!=net.minecraft.world.InteractionHand.MAIN_HAND||p.distanceToSqr(e.getTarget())>36||!p.hasLineOfSight(e.getTarget()))return;
        if(p.getMainHandItem().is(Items.WHEAT)&&p.getMainHandItem().getCount()>=3){
            p.getMainHandItem().shrink(3);
            MarketCommands.give(p,Items.BREAD,1);
            p.sendSystemMessage(Component.literal("Хозяин испёк для вас хлеб."));
        }else p.sendSystemMessage(Component.literal("Принесите в руке 3 пшеницы. Поля за деревнями, к востоку от моста."));
    }
}
