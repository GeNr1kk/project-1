package ru.middleearth.marches;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** The source is the installed LOTR map. Preserve authored air and KEEP as distinct values. */
public final class NativeDistrict {
    private static final ConcurrentHashMap<String,List<BlockState>> palettes=new ConcurrentHashMap<>();
    public static void finish(WorldGenLevel world,int cx,int cz) {
        var nativeCity=lotr.modern.world.genst.b.V(cx,cz);
        if(nativeCity!=null) {
            var part=nativeCity.Z(cx,cz);
            if(part!=null) {
                var palette=palettes.computeIfAbsent(nativeCity.afb,id->nativeCity.ym().stream()
                        .map(key->key.equals("lotr:keep|0")?null:lotr.modern.world.genst.c.cw(key)).toList());
                paint(world,cx,cz,part.y0(),part.y1(),palette,index->Short.toUnsignedInt(part.blocks()[index]),false);
            }
        }
        if(lotr.modern.world.l.R(cx,cz)) {
            byte[] blocks=lotr.modern.world.l.S(cx-(lotr.modern.world.l.acu>>4),cz-(lotr.modern.world.l.acv>>4));
            if(blocks!=null && blocks.length==131072)
                paint(world,cx,cz,64,319,lotr.modern.world.l.ym(),i->(blocks[i*2]&255)<<8 | blocks[i*2+1]&255,true);
        }
    }
    private static void paint(WorldGenLevel world,int cx,int cz,int low,int high,List<BlockState> palette,
                              java.util.function.IntUnaryOperator index,boolean minas) {
        var pos=new BlockPos.MutableBlockPos();
        for(int dz=0;dz<16;dz++) for(int dx=0;dx<16;dx++) {
            int x=cx*16+dx,z=cz*16+dz,column=dz*16+dx;
            if(minas && lotr.modern.world.a.B(x,z)<1)continue;
            int roof=Math.min(high,world.getMaxBuildHeight()-1);
            boolean fixtureColumn=Math.floorMod(x,7)==3 && Math.floorMod(z,7)==3;
            for(int y=Math.max(low,world.getMinBuildHeight());y<=roof;y++){
                int i=(y-low)*256+column;
                var expected=palette.get(index.applyAsInt(i));
                if(expected==null)continue;
                if(fixtureColumn && expected.isAir() && y>=low+1 && y<=roof-4) {
                    var below=palette.get(index.applyAsInt(i-256));
                    if(below!=null && interiorFloor(below) && sheltered(palette,index,i,roof-y)) {
                        int choice=Math.floorMod(x/7+z/7+y,6);
                        expected=switch(choice) {
                            case 0 -> Blocks.LECTERN.defaultBlockState();case 1 -> Blocks.CARTOGRAPHY_TABLE.defaultBlockState();
                            case 2 -> Blocks.BARREL.defaultBlockState();case 3 -> Blocks.LANTERN.defaultBlockState();
                            case 4 -> Blocks.BOOKSHELF.defaultBlockState();default -> Blocks.LOOM.defaultBlockState();};
                    }
                }
                pos.set(x,y,z);
                if(world.getBlockState(pos)!=expected)world.setBlock(pos,expected,18);
            }
        }
    }
    private static boolean interiorFloor(BlockState floor) {
        return floor.is(net.minecraft.tags.BlockTags.PLANKS) || floor.is(Blocks.POLISHED_ANDESITE) || floor.is(Blocks.SMOOTH_STONE);
    }
    private static boolean sheltered(List<BlockState> palette,java.util.function.IntUnaryOperator index,int i,int room) {
        for(int h=1;h<=Math.min(room,7);h++){
            var state=palette.get(index.applyAsInt(i+256*h));
            if(state==null)return false;
            if(!state.isAir())return h>=3 && !state.is(net.minecraft.tags.BlockTags.LEAVES) && !state.liquid();
        }
        return false;
    }
}
