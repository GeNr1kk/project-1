package ru.middleearth.marches;

import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredRegister;

final class InnDecor {
    static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("marches");
    static final Supplier<Block> DESK=part("trail_desk",0,false),PACKS=part("exile_bundles",0,false);
    static final Supplier<Block> CART=part("waycart",0,false),BROKEN=part("broken_cart",0,false);
    record Paving(Supplier<Block> full,Supplier<Block> slab){}
    static final Paving EARTH=paving("waystone"),KING=paving("kingstone"),DARK=paving("blackstone_road");
    private static Paving paving(String id){
        return new Paving(BLOCKS.register(id,()->new Block(BlockBehaviour.Properties.of().strength(1.5f))),
            BLOCKS.register(id+"_slab",()->new net.minecraft.world.level.block.SlabBlock(BlockBehaviour.Properties.of().strength(1.5f))));
    }
    static final Supplier<Block> BOARD=part("wayboard",9,false), BOARD_EAST=part("wayboard_east",9,false);
    static final Supplier<Block> WINDOW=part("inn_lattice",14,true);
    static final Supplier<Block> SIGN=part("inn_tankard",6,false);
    static final Supplier<Block> HORSE=part("inn_steed",2,false);
    static final Supplier<Block> TREE=part("inn_tree",2,false);
    static final Supplier<Block> KNOT=part("inn_knot",4,true);

    private static Supplier<Block> part(String name,int light,boolean solid){
        return BLOCKS.register(name,()->{
            var props=BlockBehaviour.Properties.of().strength(2).noOcclusion().lightLevel(s->light);
            return new Block(solid?props:props.noCollission());
        });
    }
}
