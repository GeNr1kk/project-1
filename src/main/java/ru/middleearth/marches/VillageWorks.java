package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;
import static net.minecraft.world.level.block.Blocks.*;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Stewardship.*;
import static ru.middleearth.marches.Stewardship.Project.*;

/** Coordinates are relative to the centre. Local south faces the entrance. */
final class VillageWorks {
    private record Preview(Town town,Project job,Site site,long expires){}
    private static final Map<ServerPlayer,Preview> plans=new WeakHashMap<>();
    static int radius(Project job){return switch(job){case WATCH,GRANARY->3;default->4;};}
    static BlockPos at(Site s,int x,int y,int z){
        return switch(s.turn){
            case 0->new BlockPos(s.x+x,s.y+y,s.z+z);
            case 1->new BlockPos(s.x-z,s.y+y,s.z+x);
            case 2->new BlockPos(s.x-x,s.y+y,s.z-z);
            default->new BlockPos(s.x+z,s.y+y,s.z-x);
        };
    }
    static BlockPos approach(Project job,Site s){return at(s,0,0,radius(job)+2);}
    static BlockPos station(Project job,Site s){
        return switch(job){
            case FIELDS->at(s,0,1,1);
            case GRANARY->at(s,0,1,0);
            case HALL->at(s,0,1,1);
            case WATCH->at(s,0,1,0);
        };
    }
    static Site preview(ServerPlayer p,Town t,Project job){
        var v=plans.get(p);
        return v!=null&&v.town==t&&v.job==job&&p.serverLevel().getGameTime()<=v.expires?v.site:null;
    }
    static void mark(ServerPlayer p,Realm world,Citizen c,Project job){
        var town=Domain.seat(world,c);
        var dir=p.getDirection();
        var b=p.blockPosition().relative(dir,radius(job)+2);
        var site=new Site(b.getX(),b.getY(),b.getZ(),switch(dir){case NORTH->0;case EAST->1;case SOUTH->2;default->3;});
        validate(p,world,town,job,site);
        plans.put(p,new Preview(town,job,site,p.serverLevel().getGameTime()+1200));
        outline(p);
    }
    static void cancel(ServerPlayer p){plans.remove(p);}
    static void outline(ServerPlayer p){
        var v=plans.get(p);
        if(v==null)return;
        var l=p.serverLevel();
        if(l.getGameTime()>v.expires||!StaticMap.middleEarth(l)||!p.isAlive()){
            plans.remove(p);return;
        }
        int r=radius(v.job);
        for(int i=-r;i<=r;i++)for(int sign:new int[]{-1,1}){
            dot(p,at(v.site,i,0,r*sign));dot(p,at(v.site,r*sign,0,i));
        }
        dot(p,at(v.site,0,0,r+1));
    }
    private static void dot(ServerPlayer p,BlockPos pos){
        p.serverLevel().sendParticles(p,ParticleTypes.HAPPY_VILLAGER,false,pos.getX()+.5,pos.getY()+.45,pos.getZ()+.5,2,.06,.08,.06,0);
    }
    static void confirm(ServerPlayer p,Realm r,Citizen c,Project job,Site site){
        var t=Domain.seat(r,c);var e=t.estate;
        require(preview(p,t,job)==site&&site!=null,"Разметка устарела.");
        require(!e.sites.containsKey(job),"Уже размещено.");
        boolean paid=e.built.contains(job)||e.project==job;
        if(!paid){var reason=e.blocked(t,job);require(reason.isEmpty(),reason);}
        VillageWorks works=validate(p,r,t,job,site);
        int completed=e.built.contains(job)?job.days:e.project==job?job.days-e.remaining:0;
        works.place(-1,completed);
        if(!paid)e.start(r,c,job);
        e.sites.put(job,site);site.phase=completed;
        e.attended=true;
        plans.remove(p);
        Marches.ledger(p.server).setDirty();
    }
    private static VillageWorks validate(ServerPlayer p,Realm world,Town t,Project job,Site s){
        var level=p.serverLevel();
        require(Adventure.eligible(p)&&MarketCommands.here(p,world)&&p.onGround(),"Встаньте на землю в Средиземье.");
        var entrance=approach(job,s);
        require(p.blockPosition().distSqr(entrance)<=16,"Вернитесь к разметке.");
        int radius=radius(job),distance=t.distance(s.x,s.z);
        require(distance>=7&&distance<=55,"Центр постройки должен быть в 7–55 блоках от середины деревни.");
        require(!t.estate.reserved(s.x,s.z,radius+1),"Слишком близко к другому проекту.");
        var b=at(s,0,0,0);
        require(level.hasChunksAt(b.offset(-6,-3,-6),b.offset(6,12,6))
            &&!level.isOutsideBuildHeight(s.y-3)&&!level.isOutsideBuildHeight(s.y+12),"Подойдите ближе к свободной земле.");
        require(Workplaces.safe(level,entrance)&&Workplaces.safe(level,at(s,0,0,radius+3))
            ,"Освободите подход к крыльцу.");
        var plan=new VillageWorks(level,job,s);
        var village=MillenaireTrade.local(level,t);
        require(village!=null,"Деревня не найдена.");
        for(var pos:plan.positions()){
            require(level.getWorldBorder().isWithinBounds(pos)&&level.mayInteract(p,pos)
                &&!Scenery.claimed(world,pos,null),"Чужой участок или граница мира.");
            require(village.getBuildingAt(pos)==null,"Здесь запланировано здание деревни.");
        }
        plan.checkOpen(-1);
        return plan;
    }

