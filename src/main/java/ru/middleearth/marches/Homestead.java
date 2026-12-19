package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;
import static ru.middleearth.marches.Realm.*;

final class Homestead {
    static final int LOGS=12,STONE=8,FEE=12;
    private final Map<BlockPos,BlockState> plan=new LinkedHashMap<>();
    private final BlockPos center;
    private final ServerLevel level;

    private Homestead(ServerLevel level,Plot p){
        this.level=level;
        center=new BlockPos(p.x,p.y,p.z);
    }
    private void put(int x,int y,int z,BlockState state){plan.put(center.offset(x,y,z),state);}
    private void put(int x,int y,int z,Block block){put(x,y,z,block.defaultBlockState());}
    private boolean clear(BlockPos at){
        var s=level.getBlockState(at);
        return s.isAir()||s.is(Blocks.SHORT_GRASS)||s.is(Blocks.FERN);
    }
    private void foundation(int x,int z,int top){
        int y=top;
        while(y>=-3&&clear(center.offset(x,y,z)))put(x,y--,z,Blocks.COBBLESTONE);
        require(y>=-3,"Слишком крутой склон. Нужна опора под всем зданием.");
        var pos=center.offset(x,y,z);
        var state=level.getBlockState(pos);
        require(y<top&&state.isFaceSturdy(level,pos,Direction.UP)&&level.getBlockEntity(pos)==null
                &&(state.is(net.minecraft.tags.BlockTags.DIRT)||state.is(Blocks.STONE)||state.is(Blocks.SAND)
                ||state.is(Blocks.GRAVEL)||state.is(Blocks.COBBLESTONE)),"Нужна свободная площадка с прочным основанием.");
    }
    private void plan(Trade kind){
        require(level.hasChunksAt(center.offset(-4,-3,-4),center.offset(4,9,6))
                &&!level.isOutsideBuildHeight(center.getY()+9)&&!level.isOutsideBuildHeight(center.getY()-3),
                "Подойдите к участку и проверьте высоту.");
        require(level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,new AABB(center).inflate(3,0,3).expandTowards(0,9,0),
                e->true).isEmpty(),"Освободите центр. Встаньте в пяти блоках южнее.");
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
            for(int y=0;y<=7;y++)require(clear(center.offset(x,y,z)),"В объёме дома есть препятствие.");
            foundation(x,z,0);
            boolean wall=Math.abs(x)==3||Math.abs(z)==3;
            if(!wall)put(x,0,z,Blocks.OAK_PLANKS);
            if(wall)for(int y=1;y<=4;y++){
                boolean post=Math.abs(x)==3&&Math.abs(z)==3||y==4;
                boolean window=y==2&&(Math.abs(x)==3?Math.abs(z)==1:Math.abs(x)==2);
                put(x,y,z,post?Blocks.STRIPPED_SPRUCE_LOG:window?Blocks.GLASS_PANE:
                     kind==Trade.FORGE?Blocks.STONE_BRICKS:kind==Trade.SHOP?Blocks.OAK_PLANKS:Blocks.WHITE_TERRACOTTA);
            }
        }
        for(int z=-4;z<=4;z++)for(int x=-4;x<=4;x++){
            int h=8-Math.abs(x);
            if(Math.abs(z)==3)for(int y=5;y<h;y++)put(x,y,z,Blocks.OAK_PLANKS);
            if(x==0)put(x,h,z,Blocks.DARK_OAK_SLAB);
            else put(x,h,z,Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,x<0?Direction.EAST:Direction.WEST));
        }
        for(int y=1;y<=2;y++)put(0,y,3,Blocks.SPRUCE_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING,Direction.NORTH).setValue(DoorBlock.HALF,y==1?DoubleBlockHalf.LOWER:DoubleBlockHalf.UPPER));
        for(int y=0;y<=2;y++)require(clear(center.offset(0,y,4)),"Освободите вход с юга.");
        foundation(0,4,0);
        put(0,0,4,Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING,Direction.NORTH));
        var path=center.offset(0,-1,5);
        require(level.getBlockState(path).isFaceSturdy(level,path,Direction.UP)&&clear(path.above())&&clear(path.above(2)),
                "К югу от входа нужна ровная дорожка.");
        var bed=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,Direction.NORTH);
        put(-2,1,-1,bed.setValue(BedBlock.PART,BedPart.FOOT));
        put(-2,1,-2,bed.setValue(BedBlock.PART,BedPart.HEAD));
        put(2,1,-2,Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING,Direction.SOUTH));
        put(2,1,0,kind==Trade.FORGE?Blocks.BLAST_FURNACE:kind==Trade.INN?Blocks.SMOKER:Blocks.BARREL);
        put(1,1,-2,Blocks.CRAFTING_TABLE);
        if(kind==Trade.FORGE){
            for(int y=4;y<=8;y++)put(2,y,0,Blocks.STONE_BRICKS);
            put(2,9,0,Blocks.STONE_BRICK_WALL);
        }
        if(kind==Trade.SHOP)for(int x=-3;x<=3;x++)put(x,3,4,x%2==0?Blocks.GREEN_WOOL:Blocks.WHITE_WOOL);
        put(-2,1,1,Blocks.BOOKSHELF);put(-2,2,1,Blocks.LANTERN);
        for(int z=-2;z<=2;z++)put(0,4,z,Blocks.SPRUCE_LOG);
        put(1,4,4,Blocks.SPRUCE_LOG);
        put(0,3,0,Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
        if(kind!=Trade.SHOP)put(1,3,4,Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true));
        if(kind==Trade.FORGE){put(2,1,2,Blocks.ANVIL);put(-1,1,-2,Blocks.SMITHING_TABLE);}
        if(kind==Trade.SHOP)for(int x=1;x<=2;x++)put(x,1,2,Blocks.SMOOTH_STONE_SLAB);
        if(kind==Trade.INN){put(2,1,2,Blocks.OAK_STAIRS);put(1,1,2,Blocks.OAK_SLAB);}
    }
    static void construct(ServerPlayer player,Realm r,Citizen c,Trade type){
        var town=Domain.seat(r,c);
        require(MarketCommands.local(player,r)==town,"Вернитесь в свою деревню.");
        var plot=MarketCommands.plot(c,town);
        require(plot.blueprint==null&&plot.trade==null,"На участке уже есть предприятие.");
        require(type==Trade.INN||type==Trade.FORGE||type==Trade.SHOP,"Нет такого проекта.");
        require(c.coins>=FEE&&MarketCommands.count(player,Items.OAK_LOG)>=LOGS
                &&MarketCommands.count(player,Items.COBBLESTONE)>=STONE,"Нужно 12 дубовых брёвен, 8 булыжника и 12 серебра.");
        var site=new Homestead(player.serverLevel(),plot);
        site.plan(type);
        var previous=new LinkedHashMap<BlockPos,BlockState>();
        for(var pos:site.plan.keySet()){
            require(site.level.getWorldBorder().isWithinBounds(pos)&&site.clear(pos)
                    &&site.level.getBlockEntity(pos)==null&&site.level.mayInteract(player,pos),"Нельзя занять блок "+pos.toShortString());
            previous.put(pos,site.level.getBlockState(pos));
        }
        try{
            for(var e:site.plan.entrySet())require(site.level.setBlock(e.getKey(),e.getValue(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE),"Не удалось поставить блок.");
            for(var e:site.plan.entrySet())site.level.updateNeighborsAt(e.getKey(),e.getValue().getBlock());
            for(var e:site.plan.entrySet())require(site.level.getBlockState(e.getKey()).is(e.getValue().getBlock()),"Проверьте опору здания.");
        }catch(RuntimeException failure){
            previous.forEach((pos,state)->site.level.setBlock(pos,state,2));
            throw failure;
        }
        MarketCommands.remove(player,Items.OAK_LOG,LOGS);
        MarketCommands.remove(player,Items.COBBLESTONE,STONE);
        c.coins-=FEE;town.treasury+=FEE;
        plot.blueprint=type;plot.trade=type;
        c.note(town.name+" · построено предприятие — "+type.label+".");
    }
}
