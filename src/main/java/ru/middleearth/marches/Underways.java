package ru.middleearth.marches;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;

/** One georeferenced mine per 512-block cell. Every shaft and room is computed from the same entrance. */
final class Underways {
    static boolean place(FeaturePlaceContext<?> ctx,int cx,int cz) {
        int cellX=cx>>5,cellZ=cz>>5;
        long hash=net.minecraft.util.Mth.getSeed(cellX,317,cellZ);
        int ox=cellX*512+112+Math.floorMod(hash,256);
        int oz=cellZ*512+112+Math.floorMod(hash>>23,256);
        if(cx*16>ox+47 || cx*16+15<ox-47 || cz*16>oz+47 || cz*16+15<oz-47)return false;
        if(StaticMap.nearCity(ox-47,oz-47,ox+47,oz+47,24))return false;
        var world=ctx.level();
        var random=world.getLevel().getChunkSource().randomState();
        Direction entrance=Direction.from2DDataValue(Math.floorMod(hash>>11,4));
        int ex=entrance.getStepX(),ez=entrance.getStepZ(),style=Math.floorMod(hash>>19,3);
        int surface=ctx.chunkGenerator().getBaseHeight(ox+45*ex,oz+45*ez,Heightmap.Types.OCEAN_FLOOR_WG,world,random)-1;
        int sea=ctx.chunkGenerator().getSeaLevel();
        if(surface<sea+1 || surface<world.getMinBuildHeight()+48 || surface+6>=world.getMaxBuildHeight())return false;
        int floor=surface-39;
        var pos=new BlockPos.MutableBlockPos();
        for(int dx=0;dx<16;dx++)for(int dz=0;dz<16;dz++){
            int x=cx*16+dx,z=cz*16+dz;
            int u=(x-ox)*ex+(z-oz)*ez,v=(z-oz)*ex-(x-ox)*ez;
            boolean stair=u>=6 && u<=46 && Math.abs(v)<=2;
            boolean gallery=Math.abs(v)<=2 && u>=-36 && u<=6 || Math.abs(u)<=2 && Math.abs(v)<=32;
            boolean vault=Math.abs(u)<=8 && Math.abs(v)<=8;
            boolean archive=Math.abs(u)<=6 && Math.abs(v-25)<=6;
            boolean mine=Math.abs(u+27)<=7 && Math.abs(v)<=6;
            boolean grotto=u*u+(v+24)*(v+24)<=62;
            if(!stair && !gallery && !vault && !archive && !mine && !grotto)continue;
            int y=floor+(stair?Math.min(39,u-6):0);
            int head=vault?7:archive || mine || grotto?5:3;
            var pavement=grotto?Blocks.CALCITE:archive?Blocks.POLISHED_ANDESITE:Blocks.STONE_BRICKS;
            world.setBlock(pos.set(x,y-1,z),Blocks.STONE.defaultBlockState(),2);
            boolean pillar=vault && Math.abs(u)==6 && Math.abs(v)==6;
            boolean shelf=archive && Math.abs(u)==5 && Math.abs(v-25)<=4;
            boolean beam=mine && Math.abs(v)==5 && u%4==0;
            for(int h=0;h<=head+1;h++) {
                var block=h==0?pavement:h==head+1?(style==0?Blocks.TUFF_BRICKS:Blocks.DEEPSLATE_BRICKS):Blocks.AIR;
                if(h>0 && h<=head){
                    if(pillar)block=style==2?Blocks.POLISHED_BASALT:Blocks.CHISELED_STONE_BRICKS;
                    else if(archive && u==-3 && v==26 && h==1)block=Blocks.CHEST;
                    else if(archive && u==3 && v==27 && h==1)block=Blocks.LECTERN;
                    else if(grotto && u*u+(v+24)*(v+24)>34 && h==1 && style==1)block=Blocks.WATER;
                    else if(shelf && h<=3)block=Blocks.BOOKSHELF;
                    else if(beam)block=Blocks.STRIPPED_OAK_LOG;
                    else if(grotto && h==1 && Math.floorMod(x*7+z,13)==0)block=Blocks.AMETHYST_CLUSTER;
                    else if(mine && h==1 && Math.abs(v)==4)block=(u%5==0?Blocks.COPPER_ORE:Blocks.IRON_ORE);
                    else if(h==head && (u==0 || v==0) && Math.floorMod(u+v,7)==0)block=Blocks.SHROOMLIGHT;
                }
                if(!stair || u<41 || h==0)world.setBlock(pos.set(x,y+h,z),stair && u>6 && u<=45 && h==0
                        ?Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,entrance):mine && h==1 && v==0
                        ?Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE,ex==0?RailShape.NORTH_SOUTH:RailShape.EAST_WEST)
                        :block.defaultBlockState(),2);
                if(block==Blocks.CHEST && world.getBlockEntity(pos) instanceof RandomizableContainer chest)
                    chest.setLootTable(BuiltInLootTables.ABANDONED_MINESHAFT,net.minecraft.util.Mth.getSeed(x,y,z));
            }
            if(stair && u>=41) {
                int top=world.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z);
                for(int h=y+1;h<=Math.max(y+4,top);h++)world.setBlock(pos.set(x,h,z),Blocks.AIR.defaultBlockState(),2);
            }
        }
        return true;
    }
}
