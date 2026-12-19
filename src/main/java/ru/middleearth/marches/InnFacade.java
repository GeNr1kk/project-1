package ru.middleearth.marches;

import net.minecraft.world.level.block.*;
import net.minecraft.core.Direction;
import static net.minecraft.core.Direction.UP;
import static net.minecraft.core.Direction.EAST;
import static net.minecraft.core.Direction.WEST;
import static net.minecraft.core.Direction.SOUTH;
import static net.minecraft.world.level.block.Blocks.*;
import static ru.middleearth.marches.SettlementAtlas.Style.*;
import static ru.middleearth.marches.InnDecor.*;

final class InnFacade {
    private final GreatInn inn;
    private final Block post,wall,base,tiles;
    private final boolean north,horse,white,dwarf;
    private static final int[] SIDES={-1,1};
    InnFacade(GreatInn inn){
        this.inn=inn;
        north=inn.style()==NORTH;horse=inn.style()==ROHAN;
        white=inn.style()==GONDOR;dwarf=inn.style()==DWARVEN;
        post=white?QUARTZ_PILLAR:dwarf?POLISHED_BASALT:DARK_OAK_LOG;
        wall=white?CALCITE:dwarf?DEEPSLATE_BRICKS:horse?STRIPPED_SPRUCE_WOOD:STRIPPED_BIRCH_WOOD;
        base=dwarf?POLISHED_BLACKSTONE_BRICKS:white?QUARTZ_BRICKS:STONE_BRICKS;
        tiles=dwarf?DEEPSLATE_TILES:horse?HAY_BLOCK:DEEPSLATE_BRICKS;
    }
    void b(int x,int y,int z,Block block){inn.put(x,y,z,block);}
    void pillar(int x,int z,int from,int to,Block block){
        for(int y=from;y<=to;y++)b(x,y,z,block);
    }
    void beam(int left,int right,int y,int z,Block block){
        for(int x=left;x<=right;x++)b(x,y,z,block);
    }
    void build(){
        // Surveyed prism x -13..13, z -9..15. Footings stop at the first solid support.
        for(int x=-12;x<=12;x++)for(int z=-8;z<=14;z++){
            int a=Math.abs(x);
            if(z>=0&&a<=8)continue;
            int floor=-1;
            if(z<=-6&&a<=2){
                var at=inn.origin().offset(x,0,z);
                int low=-1;
                while(low>=-4&&!inn.level().getBlockState(at.above(low)).isFaceSturdy(inn.level(),at.above(low),UP))low--;
                floor=Math.max(low+1,-1-(-6-z));
                if(floor>=0)continue;
            }else if(z<-6&&a>2)continue;
            for(int y=floor-1;y>=-4;y--){
                var p=inn.origin().offset(x,y,z);
                if(inn.level().getBlockState(p).isFaceSturdy(inn.level(),p,UP))break;
                b(x,y,z,base);
            }
            if(z<=-6&&a<=2)inn.stairs(x,floor,z,white?QUARTZ_STAIRS:STONE_BRICK_STAIRS,SOUTH);
            else b(x,floor,z,z< -2||white||dwarf?base:SPRUCE_PLANKS);
            pillar(x,z,0,3,AIR);
        }
        // The front bays extend the common room. The rear wing contains both bedroom levels.
        for(int x=-12;x<=12;x++){
            int a=Math.abs(x);
            for(int z=-2;z<=14;z++){
                if(a<=8&&z>0)continue;
                if(z==0&&a<8){
                    pillar(x,z,0,3,AIR);pillar(x,z,5,7,AIR);
                    if(a==2||a==7)pillar(x,z,0,8,post);
                    continue;
                }
                boolean side=a==12||z==14;
                if(side)for(int y=0;y<=8;y++)
                    b(x,y,z,y==0?base:y==4||y==8||z%4==0?post:
                        z%2!=0&&(y==1||y==2||y==6||y==7)?inn.house().glass():wall);
                if(z<=0||a>8)b(x,4,z,post);
                if(a>8)b(x,8,z,post);
                if(a==10&&z>=0&&z%4==0){
                    b(x,0,z,BARREL);b(x,1,z,LANTERN);
                    b(x,5,z,BOOKSHELF);b(x,6,z,LANTERN);
                }
            }
            for(int y=0;y<=8;y++){
                boolean frame=a==2||a==6||a==10||a==12;
                boolean light=a==4||a==5||a==8||a==9||a==11||a<=1;
                b(x,y,-2,y==0?base:frame||y==4||y==8?post:
                    light&&(y==1||y==2||y==6||y==7)?WINDOW.get():wall);
            }
            if(a<=1){
                pillar(x,-2,0,2,AIR);
                pillar(x,-2,5,7,white?AIR:WINDOW.get());
                for(int z=-5;z<0;z++)b(x,0,z,inn.rug());
            }
        }
        // Open the side rooms to the ground floor and the two gallery landings.
        for(int s:SIDES){
            for(int z:new int[]{2,11})pillar(s*8,z,0,2,AIR);
            if(!horse)pillar(s*8,8,5,7,AIR);
            for(int z=1;z<=6;z++)for(int x=5;x<=6;x++)b(-x,12,z,tiles);
        }

        // Close the front gallery under the sloping roofs, keeping both stair flights clear.
        for(int x=-8;x<=8;x++)for(int z=-2;z<=6;z++){
            if(z>=2&&z<=6&&x>=-6&&x<=-5)continue;
            if(z<0||z>0&&z<6)b(x,8,z,post);
        }
        if(horse)rohan();
        else if(white)gondor();
        else if(dwarf)dwarves();
        else northern();
        entry();
        yard();
    }
    void entry(){
        for(int s:SIDES){
            int x=2*s;
            pillar(x,-4,0,4,post);
            b(x,0,-4,base);b(x,1,-4,base);
            b(x,3,-5,post);inn.lamp(x,2,-5);
        }
        if(north||horse){
            for(int z=-6;z<=-3;z++)for(int x=-4;x<=4;x++){
                int y=7-Math.abs(x);
                if(z==-5&&y>=4)pillar(x,z,4,y,x==0?post:SPRUCE_PLANKS);
                if(x==0)b(x,y,z,DARK_OAK_PLANKS);
                else inn.stairs(x,y,z,z==-6?DARK_OAK_STAIRS:DEEPSLATE_TILE_STAIRS,x<0?EAST:WEST);
            }
            b(0,5,-6,post);inn.lamp(0,4,-6);
        }
        beam(-1,1,3,-2,post);
        beam(-1,1,2,0,post);
        for(int s:SIDES){
            b(s,0,-2,AIR);
            var door=SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,SOUTH)
                .setValue(DoorBlock.OPEN,true).setValue(DoorBlock.HINGE,s==1?
                    net.minecraft.world.level.block.state.properties.DoorHingeSide.LEFT:
                    net.minecraft.world.level.block.state.properties.DoorHingeSide.RIGHT);
            var pos=inn.origin().offset(s,0,-2);
            inn.level().setBlock(pos,door,2);
            inn.level().setBlock(pos.above(),door.setValue(DoorBlock.HALF,net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER),2);
        }
    }
    void yard(){
        for(int s:SIDES){
            for(int x=6;x<=8;x++){
                b(x*s,0,-5,x==7?BARREL:SPRUCE_PLANKS);
                inn.stairs(x*s,0,-6,SPRUCE_STAIRS,Direction.NORTH);
            }
            b(7*s,1,-5,LANTERN);b(8*s,1,-5,FLOWER_POT);
            b(11*s,0,-6,BARREL);b(11*s,1,-6,LANTERN);
            if(!dwarf){b(3*s,0,-6,base);b(3*s,1,-6,LANTERN);}
        }
        int sign=white?-10:10;
        pillar(sign,-6,0,5,post);
        beam(sign-2,sign+2,5,-6,post);
        for(int z=-8;z<=-6;z++)b(sign,5,z,post);
        beam(sign-1,sign+1,5,-8,post);b(sign,3,-8,SIGN.get());
    }
    void northern(){
        for(int z=-3;z<=15;z++){
            int y=9+Math.min(6,Math.min(z+3,15-z));
            for(int x=-13;x<=13;x++){
                if(Math.abs(x)<=8&&z>=6)continue;
                if(Math.abs(x)==12&&y>9)pillar(x,z,9,y-1,wall);
                if(z==-3||z==15||z==6)b(x,y,z,DEEPSLATE_TILES);
                else inn.stairs(x,y,z,DEEPSLATE_TILE_STAIRS,z<6?SOUTH:Direction.NORTH);
            }
        }
        for(int s:SIDES){
            for(int x=1;x<=12;x++){
                b(x*s,4,-3,post);b(x*s,4,-4,post);
                if(x>2)inn.rail(x*s,5,-4);
                if(x==3||x==7||x==11){
                    pillar(s*x,-3,0,8,post);
                    b(s*x,3,-4,post);inn.lamp(s*x,2,-4);
                }else if(x>=4){
                    b(s*x,4,-5,SPRUCE_PLANKS);
                    b(s*x,5,-5,x%3==0?POTTED_CORNFLOWER:x%2==0?POTTED_POPPY:POTTED_OXEYE_DAISY);
                    if(x%3==0){b(s*x,6,-4,post);inn.lamp(s*x,5,-4);}
                    b(s*x,0,-3,COMPOSTER);b(s*x,1,-3,FLOWERING_AZALEA);
                }
            }
            int mid=s*7;
            for(int d=-5;d<=5;d++){
                int peak=14-Math.abs(d);
                int x=mid+d;
                for(int z=-5;z<=2;z++){
                    if(z==-4){
                        pillar(x,z,8,peak-1,wall);
                        b(x,8,z,post);
                        if(d==0||Math.abs(d)==3)pillar(x,z,9,peak-1,post);
                        if(Math.abs(d)==1||Math.abs(d)==2){
                            pillar(x,z,9,10,WINDOW.get());b(x,11,z,post);
                            b(x,8,-5,SPRUCE_PLANKS);b(x,9,-5,d%2==0?POTTED_RED_TULIP:POTTED_FERN);
                        }
                    }
                    if(d==0)b(x,peak,z,DEEPSLATE_TILES);
                    else inn.stairs(x,peak,z,z==-5?DARK_OAK_STAIRS:DEEPSLATE_TILE_STAIRS,d<0?EAST:WEST);
                }
            }
            b(mid,12,-5,post);inn.lamp(mid,11,-5);
        }
        for(int x=-1;x<=1;x++)for(int z=-4;z<=-3;z++)b(x,4,z,post);
        for(int x=-11;x<=-10;x++)for(int z=3;z<=4;z++){
            pillar(x,z,8,15,STONE_BRICKS);b(x,16,z,CHISELED_STONE_BRICKS);
        }
        b(-11,17,4,CAMPFIRE);
    }
    void rohan(){
        for(int x=-13;x<=13;x++){
            int a=Math.abs(x),peak=16-Math.min(a,9);
            if(a>=9)peak=7-(a-9)/2;
            for(int z=-4;z<=15;z++){
                if(z>=6&&a<=8){
                    if(a<=2)b(x,16-a,z,a==0?SPRUCE_PLANKS:HAY_BLOCK);
                    continue;
                }
                if(z>=1&&x<=-5&&x>=-6){
                    b(x,12,z,HAY_BLOCK);
                    continue;
                }
                if(a<=8&&z==-3){
                    pillar(x,z,8,peak-1,a%3==0?post:STRIPPED_SPRUCE_WOOD);
                    if(a<=1||a==4)pillar(x,z,9,11,WINDOW.get());
                    if(a<6)b(x,12,z,post);
                }
                if(a>8&&z>=-2)pillar(x,z,peak+1,12,AIR);
                if(z==-4&&a>0)inn.stairs(x,peak,z,DARK_OAK_STAIRS,x<0?EAST:WEST);
                else b(x,peak,z,a==0||z==15||z==1||z==10?SPRUCE_PLANKS:HAY_BLOCK);
                if(a>0&&a<9&&z<0)b(x,peak-1,z,SPRUCE_PLANKS);
            }
        }
        for(int s:SIDES){
            for(int x:new int[]{3,6,8}){
                pillar(s*x,-4,0,15-x,post);pillar(s*x,-4,0,1,STONE_BRICKS);
                b(s*x,4,-5,post);inn.lamp(s*x,3,-5);
            }
            for(int n=0;n<=3;n++)b(s*n,15+n,-5,OAK_LOG);
            b(3*s,17,-5,STRIPPED_OAK_LOG);b(4*s,17,-5,OAK_STAIRS);
            b(5*s,7,-5,HORSE.get());
            for(int z=-2;z<=12;z++){
                for(int x=9;x<=12;x++){
                    pillar(s*x,z,0,4,AIR);
                    if(z%4==0&&x==12)pillar(s*x,z,0,4,post);
                    else if(x==12&&z%4!=1)inn.rail(s*x,0,z);
                    if(x==9&&z%4==1)b(s*x,0,z,HAY_BLOCK);
                }
            }
            pillar(12*s,-3,0,4,post);
            b(s*11,0,-2,HAY_BLOCK);b(s*11,1,-2,HAY_BLOCK);
            b(s*10,0,-2,WATER_CAULDRON);
            inn.lamp(10*s,5,-3);
        }
    }
    void gondor(){
        for(int x=-13;x<=13;x++){
            for(int z=-3;z<=15;z++){
                int a=Math.abs(x);
                int h=9+Math.min(4,Math.min(13-a,Math.min(z+3,15-z)));
                if(z>=6&&a<=8)continue;
                if(a<=12&&z>=-2&&z<=14){
                    if(a==12||z==-2||z==14)pillar(x,z,8,h-1,QUARTZ_BRICKS);
                }
                b(x,h,z,DEEPSLATE_TILES);
            }
            if(Math.abs(x)<=12){
                for(int z=-5;z<=-3;z++)b(x,4,z,QUARTZ_BRICKS);
                b(x,5,-5,x%3==0?CHISELED_QUARTZ_BLOCK:QUARTZ_SLAB);
                if(x%3==0)b(x,6,-5,LANTERN);
                if(Math.abs(x)>2&&x%3!=0){
                    b(x,5,-4,GRASS_BLOCK);
                    b(x,6,-4,x%2==0?FLOWERING_AZALEA:BLUE_ORCHID);
                }
            }
        }
        for(int x:new int[]{-12,-7,-2,2,7,12}){
            pillar(x,-5,0,3,QUARTZ_PILLAR);b(x,0,-5,CHISELED_QUARTZ_BLOCK);
            for(int d:SIDES)b(x+d,3,-5,QUARTZ_BRICKS);
            b(x,4,-6,QUARTZ_BRICKS);inn.lamp(x,3,-6);
        }
        for(int x:new int[]{3,11})b(x,3,-6,TREE.get());
        for(int x=4;x<=12;x++)for(int z=-5;z<=3;z++){
            int a=Math.abs(x-8),d=Math.abs(z+1),r=Math.max(a,d);
            if(r<=3){
                if(r==3){
                    pillar(x,z,5,11,QUARTZ_BRICKS);
                    if(d==3&&a==1)pillar(x,z,6,9,WINDOW.get());
                    if(a==3&&d==3)pillar(x,z,5,14,QUARTZ_PILLAR);
                    else pillar(x,z,12,14,AIR);
                }
                b(x,11,z,CHISELED_QUARTZ_BLOCK);
                if(r==2)b(x,12,z,QUARTZ_SLAB);
                if(r==0){b(x,15,z,CHAIN);inn.lamp(x,14,z);}
            }
            b(x,15+(4-r)/2,z,DEEPSLATE_TILES);
        }
        b(8,9,-5,TREE.get());
        for(int s:SIDES){
            b(s*2,8,-3,QUARTZ_BRICKS);inn.lamp(s*2,7,-3);
            pillar(s*4,-4,5,7,FLOWERING_AZALEA_LEAVES);
        }
        for(int x:new int[]{-12,-7,12}){
            b(x,0,-4,COMPOSTER);pillar(x,-4,1,3,FLOWERING_AZALEA_LEAVES);
        }
    }
    void dwarves(){
        for(int x=-13;x<=13;x++){
            int a=Math.abs(x),peak=9+(13-a)/3;
            for(int z=-4;z<=15;z++){
                if(z>=6&&a<=8)continue;
                if(z>=1&&x<=-5&&x>=-6)continue;
                if(z==-3)pillar(x,z,8,peak-1,DEEPSLATE_BRICKS);
                b(x,peak,z,z==-4?WAXED_WEATHERED_CUT_COPPER:DEEPSLATE_TILES);
                if(z==-4)b(x,peak-1,z,a%3==0?KNOT.get():WAXED_CUT_COPPER);
            }
            if(a<=12){
                b(x,4,-3,a%2==0?KNOT.get():WAXED_WEATHERED_CUT_COPPER);
                if(a==3||a==7)for(int y:new int[]{1,2,6,7})b(x,y,-2,WINDOW.get());
                if(a<=5)for(int z=-5;z<=-3;z++){
                    int y=11-a;
                    b(x,y,z,DEEPSLATE_TILES);
                    b(x,y-1,z,z==-5?WAXED_CUT_COPPER:POLISHED_BLACKSTONE_BRICKS);
                    b(x,y-2,z,a%2==0?KNOT.get():WAXED_WEATHERED_CUT_COPPER);
                }
            }
        }
        for(int s:SIDES){
            for(int a:new int[]{3,6,10,12}){
                int x=s*a,z=a==3?-5:-3;
                pillar(x,z,0,8,POLISHED_BASALT);
                for(int y:new int[]{0,4,8})b(x,y,z,KNOT.get());
                if(a==3){
                    b(x,0,-6,CHISELED_DEEPSLATE);b(x,1,-6,KNOT.get());
                    b(x,2,-6,CAMPFIRE);
                }
            }
            pillar(s*2,-5,0,4,DEEPSLATE_TILES);
            b(s*2,4,-6,KNOT.get());
        }
        b(0,7,-6,KNOT.get());b(0,6,-6,WAXED_CUT_COPPER);inn.lamp(0,5,-6);
    }
}
