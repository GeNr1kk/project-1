package ru.middleearth.marches;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.Blocks.*;
import static ru.middleearth.marches.Bell.*;

/** All writes are inside the four sections fingerprinted before installation. */
final class BellVault {
    static BlockPos pos(int x,int y,int z){return new BlockPos(SITE.x()+x,SITE.y()+y,SITE.z()+z);}
    static String fingerprint(ServerLevel level){return fingerprint(level,SITE);}
    static String fingerprint(ServerLevel level,Site site){
        try{
            var digest=java.security.MessageDigest.getInstance("SHA-256");
            for(int i=-16;i<=0;i+=16)for(int j=-16;j<=0;j+=16)
                for(int y=0;y<16;y++)for(int z=j;z<j+16;z++)for(int x=i;x<i+16;x++){
                    var p=new BlockPos(site.x()+x,site.y()+y,site.z()+z);
                    var s=level.getBlockState(p);
                    if(s.hasBlockEntity())return "";
                    String key=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
                    digest.update((key+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
            return java.util.HexFormat.of().formatHex(digest.digest());
        }catch(java.security.NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private final ServerLevel l;
    private BellVault(ServerLevel level){l=level;}
    private void put(int x,int y,int z,Block b){set(x,y,z,b.defaultBlockState());}
    private void set(int x,int y,int z,BlockState s){
        if(Math.abs(x)>14||Math.abs(z)>14||y<1||y>14)throw new IllegalArgumentException("Outside crypt");
        l.setBlock(pos(x,y,z),s,Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
    }
    static void build(ServerLevel l){new BellVault(l).hall();}
    private void hall(){
        for(int x=-14;x<=14;x++)for(int z=-14;z<=14;z++){
            int a=Math.abs(x),b=Math.abs(z),d=Math.max(a,b);
            int r=x*x+z*z;
            boolean wall=d==14||a+b>22;
            int h=13-Math.max(0,d-8)-Math.max(0,a+b-18)/2;
            put(x,1,z,DEEPSLATE_BRICKS);
            Block tile=(a+b)%2==0?POLISHED_DEEPSLATE:DEEPSLATE_TILES;
            if(r<64)tile=POLISHED_BLACKSTONE;
            if(r>=50&&r<=65||d==12)tile=CHISELED_STONE_BRICKS;
            if(a==0||b==0||a==b&&a<6)tile=POLISHED_BASALT;
            if((a==0&&b%4==0)||(b==0&&a%4==0)||a==b&&a==5)tile=OCHRE_FROGLIGHT;
            put(x,2,z,tile);
            for(int y=3;y<=h+1;y++){
                Block block=AIR;
                if(wall)block=y==4||y==h-1?POLISHED_BLACKSTONE_BRICKS:
                    Math.floorMod(7*x+3*y+z,9)==0?CRACKED_STONE_BRICKS:STONE_BRICKS;
                if(y>=h)block=y==h&&(a==0||b==0||a==b)?POLISHED_BASALT:DEEPSLATE_BRICKS;
                put(x,y,z,block);
            }
        }
        for(int side:new int[]{-1,1})for(int n:new int[]{-8,-4,0,4,8}){
            for(int y=3;y<=7;y++){
                Block b=y==3||y==7?CHISELED_DEEPSLATE:POLISHED_BASALT;
                put(side*13,y,n,b);put(n,y,side*13,b);
            }
            if(n!=0){
                put(side*12,4,n,SOUL_LANTERN);put(n,4,side*12,SOUL_LANTERN);
                put(side*12,3,n,POLISHED_BLACKSTONE_BRICKS);put(n,3,side*12,POLISHED_BLACKSTONE_BRICKS);
            }
        }
        for(int s:new int[]{-1,1})for(int t:new int[]{-1,1}){
            for(int x=7;x<=9;x++)for(int z=7;z<=9;z++){
                put(s*x,3,t*z,CHISELED_DEEPSLATE);put(s*x,10,t*z,CHISELED_DEEPSLATE);
            }
            for(int y=4;y<=11;y++)put(s*8,y,t*8,y==5||y==9?GILDED_BLACKSTONE:POLISHED_BASALT);
            for(int y=4;y<=8;y++)put(s*7,y,t*8,y==6?OCHRE_FROGLIGHT:CUT_COPPER);
            for(int n=0;n<5;n++){
                put(s*(7-n),10+Math.min(2,n),t*8,POLISHED_BLACKSTONE_BRICKS);
                put(s*8,10+Math.min(2,n),t*(7-n),POLISHED_BLACKSTONE_BRICKS);
            }
            for(int z=3;z<=6;z++){
                put(s*11,3,t*z,STONE_BRICKS);
                put(s*11,4,t*z,z==6?CHISELED_STONE_BRICKS:STONE_BRICK_SLAB);
            }
            put(s*11,5,t*6,SKELETON_SKULL);
            for(int y=10;y<=12;y++)put(s*6,y,t*6,CHAIN);
            set(s*6,9,t*6,LANTERN.defaultBlockState().setValue(net.minecraft.world.level.block.LanternBlock.HANGING,true));
        }
        for(int n=-3;n<=3;n++){
            for(int y=3;y<=7;y++)put(n,y,-13,Math.abs(n)==3?POLISHED_BASALT:BOOKSHELF);
            put(n,7,12,CHISELED_STONE_BRICKS);
        }
        for(int x:new int[]{-3,3})for(int y=3;y<=6;y++)put(x,y,12,POLISHED_BASALT);
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            put(x,12,z+3,GILDED_BLACKSTONE);
            if(x==0||z==0)put(x,12,z+3,CUT_COPPER);
        }
        put(0,11,3,SHROOMLIGHT);
        for(int i=0;i<3;i++)altar(i,false);
        put(0,3,12,CHISELED_DEEPSLATE);put(0,4,12,SOUL_LANTERN);
    }
    static BlockPos altar(int i){return pos((i-1)*10,3,i==1?-10:0);}
    private void altar(int i,boolean lit){
        var p=altar(i);
        l.setBlock(p,CHISELED_DEEPSLATE.defaultBlockState(),2);
        l.setBlock(p.above(),(lit?OCHRE_FROGLIGHT:CRYING_OBSIDIAN).defaultBlockState(),2);
    }
    static void light(ServerLevel l,int i){new BellVault(l).altar(i,true);}
}
