package ru.middleearth.marches;

import net.minecraft.core.*;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.levelgen.feature.*;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import static net.minecraft.world.level.block.Blocks.*;
import static ru.middleearth.marches.GondorPlan.*;

public final class GondorFeature extends Feature<NoneFeatureConfiguration> {
    public GondorFeature(){super(NoneFeatureConfiguration.CODEC);}
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx){
        var world=ctx.level();
        boolean west=world.getLevel().dimension().equals(Gondor.WEST);
        boolean wide=west||world.getLevel().dimension().equals(Gondor.ARDA);
        if(!wide&&!world.getLevel().dimension().equals(Gondor.KEY))return false;
        var plan=new GondorPlan(world.getSeed());
        int x0=ctx.origin().getX()&~15,z0=ctx.origin().getZ()&~15;
        var relief=wide?new ArdaRelief(plan,x0,z0):null;
        var plot=west?ArdaHomes.plot(x0,z0,plan,relief):null;
        var trees=west&&plot==null?ForestCanopy.candidates(plan,x0,z0,relief):java.util.List.<ForestCanopy.Root>of();
        if(west)Westlands.biomes(world,x0,z0);
        var local=plan.homes.stream().filter(h->Math.abs(h.x()-x0-8)<=20&&Math.abs(h.z()-z0-8)<=20).toList();
        for(int x=x0;x<x0+16;x++)for(int z=z0;z<z0+16;z++){
            var c=new Column(world,x,z);
            if(west){
                if(!Westlands.inside(x,z)){
                    if(Westlands.edge(x,z))for(int i=-63;i<320;i++)c.put(i,BARRIER);
                    continue;
                }
                int h=relief.height(x,z,true);
                Westlands.underground(c,plan,h);
                if(Math.max(Math.abs(x),Math.abs(z))>=190){
                    Westlands.surface(c,plan,h,plot,trees);
                    continue;
                }
            }
            if(wide&&Math.max(Math.abs(x),Math.abs(z))>=190){
                int h=relief.height(x,z);
                boolean ash=ArdaRelief.ash(x,z),dry=ArdaRelief.desert(x,z),cold=ArdaRelief.ice(x,z);
                int snow=(cold?78:160)+plan.noise(x>>3,z>>3,8);
                Block surface=h<67?GRAVEL:h<=70?SAND:ash?BLACKSTONE:h>=snow?SNOW_BLOCK:
                    h>=128?STONE:dry?SAND:GRASS_BLOCK;
                for(int i=ArdaRelief.BASE;i<h;i++)c.put(i,i<h-3?STONE:surface==SAND?SANDSTONE:surface==GRASS_BLOCK?DIRT:STONE);
                c.put(h,surface);
                for(int i=h+1;i<=ArdaRelief.SEA;i++)c.put(i,cold&&i==ArdaRelief.SEA?ICE:WATER);
                if(surface==GRASS_BLOCK&&plan.noise(x,z,13)==0)c.put(h+1,SHORT_GRASS);
                continue;
            }
            int y=plan.height(x,z),r=Math.abs(x-plan.river(z));
            for(int i=west?y-3:wide?ArdaRelief.BASE:55;i<y;i++)c.put(i,i<y-3?STONE:DIRT);
            c.put(y,r<=10?GRAVEL:y>119?SNOW_BLOCK:y>98?STONE:GRASS_BLOCK);
            if(r<=10)for(int i=y+1;i<=68;i++)c.put(i,WATER);
            if(plan.bridge(x,z)){
                int edge=Math.abs(z);
                if(edge==4&&Math.floorMod(x-45,8)==0)for(int i=y+1;i<Y;i++)c.put(i,STONE_BRICKS);
                c.put(Y,edge==4?POLISHED_ANDESITE:STONE_BRICKS);
                if(edge==4){c.put(Y+1,STONE_BRICK_WALL);if((x-45)%8==0)c.put(Y+2,LANTERN);}
                continue;
            }
            if(plan.road(x,z)){
                c.put(Y,plan.noise(x,z,5)==0?ANDESITE:COBBLESTONE);
                continue;
            }
            int wall=Math.max(Math.abs(x+145),Math.abs(z));
            if(wall>=37&&wall<=39){
                boolean tower=Math.abs(x+145)>=35&&Math.abs(z)>=35||x>=-108&&Math.abs(z)<=7;
                int top=tower?13:8;
                for(int i=0;i<=top;i++)c.put(Y+i,i==0||i==top?STONE_BRICKS:CALCITE);
                if((x+z)%2==0)c.put(Y+top+1,STONE_BRICKS);
                continue;
            }
            if(plan.field(x,z)){
                if((x-154)%8==4)c.put(Y,WATER);
                else{c.put(Y,FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7));
                    c.put(Y+1,WHEAT.defaultBlockState().setValue(CropBlock.AGE,7));}
                continue;
            }
            boolean built=false;
            for(var h:local){
                int u=h.across(x,z),v=h.along(x,z);
                if(h.near(x,z)){c.house(h,u,v);built=true;break;}
                if(Math.abs(u)<=1&&v>h.d()&&v<=13){c.put(Y,STONE_BRICKS);built=true;break;}
            }
            if(built)continue;
            if(wall<37&&Math.abs(z)>=26&&Math.abs(x+145)<=24){
                int q=Math.abs(x+145);
                if(q<=19&&Math.abs(z)<=35){
                    int top=(q<=3?21:q>=16?13:9);
                    if(Math.abs(z)==26&&q<=2){
                        c.put(Y,SMOOTH_STONE);
                        for(int i=6;i<top;i++)c.put(Y+i,CALCITE);
                    }
                    else if(Math.abs(z)==26||Math.abs(z)==35||q==19||((q==3||q==16)&&Math.abs(z)!=30)){
                        for(int i=0;i<top;i++)c.put(Y+i,i%5==0?STONE_BRICKS:CALCITE);
                    }else {
                        c.put(Y,SMOOTH_STONE);
                        if((q==1||q==12)&&Math.abs(z)==32){c.put(Y+1,STONE_BRICKS);c.put(Y+2,LANTERN);}
                    }
                    c.put(Y+top,DEEPSLATE_TILES);
                }
                continue;
            }
            if(y>Y-10&&y<98&&r>18&&wall>49&&Math.abs(z)>34&&Math.abs(x-128)>50){
                int ax=x&~7,az=z&~7;
                int a=ax+2+plan.noise(ax,az,4),b=az+2+plan.noise(az,ax,4);
                int spread=Math.max(Math.abs(x-a),Math.abs(z-b)),base=plan.height(a,b);
                if(spread<=2&&plan.noise(ax+1,az,6)==0&&Math.abs(base-y)<=2){
                    if(spread==0)for(int i=1;i<=5;i++)c.put(base+i,OAK_LOG);
                    for(int i=spread==0?6:4;i<=7-spread;i++)c.put(base+i,OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT,true));
                }else if(plan.noise(x,z,9)==0)c.put(y+1,SHORT_GRASS);
            }
        }
        return true;
    }
    record Column(WorldGenLevel level,int x,int z){
        void put(int y,Block b){put(y,b.defaultBlockState());}
        void put(int y,BlockState s){level.setBlock(new BlockPos(x,y,z),s,2);}
        void house(Home h,int u,int v){
            int w=h.w(),d=h.d(),a=Math.abs(u),b=Math.abs(v);
            var facing=Direction.fromDelta(h.dx(),0,h.dz());
            boolean inn=h.district()==3;
            int eaves=inn?7:5;
            if(a<=w&&b<=d){
                put(Y,OAK_PLANKS);
                if(a==w||b==d){
                    for(int i=1;i<=eaves;i++){
                        if(u==0&&v==d&&i<=2){
                            put(Y+i,SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,facing)
                                .setValue(DoorBlock.HALF,i==1?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER));
                        }else if(a==w&&b==d||i==eaves)put(Y+i,STRIPPED_DARK_OAK_WOOD);
                        else if((i==2||i==3)&&(a==w?b==2:a==3))put(Y+i,GLASS);
                        else put(Y+i,h.district()==0?CALCITE:WHITE_TERRACOTTA);
                    }
                }else{
                    if(u==-w+2&&(v==-d+1||v==-d+2))
                        put(Y+1,BLUE_BED.defaultBlockState().setValue(BedBlock.FACING,facing.getOpposite())
                            .setValue(BedBlock.PART,v==-d+1?BedPart.HEAD:BedPart.FOOT));
                    if(u==w-1&&v==-d+1)put(Y+1,switch(h.job()){
                        case "baker"->SMOKER;case "farmer"->COMPOSTER;case "blacksmith"->SMITHING_TABLE;
                        case "mason"->STONECUTTER;case "soldier"->FLETCHING_TABLE;default->CRAFTING_TABLE;});
                    if(u==w-1&&v==-d+2)put(Y+1,BARREL);
                    if(u==-w+1&&v==d-1){put(Y+1,BOOKSHELF);put(Y+2,LANTERN);}
                    if(inn&&a>=3&&a<=6&&b<=4&&b%4==0){
                        put(Y+1,SPRUCE_PLANKS);if(a==4)put(Y+2,LANTERN);
                    }
                    if(a==0&&v==0)put(Y+eaves,LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
                }
                put(Y+eaves+1,SPRUCE_PLANKS);
            }else if(a<=1&&v>d)put(Y,STONE_BRICKS);
            int peak=(w+1-a)/2;
            for(int i=0;i<=peak;i++)if(i==peak||b==d)put(Y+eaves+1+i,i==peak?DEEPSLATE_TILES:CALCITE);
        }
    }
}
