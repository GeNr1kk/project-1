package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import static net.minecraft.world.level.block.Blocks.*;
import static ru.middleearth.marches.Realm.require;

/** Underground reserves. Surface thresholds are read-only. */
final class Sanctum {
    static final List<Integer> SLOTS=List.of(1,2,3,4,5,6,8,9);
    static final List<UUID> IDS=Bell.SITES.stream().map(s->UUID.nameUUIDFromBytes(
        ("marches:guardian:"+s.id()).getBytes(java.nio.charset.StandardCharsets.UTF_8))).toList();
    static class Record {
        boolean built,fallen;
        int stage;
        Set<String> paid=new HashSet<>();
    }
    record Rite(BlockPos gate,String title,Item gift,String cost,int order,Block wall,Block trim,Block glow,Block inlay){}
    static Rite rite(int n){
        return switch(n){
            case 1->new Rite(new BlockPos(11744,67,-9244),"Зал порванных знамён",Items.WHITE_WOOL,"белая шерсть",12,STONE_BRICKS,CHISELED_STONE_BRICKS,PEARLESCENT_FROGLIGHT,RED_NETHER_BRICKS);
            case 2->new Rite(new BlockPos(1294,103,-8768),"Затопленная ротонда",Items.LILY_PAD,"кувшинка",201,PRISMARINE_BRICKS,DARK_PRISMARINE,SEA_LANTERN,CALCITE);
            case 3->new Rite(new BlockPos(21132,65,18961),"Опоры старого моста",Items.BRICK,"кирпич",102,MOSSY_STONE_BRICKS,CRACKED_STONE_BRICKS,VERDANT_FROGLIGHT,POLISHED_ANDESITE);
            case 4->new Rite(new BlockPos(41263,75,16815),"Сердце плавильни",Items.COAL,"уголь",210,POLISHED_BLACKSTONE_BRICKS,GILDED_BLACKSTONE,SHROOMLIGHT,CUT_COPPER);
            case 5->new Rite(new BlockPos(83952,65,-15392),"Алмазная жила",Items.AMETHYST_SHARD,"осколок аметиста",120,DEEPSLATE_BRICKS,AMETHYST_BLOCK,PEARLESCENT_FROGLIGHT,GOLD_BLOCK);
            case 6->new Rite(new BlockPos(48335,69,54025),"Курган конунга",Items.WHEAT,"пшеница",21,PACKED_MUD,STRIPPED_SPRUCE_LOG,OCHRE_FROGLIGHT,HAY_BLOCK);
            case 8->new Rite(new BlockPos(44788,63,76783),"Гавань жемчуга",Items.PRISMARINE_SHARD,"осколок призмарина",201,PRISMARINE,SMOOTH_SANDSTONE,SEA_LANTERN,QUARTZ_BLOCK);
            case 9->new Rite(new BlockPos(37886,69,41616),"Чёрная роща",Items.CHARCOAL,"древесный уголь",102,BLACKSTONE,MUD_BRICKS,SHROOMLIGHT,CRIMSON_STEM);
            default->throw new IllegalArgumentException("Нет такого святилища.");
        };
    }
    static BlockPos pos(int n,int x,int y,int z){
        var s=Bell.SITES.get(n);
        return new BlockPos(s.x()+x,s.y()+y,s.z()+z);
    }
    static boolean inside(int n,ServerPlayer p){
        var b=pos(n,0,3,0);
        return StaticMap.middleEarth(p.level())&&Math.abs(p.getBlockX()-b.getX())<=13&&Math.abs(p.getBlockZ()-b.getZ())<=13
            &&p.getBlockY()>=b.getY()-1&&p.getBlockY()<b.getY()+11;
    }
    static BlockPos stone(int n,int stage){
        int slot=rite(n).order()/(stage==0?100:stage==1?10:1)%10;
        return pos(n,slot==0?-10:slot==2?10:0,3,slot==1?-10:0);
    }
    static Record progress(Realm realm,int n){
        return realm.sanctums.computeIfAbsent(Bell.SITES.get(n).id(),key->new Record());
    }
    static void enter(ServerPlayer p,int n,Record r){
        var l=p.serverLevel();
        Keeper.at(p,rite(n).gate());
        if(!r.built){
            require(Bell.SITES.get(n).hash().equals(BellVault.fingerprint(l,Bell.SITES.get(n))),"Порода изменена. Зал не будет вырезан.");
            new Sanctum(l,n).build();
            r.built=true;
        }
        Keeper.move(p,pos(n,0,3,11));p.closeContainer();
    }
    static void offer(ServerPlayer p,int n,Record r,int stage){
        require(r.built&&!r.fallen&&r.stage==stage&&stage<3,"Печать уже приняла дар.");
        var b=stone(n,stage);
        Keeper.at(p,b);
        var l=p.serverLevel();
        var item=rite(n).gift();
        require(MarketCommands.count(p,item)>0,"Нужен дар · "+rite(n).cost());
        if(stage==2)Hunt.summon(l,n);
        MarketCommands.remove(p,item,1);
        r.stage++;
        l.setBlock(b.below(),rite(n).glow().defaultBlockState(),3);
        l.playSound(null,b,net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME,net.minecraft.sounds.SoundSource.BLOCKS,2,.65f+stage*.3f);
        if(r.stage==3)p.closeContainer();
    }
    private final ServerLevel level;
    private final int n;
    private final Rite style;
    private Sanctum(ServerLevel l,int index){level=l;n=index;style=rite(n);}
    private void put(int x,int y,int z,Block block){
        if(Math.abs(x)>14||Math.abs(z)>14||y<1||y>14)throw new IllegalArgumentException("Outside reserve");
        level.setBlock(pos(n,x,y,z),block.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
    }
    private void build(){
        var w=style.wall();var t=style.trim();var g=style.glow();var accent=style.inlay();
        for(int x=-14;x<=14;x++)for(int z=-14;z<=14;z++){
            int a=Math.abs(x),b=Math.abs(z),d=Math.max(a,b);
            double r=Math.hypot(a,b);
            boolean edge=d==14||a+b>22;
            boolean pattern=switch(n){
                case 1->a==3||a+b==8;
                case 2->Math.abs(r-6-2*Math.cos(5*Math.atan2(x,z)))<.65;
                case 3->a==4||b%5==0&&a<4;
                case 4->a+b==8||Math.min(a,b)==2;
                case 5->a==b||Math.abs(a-b)==5;
                case 6->r>6&&r<7.3||a==2&&z>0;
                case 8->Math.abs(z-3*Math.sin(.65*x))<1||a+b==12;
                default->Math.abs(Math.sin(3*Math.atan2(x,z)+r*.3))*r<.8;
            };
            int roof=14-Math.max(0,d-9);
            put(x,1,z,w);
            put(x,2,z,(a%5==0&&b%5==0||a==b&&a==3)?g:pattern?accent:d==11?t:w);
            for(int y=3;y<=14;y++){
                Block block=AIR;
                if(edge)block=y==4||y==9?t:w;
                if(y>=roof)block=y==roof&&(a==b||a==0||b==0)?t:w;
                if(y==13&&r>5&&r<6.2)block=g;
                put(x,y,z,block);
            }
        }
        for(int s:new int[]{-1,1})for(int i=-8;i<=8;i++){
            int u=Math.abs(i)%4;
            for(int y=3;y<=10;y++){
                Block b=null;
                if(u==0||y>=10-Math.abs(u-2))b=y==4||y==8?accent:t;
                else if(y==6&&u==2)b=g;
                else if(n==1&&y>4)b=RED_WOOL;
                else if(n==2||n==8)b=y<6?BLUE_STAINED_GLASS:CYAN_STAINED_GLASS;
                else if(n==3&&y<7)b=IRON_BARS;
                else if(n==4&&y<6)b=y==5?IRON_BARS:g;
                else if(n==5&&y<5+(i*i)%4)b=AMETHYST_BLOCK;
                else if(n==6&&y<5)b=SPRUCE_PLANKS;
                else if(n==9&&y<5+u)b=COAL_BLOCK;
                if(b!=null){put(i,y,13*s,b);put(13*s,y,i,b);}
            }
        }
        for(int s:new int[]{-1,1})for(int v:new int[]{-1,1}){
            for(int y=3;y<=11;y++)for(int a=9;a<=10;a++){
                put(s*a,y,v*10,y==5||y==10?g:t);
                put(s*10,y,v*a,y%3==0?accent:t);
            }
            for(int a=0;a<6;a++){
                int y=10+Math.min(2,a);
                put(s*(9-a),y,v*9,t);put(s*9,y,v*(9-a),t);
            }
        }
        for(int i=0;i<3;i++){
            var b=stone(n,i);
            level.setBlock(b.below(),CHISELED_DEEPSLATE.defaultBlockState(),3);
            for(int s:new int[]{-1,1}){
                boolean north=b.getX()==Bell.SITES.get(n).x();
                var side=b.offset(north?s*2:0,0,north?0:s*2);
                level.setBlock(side,t.defaultBlockState(),3);level.setBlock(side.above(),g.defaultBlockState(),3);
            }
        }
    }
}
