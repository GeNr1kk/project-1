package ru.middleearth.marches.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="lotr.modern.world.genst.c",remap=false)
abstract class LegacyPalette {
    @Inject(method="cx",at=@At("RETURN"),cancellable=true)
    private static void restoreMaterial(String key,CallbackInfoReturnable<BlockState> result) {
        var state=result.getReturnValue();
        if(state==null)return; // Native KEEP mask.
        if(state.hasProperty(LeavesBlock.PERSISTENT)){
            result.setReturnValue(state.setValue(LeavesBlock.PERSISTENT,true));return;
        }
        if(!state.isAir() || key.startsWith("minecraft:air|"))return;
        String[] pair=key.split("\\|",2);
        int meta=pair.length==2?Integer.parseInt(pair[1]):0;
        var id=ResourceLocation.tryParse(pair[0]);
        Block block=id==null?Blocks.AIR:BuiltInRegistries.BLOCK.getOptional(id).orElse(Blocks.AIR);
        if(pair[0].startsWith("lotr:tile.dwarvenDoor"))block=Blocks.DARK_OAK_FENCE_GATE;
        if(pair[0].equals("lotr:tile.signCarvedIthildin"))block=Blocks.CHISELED_DEEPSLATE;
        if(block==Blocks.AIR)return;
        state=block.defaultBlockState();
        if(block==Blocks.DARK_OAK_FENCE_GATE)state=state.setValue(FenceGateBlock.FACING,Direction.from2DDataValue(meta&3));
        if(block==Blocks.RAIL)state=state.setValue(RailBlock.SHAPE,RailShape.values()[meta%10]);
        if(block==Blocks.IRON_DOOR) {
            state=state.setValue(DoorBlock.HALF,(meta&8)==0?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER);
            if((meta&8)==0)state=state.setValue(DoorBlock.FACING,Direction.from2DDataValue((meta+3)&3)).setValue(DoorBlock.OPEN,(meta&4)!=0);
            else state=state.setValue(DoorBlock.HINGE,(meta&1)==0?DoorHingeSide.LEFT:DoorHingeSide.RIGHT);
        }
        if(block==Blocks.TRAPPED_CHEST)state=state.setValue(ChestBlock.FACING,Direction.from3DDataValue(meta));
        if(block==Blocks.HOPPER)state=state.setValue(HopperBlock.FACING,Direction.from3DDataValue(meta&7)).setValue(HopperBlock.ENABLED,(meta&8)==0);
        if(block==Blocks.PISTON)state=state.setValue(DirectionalBlock.FACING,Direction.from3DDataValue(meta&7));
        if(block==Blocks.COCOA)state=state.setValue(CocoaBlock.FACING,Direction.from2DDataValue(meta&3)).setValue(CocoaBlock.AGE,Math.min(2,meta>>2));
        result.setReturnValue(state);
    }
}