    private record Part(BlockState state,int phase){}
    private final Map<BlockPos,Part> blocks=new LinkedHashMap<>();
    private final Site s;
    private final ServerLevel level;
    private final Project job;
    private final int r;
    private final Rotation rotation;
    private int step;
    private VillageWorks(ServerLevel l,Project j,Site site){
        level=l;s=site;job=j;r=radius(j);rotation=Rotation.values()[s.turn];
        floor();
        switch(j){case FIELDS->farm();case GRANARY->barn();case WATCH->tower();case HALL->hall();}
    }
    private void add(int x,int y,int z,Block b){add(x,y,z,b.defaultBlockState());}
    private void add(int x,int y,int z,BlockState state){
        blocks.put(at(s,x,y,z),new Part(state.rotate(rotation),step));
    }
    private void stairs(int x,int y,int z,Block kind,Direction dir){
        add(x,y,z,kind.defaultBlockState().setValue(StairBlock.FACING,dir));
    }
    private void pole(int x,int z,int start,int end,Block kind){
        for(int y=start;y<=end;y++)add(x,y,z,kind);
    }
    private void beam(int x,int y,int z,Direction.Axis axis){
        add(x,y,z,STRIPPED_DARK_OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS,axis));
    }
    private void light(int x,int y,int z){add(x,y,z,LANTERN);}
    private List<BlockPos> positions(){
        List<BlockPos> footprint=new ArrayList<>();
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++)footprint.add(at(s,x,0,z));
        for(int x=-1;x<=1;x++)footprint.add(at(s,x,0,r+1));
        return footprint;
    }
    private boolean open(BlockPos pos){
        var b=level.getBlockState(pos);
        return b.isAir()||b.is(SHORT_GRASS)||b.is(FERN)||b.is(SNOW);
    }
    private void floor(){
        for(var pos:positions()){
            int depth=1;
            while(depth<=3&&open(pos.below(depth)))depth++;
            var base=pos.below(depth);var state=level.getBlockState(base);
            require(depth<=3&&state.isFaceSturdy(level,base,Direction.UP)&&state.getFluidState().isEmpty()
                &&level.getBlockEntity(base)==null&&!state.is(BlockTags.LEAVES)&&!state.is(BlockTags.LOGS)&&!state.is(MAGMA_BLOCK),
                "Нужна прочная опора под всей площадкой.");
            if(s.phase==0)for(int i=depth-1;i>0;i--)blocks.put(pos.below(i),new Part(COBBLESTONE.defaultBlockState(),0));
        }
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            boolean edge=Math.max(Math.abs(x),Math.abs(z))==r;
            add(x,0,z,edge?STONE_BRICKS:job==FIELDS?DIRT:job==WATCH?ANDESITE:SPRUCE_PLANKS);
        }
        for(int x=-1;x<=1;x++)stairs(x,0,r+1,STONE_BRICK_STAIRS,Direction.NORTH);
    }
    private void farm(){
        // Irrigated planting strips flank a continuous central path.
        step=0;
        for(int z=-4;z<=4;z++)add(0,0,z,SPRUCE_PLANKS);
        for(int x:new int[]{-2,2})add(x,0,0,OAK_SLAB.defaultBlockState().setValue(SlabBlock.WATERLOGGED,true));
        step=1;
        for(int i=-4;i<=4;i++)for(int side:new int[]{-4,4}){
            if(side<0||i!=0)add(i,1,side,SPRUCE_FENCE);
            add(side,1,i,SPRUCE_FENCE);
        }
        for(int x:new int[]{-4,4})for(int z:new int[]{-4,4}){
            pole(x,z,1,2,STRIPPED_OAK_LOG);light(x,3,z);
        }
        step=2;
        for(int x:new int[]{-3,3}){add(x,1,-3,HAY_BLOCK);add(x,1,3,COMPOSTER);}
        add(0,1,-3,BARREL);
        step=3;
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
            if(x==0||Math.abs(x)==2&&z==0||Math.abs(x)==3&&Math.abs(z)==3)continue;
            step=0;
            add(x,0,z,FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE,7));
            step=3;
            add(x,1,z,WHEAT.defaultBlockState().setValue(CropBlock.AGE,Math.abs(x)==1?7:4));
        }
    }
    private void frame(Block infill,int height){
        int wall=r-1;
        for(int x=-wall;x<=wall;x++)for(int z=-wall;z<=wall;z++){
            if(Math.abs(x)!=wall&&Math.abs(z)!=wall)continue;
            if(z==wall&&x==0)continue;
            boolean corner=Math.abs(x)==wall&&Math.abs(z)==wall;
            boolean pillar=corner||z==wall&&Math.abs(x)==1;
            for(int y=1;y<=height;y++){
                boolean window=y==2&&(Math.abs(x)==wall&&z%2==0||z==-wall&&Math.abs(x)==1);
                add(x,y,z,pillar?DARK_OAK_LOG:y==1?STONE_BRICKS:window?GLASS_PANE:infill);
            }
        }
        for(int i=-wall;i<=wall;i++)for(int side:new int[]{-wall,wall}){
            beam(i,height+1,side,Direction.Axis.X);beam(side,height+1,i,Direction.Axis.Z);
        }
    }
    private void gable(int y,Block roof){
        for(int x=-r;x<=r;x++){
            int h=y+r-Math.abs(x);
            for(int z=-r;z<=r;z++){
                if(x==0)add(0,h,z,DARK_OAK_SLAB);
                else stairs(x,h,z,roof,x<0?Direction.EAST:Direction.WEST);
                if(Math.abs(z)==r-1)for(int v=y;v<h;v++)add(x,v,z,x==0?STRIPPED_OAK_LOG:OAK_PLANKS);
            }
        }
    }
    private void barn(){
        step=1;frame(SPRUCE_PLANKS,3);
        for(int x:new int[]{-1,1}){
            add(x,1,-1,HAY_BLOCK);add(x,2,-1,HAY_BLOCK);
            add(x,1,0,BARREL);add(x,2,0,COMPOSTER);
            add(x,1,1,HAY_BLOCK);
        }
        step=2;gable(5,SPRUCE_STAIRS);
        add(0,1,-1,SMOKER);light(0,2,-1);
        for(int x:new int[]{-2,2}){add(x,1,3,STONE_BRICK_WALL);light(x,2,3);}
    }
    private void tower(){
        step=1;frame(COBBLESTONE,3);
        for(int x:new int[]{-2,2})for(int z:new int[]{-2,2})pole(x,z,4,8,DARK_OAK_LOG);
        step=2;
        for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++){
            if(x!=0||z!=-1)add(x,5,z,SPRUCE_PLANKS);
            if(Math.max(Math.abs(x),Math.abs(z))==2&&Math.abs(x*z)!=4)add(x,6,z,SPRUCE_FENCE);
        }
        for(int y=1;y<=5;y++){
            add(0,y,-2,STONE_BRICKS);
            add(0,y,-1,LADDER.defaultBlockState().setValue(LadderBlock.FACING,Direction.SOUTH));
        }
        step=3;
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
            int edge=Math.max(Math.abs(x),Math.abs(z));
            if(edge==3)add(x,9,z,DARK_OAK_SLAB);
            else add(x,11-edge,z,DARK_OAK_PLANKS);
            if(edge==1)add(x,9,z,DARK_OAK_PLANKS);
        }
        add(0,10,0,DARK_OAK_PLANKS);add(0,9,0,DARK_OAK_PLANKS);
        step=4;
        add(-1,1,0,FLETCHING_TABLE);add(1,1,0,BARREL);light(1,2,0);
        add(0,6,1,BELL);light(-1,6,-1);light(1,6,-1);
        add(0,12,0,COBBLESTONE_WALL);
    }
    private void hall(){
        step=1;frame(WHITE_TERRACOTTA,4);
        step=2;
        for(int x:new int[]{-3,3})for(int z:new int[]{-1,1})pole(x,z,1,5,STRIPPED_DARK_OAK_LOG);
        for(int x=-2;x<=2;x++)beam(x,5,0,Direction.Axis.X);
        step=3;gable(6,DARK_OAK_STAIRS);
        for(int side:new int[]{-1,1}){
            for(int x=1;x<=2;x++)add(side*x,1,-2,BOOKSHELF);
            add(2*side,1,4,CHISELED_STONE_BRICKS);light(2*side,2,4);
        }
        step=4;
        for(int x=-1;x<=1;x++)add(x,1,-1,SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE,SlabType.TOP));
        for(int side:new int[]{-1,1}){
            stairs(side*2,1,-1,OAK_STAIRS,side<0?Direction.WEST:Direction.EAST);
            stairs(side*2,1,1,OAK_STAIRS,side<0?Direction.WEST:Direction.EAST);
            add(side,1,2,RED_CARPET);
        }
        step=5;add(0,1,-2,LECTERN);light(-1,2,-1);light(1,2,-1);
        add(-2,1,2,CARTOGRAPHY_TABLE);add(2,1,2,BARREL);
        add(0,2,-1,WHITE_CANDLE);
    }

    private void checkOpen(int done){
        int height=switch(job){case FIELDS->3;case GRANARY->8;case WATCH->12;case HALL->10;};
        for(var column:positions())for(int i=0;i<=height;i++){
            var pos=column.above(i);
            var part=blocks.get(pos);
            if(part!=null&&part.phase<=done){
                require(level.getBlockState(pos).is(part.state.getBlock()),"Восстановите блок "+pos.toShortString());
            }else require(open(pos)&&level.getBlockEntity(pos)==null,"Занято · "+pos.toShortString());
        }
    }
    private void place(int done,int target){
        checkOpen(done);
        var old=new LinkedHashMap<BlockPos,BlockState>();
        var people=level.getEntitiesOfClass(LivingEntity.class,new AABB(at(s,0,0,0)).inflate(r+1,13,r+1));
        for(var entry:blocks.entrySet()){
            var part=entry.getValue();
            if(part.phase<=done||part.phase>target)continue;
            var pos=entry.getKey();
            if(!part.state.getCollisionShape(level,pos).isEmpty()){
                for(var person:people)require(!person.getBoundingBox().intersects(new AABB(pos)),"На стройплощадке кто-то стоит");
            }
            old.put(pos,level.getBlockState(pos));
        }
        int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE;
        try{
            for(var pos:old.keySet()){
                var state=blocks.get(pos).state;
                require(level.setBlock(pos,state,flags),"Не удалось поставить блок "+pos.toShortString());
            }
            for(var pos:old.keySet()){
                var state=level.getBlockState(pos);
                if(state.getBlock() instanceof CrossCollisionBlock||state.getBlock() instanceof WallBlock||state.getBlock() instanceof StairBlock){
                    var joined=Block.updateFromNeighbourShapes(state,level,pos);
                    if(!joined.isAir()&&joined!=state)level.setBlock(pos,joined,flags);
                }
            }
        }catch(RuntimeException ex){
            for(var pos:old.sequencedKeySet().reversed())level.setBlock(pos,old.get(pos),flags);
            throw ex;
        }
    }
    static void advance(ServerLevel level,Project job,Site s){
        require(s.phase<job.days,"Уже построено.");
        require(Workplaces.safe(level,approach(job,s)),"Освободите подход к крыльцу");
        new VillageWorks(level,job,s).place(s.phase,s.phase+1);
        s.phase++;
    }
    static boolean sound(ServerLevel l,Project job,Site s){
        if(!Workplaces.safe(l,approach(job,s)))return false;
        for(int i=0;i<=radius(job)+1;i++){
            var p=at(s,0,1,i);
            if(!l.getBlockState(p).isAir()||!l.getBlockState(p.above()).isAir()
                ||l.getBlockState(p.below()).isAir())return false;
        }
        return switch(job){
            case FIELDS->l.getBlockState(at(s,-3,1,3)).is(COMPOSTER);
            case GRANARY->l.getBlockState(at(s,0,1,-1)).is(SMOKER);
            case WATCH->l.getBlockState(at(s,-1,1,0)).is(FLETCHING_TABLE)&&l.getBlockState(at(s,0,6,1)).is(BELL);
            case HALL->l.getBlockState(at(s,0,1,-2)).is(LECTERN);
        };
    }
    static int harvest(ServerLevel l,Site s,int limit){
        int count=0;
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++){
            var p=at(s,x,1,z);var state=l.getBlockState(p);
            if(!state.is(WHEAT)||!l.getBlockState(p.below()).is(FARMLAND))continue;
            int age=state.getValue(CropBlock.AGE);
            if(age==7&&count<limit){
                if(l.setBlock(p,state.setValue(CropBlock.AGE,0),Block.UPDATE_CLIENTS))count++;
            }else if(age<7)l.setBlock(p,state.setValue(CropBlock.AGE,age+1),Block.UPDATE_CLIENTS);
        }
        return count;
    }
}
