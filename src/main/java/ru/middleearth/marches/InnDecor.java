package ru.middleearth.marches;

import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredRegister;

final class InnDecor {
    static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks("marches");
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
