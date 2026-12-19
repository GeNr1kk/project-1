package ru.middleearth.marches;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import static net.minecraft.world.level.block.Blocks.*;
import static net.minecraft.core.Direction.*;

record GreatInn(ServerLevel level,BlockPos origin,InnNetwork.House house,Block stone,Block rug,SettlementAtlas.Style style) {
    void put(int x,int y,int z,Block block){
        level.setBlock(origin.offset(x,y,z),block.defaultBlockState(),2);
    }
    void stairs(int x,int y,int z,Block block,Direction facing){
        level.setBlock(origin.offset(x,y,z),block.defaultBlockState().setValue(StairBlock.FACING,facing),2);
    }
    void lamp(int x,int y,int z){
        level.setBlock(origin.offset(x,y,z),LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true),2);
    }
    void rail(int x,int y,int z){
        level.setBlock(origin.offset(x,y,z),DARK_OAK_FENCE.defaultBlockState(),3);
    }
    void raise(){
        var beam=house.post();
        for(int x=-8;x<=8;x++)for(int z=-3;z<=14;z++){
            int a=Math.abs(x);

            for(int y=-2;y>=-4;y--){
                var p=origin.offset(x,y,z);
                if(level.getBlockState(p).isFaceSturdy(level,p,UP))break;
                put(x,y,z,COBBLESTONE);
            }
            put(x,-1,z,a==8||z==14||z==0?stone:SPRUCE_PLANKS);
            for(int y=0;y<=3;y++)put(x,y,z,AIR);
            if(z<0){
                if(z==-3&&a<=1)stairs(x,-1,z,STONE_BRICK_STAIRS,SOUTH);
                continue;
            }
            boolean edge=a==8||z==0||z==14;
            boolean post=a==8?z%4==0||z==14:a==2||a==5;
            boolean window=a==8?z%4==2:a==1||a==4||a==6;
            if(edge)for(int y=0;y<=8;y++){
                Block b=post||y==4||y==8?beam:y==0?stone:
                    window&&(y==1||y==2||y==6||y==7)?house.glass():house.wall();
                if(z==0&&a==0&&(y<2||y==5||y==6))b=AIR;
                put(x,y,z,b);
            }
            else if((z>=8||z<=2||a>=4)&&!(x>=5&&x<=6&&z>=2&&z<=6))
                put(x,4,z,z==8||z==2||a==4?beam:SPRUCE_PLANKS);
            if(z==3||z==8||z==13)put(x,8,z,beam);
            if(a==4&&(z==3||z==8))for(int y=0;y<=8;y++)put(x,y,z,beam);
        }
        if(!wide(style))gables();
        upperWing();
        if(wide(style))new InnFacade(this).build();
        else for(int z=1;z<=6;z++)for(int x=-6;x<=-5;x++)put(x,12,z,house.roof());
        for(int s:new int[]{-1,1})for(int y:new int[]{0,5})put(s*3,y,1,LANTERN);
        hall();
        gallery();
    }
    static boolean wide(SettlementAtlas.Style style){
        return switch(style){
            case NORTH,ROHAN,GONDOR,DWARVEN -> true;
            default -> false;
        };
    }
    private void hall(){
        for(int z=0;z<=9;z++){
            put(0,0,z,rug);
            if(z>1&&z<9)for(int x:new int[]{-1,1})put(x,0,z,BROWN_CARPET);
        }
        for(int x=5;x<=6;x++)for(int n=0;n<5;n++){
            for(int y=0;y<n;y++)put(x,y,n+2,SPRUCE_PLANKS);
            stairs(x,n,n+2,SPRUCE_STAIRS,SOUTH);
        }
        for(int s:new int[]{-1,1}){
            for(int z=4;z<=7;z++){
                put(s*3,0,z,z==4||z==7?BARREL:SPRUCE_PLANKS);
                stairs(s*2,0,z,DARK_OAK_STAIRS,s>0?WEST:EAST);
            }
            put(s*3,1,4,FLOWER_POT);put(s*3,1,6,LANTERN);
            for(int z:new int[]{3,8})for(int y:new int[]{3,7}){
                put(s*4,y,z-1,house.post());lamp(s*4,y-1,z-1);
            }
        }
        for(int z=3;z<=7;z++)for(int y=0;y<=3;y++)put(-7,y,z,STONE_BRICKS);
        for(int z=4;z<=6;z++){
            put(-7,0,z,CAMPFIRE);put(-7,1,z,AIR);
            level.setBlock(origin.offset(-6,0,z),IRON_BARS.defaultBlockState(),3);
            put(-6,2,z,BRICKS);
        }
        for(int z:new int[]{3,7})for(int y=0;y<3;y++)put(-6,y,z,stone);
        for(int y=4;y<=15;y++)put(-7,y,5,BRICKS);
        put(-7,16,5,CAMPFIRE);
        for(int s:new int[]{-1,1}){
            put(s*7,0,9,SMOKER);put(s*7,1,9,CAULDRON);
            put(s*6,0,9,CRAFTING_TABLE);put(s*6,1,9,CAKE);
            put(s*5,0,13,BARREL);put(s*5,1,13,BARREL);
        }
        for(int x=-4;x<=4;x++){
            put(x,0,10,x%2==0?BARREL:DARK_OAK_PLANKS);
            put(x,0,13,BARREL);put(x,1,13,x%2==0?BOOKSHELF:BARREL);
            put(x,2,13,x%3==0?LANTERN:FLOWER_POT);
            if(x%2==0)lamp(x,3,10);
        }
        for(int x:new int[]{-4,4})put(x,1,10,LANTERN);
        for(int x:new int[]{-2,2})put(x,1,10,FLOWER_POT);
        for(int z=10;z<=12;z++)for(int s:new int[]{-1,1}){
            put(s*6,0,z,SPRUCE_PLANKS);
            stairs(s*7,0,z,SPRUCE_STAIRS,s>0?EAST:WEST);
            if(z==11)put(s*6,1,z,LANTERN);
        }
        put(-5,0,2,NOTE_BLOCK);
        put(-6,0,2,JUKEBOX);
        put(-5,1,2,LANTERN);
        put(0,8,5,house.post());
        for(int y=6;y<=7;y++)put(0,y,5,CHAIN);
        for(int i=-2;i<=2;i++){
            put(i,5,5,DARK_OAK_PLANKS);put(0,5,5+i,DARK_OAK_PLANKS);
            if(Math.abs(i)==2){lamp(i,4,5);lamp(0,4,5+i);}
        }
    }
    private void upperWing(){
        for(int x=-8;x<=8;x++)for(int z=7;z<=14;z++){
            put(x,8,z,SPRUCE_PLANKS);
            boolean edge=Math.abs(x)==8||z==14;
            for(int y=9;y<=12;y++){
                Block b=AIR;
                if(edge)b=y==12||x%4==0&&z==14||Math.abs(x)==8&&z%3==0?house.post():
                    y==10||y==11?house.glass():house.wall();
                else if(z==7)b=y==9?DARK_OAK_FENCE:house.glass();
                put(x,y,z,b);
            }
        }
        for(int x=-9;x<=9;x++)for(int z=6;z<=15;z++){
            int roof=13+Math.min(z-6,15-z)*house.pitch()/3;
            for(int y=13;y<roof;y++)if(Math.abs(x)==8)put(x,y,z,house.wall());
            put(x,roof,z,z==6||z==15?house.post():house.roof());
        }
        for(int x=-6;x<=-5;x++){
            for(int z=2;z<=6;z++){
                for(int y=5;y<=11;y++)put(x,y,z,AIR);
                for(int side:new int[]{-7,-4})for(int h=9;h<=11;h++)put(side,h,z,house.wall());
                stairs(x,5+z-2,z,SPRUCE_STAIRS,SOUTH);
            }
            put(x,9,7,AIR);put(x,10,7,AIR);put(x,11,7,AIR);
        }
    }
    private void gallery(){
        for(int x=-3;x<=3;x++)for(int z:new int[]{2,8})rail(x,5,z);
        for(int s:new int[]{-1,1})for(int z=4;z<=7;z++)rail(s*4,5,z);
        for(int y:new int[]{5,9}){
            for(int x=-7;x<=7;x++){
                put(x,y,9,rug);
                for(int h=y;h<=y+3;h++){
                    put(x,h,10,Math.abs(x)==3||h==y+3?house.post():house.wall());
                    if(Math.abs(x)==3)for(int z=11;z<=13;z++)put(x,h,z,house.wall());
                }
            }
            for(int x:new int[]{-5,0,5}){
                put(x,y+3,9,house.post());lamp(x,y+2,9);
                put(x,y,12,rug);put(x,y,13,rug);
                put(x-1,y,13,BOOKSHELF);put(x-1,y+1,13,LANTERN);
                put(x+1,y,11,SPRUCE_PLANKS);put(x+1,y+1,11,POTTED_FERN);
            }
        }
    }
    private void gables(){
        var beam=house.post();
        int rise=house.pitch();
        for(int z=-1;z<=6;z++){
            int height=9+(8-Math.abs(z-7))*rise/3;
            for(int x=-9;x<=9;x++){
                int a=Math.abs(x);
                if(a==8&&z>=0&&z<=14)for(int y=9;y<height;y++)
                    put(x,y,z,z==7?beam:Math.abs(z-7)==1?house.glass():house.wall());
                put(x,height,z,a==9||z==7?DARK_OAK_PLANKS:house.roof());
                if(rise==0&&a==8&&z%3==0)put(x,height+1,z,stone);
            }
        }
        for(int s:new int[]{-1,1}){
            for(int z=-2;z<=-1;z++)for(int x=0;x<=7;x++)put(s*x,4,z,beam);
            for(int x:new int[]{2,7})for(int y=-1;y<=8;y++)put(s*x,y,-2,beam);
            for(int x=0;x<=7;x++)if(x!=2&&x!=7)rail(s*x,5,-2);
            rail(s*7,5,-1);
            for(int x:new int[]{2,7}){
                put(s*x,3,-3,beam);lamp(s*x,2,-3);
                put(s*x,0,-3,COMPOSTER);put(s*x,1,-3,AZALEA);
            }
            for(int x=3;x<=6;x++){
                put(s*x,0,-1,SPRUCE_PLANKS);
                put(s*x,1,-1,x%2==0?POTTED_RED_TULIP:POTTED_FERN);
            }
            for(int dx=-4;dx<=4;dx++){
                int x=s*(5+dx),peak=9+(4-Math.abs(dx))*(rise==0?0:1);
                for(int z=-3;z<=4;z++){
                    if(z>=0&&peak<9+((z+1)*rise/3))continue;
                    if(z==-2&&Math.abs(dx)<4)for(int y=8;y<peak;y++)
                        put(x,y,z,y==8||dx==0?beam:Math.abs(dx)==1&&y==9?house.glass():house.wall());
                    if(z==-3&&rise>0&&dx!=0)stairs(x,peak,z,DARK_OAK_STAIRS,dx*s<0?EAST:WEST);
                    else put(x,peak,z,z==-3||dx==0?DARK_OAK_PLANKS:house.roof());
                    if(z<=0&&Math.abs(dx)<4)put(x,8,z,beam);
                }
            }
            put(s*5,8,-3,beam);lamp(s*5,7,-3);
            for(int x=0;x<=1;x++)for(int z=-3;z<=0;z++)put(x*s,8,z,house.roof());

        }
    }
}
