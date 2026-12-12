package ru.middleearth.marches;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Workplaces.*;

final class GoodsDelivery {
    static BlockPos receiver(ServerLevel l,Town t,BlockPos market){
        if(t.warehouseY==Integer.MIN_VALUE)return safe(l,market)?market:null;
        var chest=new BlockPos(t.warehouseX,t.warehouseY,t.warehouseZ);
        if(!l.hasChunkAt(chest))return null;
        // In the first house the store is behind three beds. Receive at the outside
        // of the store wall so carriers do not have to cross an occupied bedroom.
        for(var p:new BlockPos[]{chest.west(2),chest.south(2),chest.north(),chest.east(),chest.south()})
            if(safe(l,p))return p;
        return null;
    }
    static void show(ServerLevel l,Mob mob,Parcel parcel){
        var particle=new ItemParticleOption(ParticleTypes.ITEM,new ItemStack(Marches.item(parcel.good().item)));
        l.sendParticles(particle,mob.getX(),mob.getY()+1.2,mob.getZ(),2,.1,.05,.1,.015);
    }
    static boolean accept(ServerLevel l,Town town,Parcel parcel){
        if(town.warehouseY==Integer.MIN_VALUE){
            town.add(parcel.good(),parcel.amount());return true;
        }
        var at=new BlockPos(town.warehouseX,town.warehouseY,town.warehouseZ);
        if(!l.hasChunkAt(at)||!(l.getBlockEntity(at) instanceof ChestBlockEntity chest)
                ||chest.getLootTable()!=null)return false;
        var stack=new ItemStack(Marches.item(parcel.good().item),parcel.amount());
        if(stack.isEmpty())return false;
        int empty=-1;
        for(int i=0;i<chest.getContainerSize();i++){
            var old=chest.getItem(i);
            if(old.isEmpty()){if(empty<0)empty=i;continue;}
            if(!ItemStack.isSameItemSameComponents(old,stack)||old.getCount()+stack.getCount()>chest.getMaxStackSize(stack))continue;
            chest.setItem(i,old.copyWithCount(old.getCount()+stack.getCount()));chest.setChanged();return true;
        }
        if(empty<0)return false;
        chest.setItem(empty,stack);chest.setChanged();return true;
    }
}
