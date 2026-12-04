package ru.middleearth.marches;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import static ru.middleearth.marches.SettlementAtlas.*;

/** A placed feature is called once per decorating chunk. A column never writes into its neighbour. */
public final class AtlasFeature extends Feature<NoneFeatureConfiguration> {
    public AtlasFeature() { super(NoneFeatureConfiguration.CODEC); }

    record Materials(Block wall,Block trim,Block roof,Block paving,Block floor) {}
    static final Map<Style,Materials> PALETTES=Map.ofEntries(
        Map.entry(Style.SHIRE,new Materials(Blocks.PACKED_MUD,Blocks.OAK_LOG,Blocks.GRASS_BLOCK,Blocks.DIRT_PATH,Blocks.OAK_PLANKS)),
        Map.entry(Style.NORTH,new Materials(Blocks.WHITE_TERRACOTTA,Blocks.DARK_OAK_LOG,Blocks.SPRUCE_PLANKS,Blocks.COBBLESTONE,Blocks.OAK_PLANKS)),
        Map.entry(Style.ROHAN,new Materials(Blocks.STRIPPED_SPRUCE_WOOD,Blocks.OAK_LOG,Blocks.HAY_BLOCK,Blocks.GRAVEL,Blocks.SPRUCE_PLANKS)),
        Map.entry(Style.GONDOR,new Materials(Blocks.CALCITE,Blocks.STONE_BRICKS,Blocks.DEEPSLATE_TILES,Blocks.STONE_BRICKS,Blocks.POLISHED_ANDESITE)),
        Map.entry(Style.ELVEN,new Materials(Blocks.SMOOTH_QUARTZ,Blocks.STRIPPED_BIRCH_WOOD,Blocks.WEATHERED_CUT_COPPER,Blocks.MOSSY_STONE_BRICKS,Blocks.BIRCH_PLANKS)),
        Map.entry(Style.DWARVEN,new Materials(Blocks.DEEPSLATE_BRICKS,Blocks.CHISELED_STONE_BRICKS,Blocks.POLISHED_ANDESITE,Blocks.POLISHED_DEEPSLATE,Blocks.STONE_BRICKS)),
        Map.entry(Style.SHADOW,new Materials(Blocks.POLISHED_BLACKSTONE_BRICKS,Blocks.CHISELED_POLISHED_BLACKSTONE,Blocks.BLACKSTONE,Blocks.CRACKED_DEEPSLATE_BRICKS,Blocks.POLISHED_BASALT)),
        Map.entry(Style.EAST,new Materials(Blocks.RED_TERRACOTTA,Blocks.DARK_OAK_LOG,Blocks.CUT_COPPER,Blocks.BRICKS,Blocks.MANGROVE_PLANKS)),
        Map.entry(Style.HARAD,new Materials(Blocks.SMOOTH_SANDSTONE,Blocks.CUT_RED_SANDSTONE,Blocks.RED_TERRACOTTA,Blocks.CUT_SANDSTONE,Blocks.SMOOTH_SANDSTONE)),
        Map.entry(Style.JUNGLE,new Materials(Blocks.MOSSY_STONE_BRICKS,Blocks.CHISELED_STONE_BRICKS,Blocks.JUNGLE_PLANKS,Blocks.MOSSY_COBBLESTONE,Blocks.POLISHED_ANDESITE)),
        Map.entry(Style.SNOW,new Materials(Blocks.SNOW_BLOCK,Blocks.SPRUCE_LOG,Blocks.PACKED_ICE,Blocks.SPRUCE_PLANKS,Blocks.SPRUCE_PLANKS))
    );

    @Override public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level=ctx.level();
        if(!level.getLevel().dimension().location().toString().equals("lotr:middle_earth")) return false;
        int cx=ctx.origin().getX()>>4, cz=ctx.origin().getZ()>>4;
        var sites=SettlementAtlas.index().byChunk().get(net.minecraft.world.level.ChunkPos.asLong(cx,cz));
        boolean underground=Underways.place(ctx,cx,cz);
        if(sites==null || SettlementAtlas.nativeChunk(cx,cz) || lotr.modern.world.l.R(cx,cz)) return underground;
        for(Site site:sites) if(StaticMap.villageAllowed(site)) new District(ctx,site).placeChunk(cx,cz);
        return true;
    }

    record Terrain(int rotation,int centerY) {}
    private static final Map<ServerLevel,Map<Site,Terrain>> terrainByLevel=new WeakHashMap<>();
    private static synchronized Map<Site,Terrain> terrainCache(ServerLevel level) {
        return terrainByLevel.computeIfAbsent(level,key->new ConcurrentHashMap<>());
    }

    static final class District {
        final WorldGenLevel world;
        final Site site;
        final Materials m;
        final int radius,rotation,centerY;
        final BlockPos.MutableBlockPos pos=new BlockPos.MutableBlockPos();
        District(FeaturePlaceContext<?> ctx,Site site) {
            this.world=ctx.level(); this.site=site; m=PALETTES.get(site.style()); radius=site.plan().radius;
            Terrain terrain=terrainCache(world.getLevel()).computeIfAbsent(site,key->sample(ctx));
            rotation=terrain.rotation; centerY=terrain.centerY;
        }
        private Terrain sample(FeaturePlaceContext<?> ctx) {
            int direction=Math.floorMod(site.id().hashCode(),4);
            if(site.plan()==Plan.PORT) {
                int best=Integer.MAX_VALUE;
                for(int step=0;step<4;step++) {
                    int turn=Math.floorMod(site.id().hashCode()+step,4);
                    var shore=Direction.SOUTH;
                    for(int n=0;n<turn;n++) shore=shore.getClockWise();
                    int bed=ctx.chunkGenerator().getBaseHeight(site.x()+shore.getStepX()*radius,site.z()+shore.getStepZ()*radius,
                            Heightmap.Types.OCEAN_FLOOR_WG,world,world.getLevel().getChunkSource().randomState());
                    if(bed<best) { best=bed; direction=turn; }
                }
            }
            int center=height(ctx,site.x(),site.z());
            return new Terrain(direction,center);
        }
        int height(FeaturePlaceContext<?> ctx,int x,int z) {
            var level=world.getLevel();
            return Math.clamp(ctx.chunkGenerator().getBaseHeight(x,z,Heightmap.Types.WORLD_SURFACE_WG,world,
                level.getChunkSource().randomState())-1,world.getMinBuildHeight()+3,world.getMaxBuildHeight()-36);
        }
        int grade(int u,int v) {
            return centerY-(site.plan()==Plan.HALL?Math.min(7,Math.max(0,5-v)/2):0);
        }
        Direction facing(Direction dir) { for(int i=0;i<rotation;i++) dir=dir.getClockWise(); return dir; }
        void placeChunk(int cx,int cz) {
            for(int x=cx*16;x<cx*16+16;x++) for(int z=cz*16;z<cz*16+16;z++) {
                int dx=x-site.x(),dz=z-site.z();
                int u=switch(rotation){case 1->dz;case 2->-dx;case 3->-dz;default->dx;};
                int v=switch(rotation){case 1->-dx;case 2->-dz;case 3->dx;default->dz;};
                if(Math.max(Math.abs(u),Math.abs(v))<=radius) column(x,z,u,v);
            }
        }
        void set(int x,int y,int z,BlockState state) {
            pos.set(x,y,z);
            if(!world.getBlockState(pos).equals(state)) world.setBlock(pos,state,2);
        }
        void put(int x,int y,int z,Block block) { set(x,y,z,block.defaultBlockState()); }
        void fill(int x,int z,int lo,int hi,Block block) {
            for(int y=Math.max(world.getMinBuildHeight(),lo);y<=Math.min(world.getMaxBuildHeight()-1,hi);y++) put(x,y,z,block);
        }
        void base(int x,int z,int y,Block cap) {
            int surface=world.getHeight(Heightmap.Types.WORLD_SURFACE_WG,x,z)-1;
            // Terrain and foliage may vary with the seed. Foundations reach the real ground under water/trees.
            int bottom=Math.min(y-1,surface);
            while(bottom>world.getMinBuildHeight()+1) {
                var state=world.getBlockState(pos.set(x,bottom,z));
                if(state.blocksMotion() && !state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)) break;
                bottom--;
            }
            fill(x,z,bottom+1,y-1,Blocks.COBBLESTONE);
            if(surface>y) fill(x,z,y+1,surface,Blocks.AIR);
            put(x,y,z,cap);
        }
        void column(int x,int z,int u,int v) {
            int au=Math.abs(u),av=Math.abs(v);
            int edge=Math.max(au,av);
            Plan plan=site.plan();
            if(edge<radius-1 && plan!=Plan.RUIN && plan!=Plan.HALL)
                base(x,z,grade(u,v),Blocks.GRASS_BLOCK);
            if(plan==Plan.GATE && Math.abs(v-14)<=3 && au<=12) {
                int sill=grade(0,14);
                if(au<=3) {
                    int road=grade(u,v);
                    base(x,z,road,m.paving);
                    fill(x,z,road+1,sill+7,Blocks.AIR);
                    fill(x,z,sill+8,sill+9,m.trim);
                } else {
                    base(x,z,sill,m.trim);
                    boolean tower=au>=8;
                    int top=sill+(tower?15:10);
                    fill(x,z,sill+1,top,m.wall);
                    if(tower && Math.abs(v-14)==3 && au==10)
                        put(x,sill+10,z,Blocks.IRON_BARS);
                    if((au==12 || Math.abs(v-14)==3) && (u+v)%2==0)
                        put(x,top+1,z,m.trim);
                }
                return;
            }
            boolean walled=plan==Plan.CITY || plan==Plan.FORT;
            if(walled && edge==radius-2 && !(au<=3||av<=3)) {
                int floor=grade(u,v); base(x,z,floor,m.trim);
                int height=4+(Math.floorMod(u+v,4)<2?1:0);
                fill(x,z,floor+1,floor+height,m.wall); return;
            }
            if(plan==Plan.PORT && v>=radius-19 && au<=24) {
                harbour(x,z,u,v);
                return;
            }
            // The great hall opens south onto the waypoint square.
            int hallWidth=plan==Plan.VILLAGE?6:8, hallDepth=plan==Plan.VILLAGE?7:10;
            int hallCenter=-7-hallDepth;
            if(au<=hallWidth && Math.abs(v-hallCenter)<=hallDepth) {
                building(x,z,u,v-hallCenter,hallWidth,hallDepth,grade(0,-7),true,1); return;
            }
            if(au<=6 && av<=6) {
                int y=grade(u,v); base(x,z,y,m.paving);
                if((plan==Plan.CITY || plan==Plan.PORT) && au>=3 && au<=5 && av<=2) {
                    if(au==5 && av==2) fill(x,z,y+1,y+3,m.trim);
                    put(x,y+4,z,v%2==0?Blocks.WHITE_WOOL:site.style()==Style.GONDOR?Blocks.BLUE_WOOL:Blocks.GREEN_WOOL);
                    if(au==4 && av<2) put(x,y+1,z,v==0?Blocks.BARREL:Blocks.SPRUCE_SLAB);
                }
                if(au==5 && av==5) { fill(x,z,y+1,y+2,m.trim); put(x,y+3,z,Blocks.LANTERN); }
                return;
            }
            // Leave a generous gate on the north/south and east/west avenues.
            int iu=Math.floorMod(u,20),iv=Math.floorMod(v,20);
            if(au<=2 || av<=2 || Math.min(iu,20-iu)<=1 || Math.min(iv,20-iv)<=1) {
                int y=grade(u,v);
                base(x,z,y,m.paving);
                if(plan==Plan.HALL && v< -8 && au<=4) {
                    fill(x,z,y+6,y+7,Blocks.STONE);
                    if(au==2 && v%7==0) fill(x,z,y+1,y+5,m.trim);
                }
                return;
            }
            int cu=u-iu+10,cv=v-iv+10;
            if(Math.abs(cu)+7>radius-2 || Math.abs(cv)+7>radius-2 || Math.abs(cu)<hallWidth+5 && Math.abs(cv-hallCenter)<hallDepth+6) return;
            int seed=Math.floorMod(31*cu+17*cv+site.id().hashCode(),13);
            int hu=4+seed%3,hv=4+(seed/3)%3, lu=u-cu,lv=v-cv;
            if(seed%6==0 && plan!=Plan.HALL && plan!=Plan.RUIN) {
                garden(x,z,u,v,lu,lv); return;
            }
            boolean north=cv>0;
            int entryZ=cv+(north?-hv:hv);
            int floor=grade(cu,entryZ);
            if(Math.abs(lu)<=hu && Math.abs(lv)<=hv) {
                building(x,z,lu,lv,hu,hv,floor,false,north?-1:1);
            } else if(Math.abs(lu)<=1 && (north?lv< -hv:lv>hv)) {
                base(x,z,grade(u,v),m.paving);
            }
        }
        void harbour(int x,int z,int u,int v) {
            int y=grade(0,radius-19), av=v-(radius-10), au=Math.abs(u);
            base(x,z,y-3,Blocks.GRAVEL);
            fill(x,z,y-2,y-1,Blocks.WATER);
            if(au>=22 || v==radius-19 || au<=1 || av==-4 && u<0) {
                put(x,y,z,Blocks.SPRUCE_PLANKS);
                if((u%5==0 && av==-4) || au==22 && v%6==0) fill(x,z,y-2,y+1,Blocks.STRIPPED_SPRUCE_LOG);
            }
            // A cargo vessel sits alongside the quay, with a tapering hull, deck and square sail.
            int beam=Math.abs(av)>=6?1:3;
            if(Math.abs(av)>8 || Math.abs(u-10)>beam) return;
            put(x,y-1,z,Blocks.DARK_OAK_PLANKS); put(x,y,z,Blocks.SPRUCE_PLANKS);
            if(Math.abs(u-10)==beam || Math.abs(av)==8) put(x,y+1,z,Blocks.DARK_OAK_SLAB);
            if(u==10 && av==0) fill(x,z,y+1,y+12,Blocks.SPRUCE_LOG);
            if(av==0) {
                put(x,y+10,z,Blocks.DARK_OAK_WOOD);
                if(u!=10) fill(x,z,y+5,y+9,site.id().equals("umbar_city")?Blocks.BLACK_WOOL:Blocks.WHITE_WOOL);
            }
            if(u==9 && av==4) put(x,y+1,z,Blocks.BARREL);
        }
        void garden(int x,int z,int u,int v,int lu,int lv) {
            if(Math.max(Math.abs(lu),Math.abs(lv))>6) return;
            int y=grade(u,v);
            if(Math.abs(lu)==6 || Math.abs(lv)==6) {
                base(x,z,y,Blocks.COARSE_DIRT);
                if(lu!=0) put(x,y+1,z,Blocks.OAK_FENCE);
            } else if(lu==0) { base(x,z,y,Blocks.WATER); }
            else { base(x,z,y,Blocks.FARMLAND); set(x,y+1,z,Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE,7)); }
        }
        void building(int x,int z,int u,int v,int width,int depth,int y,boolean hall,int front) {
            int au=Math.abs(u), av=Math.abs(v);
            boolean boundary=au==width || av==depth;
            boolean ruin=site.plan()==Plan.RUIN;
            boolean doorway=v==front*depth && au<=(hall?1:0);
            boolean shire=site.style()==Style.SHIRE;
            boolean southern=site.style()==Style.HARAD || site.style()==Style.EAST;
            boolean underground=site.plan()==Plan.HALL;
            int eaves=hall?6:3;
            if(shire || underground) eaves=hall?4:3;
            base(x,z,y,m.floor);
            if(ruin) {
                if(boundary && !doorway) fill(x,z,y+1,y+1+Math.floorMod(x/3+z/4,4),m.wall);
                if(au==width-2 && av==depth-2) fill(x,z,y+1,y+5,m.trim);
                return;
            }
            if(boundary) {
                boolean frame=au==width&&av==depth || hall && av==depth && au==width/2;
                fill(x,z,y+1,y+eaves,frame?m.trim:m.wall);
                if(doorway) {
                    fill(x,z,y+1,y+(hall?4:2),Blocks.AIR);
                    if(!hall) {
                        var door=Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING,facing(front==1?Direction.SOUTH:Direction.NORTH));
                        set(x,y+1,z,door.setValue(DoorBlock.HALF,DoubleBlockHalf.LOWER));
                        set(x,y+2,z,door.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER));
                    }
                } else if(!frame && ((au==width && v%4==0)||(av==depth && u%4==0))) put(x,y+2,z,Blocks.GLASS);
            } else if(!hall) {
                if(u==1-width && v==1-depth) {
                    Block bench=switch(Math.floorMod(x/7+z/5,5)) {
                        case 0->Blocks.LOOM;case 1->Blocks.CARTOGRAPHY_TABLE;case 2->Blocks.SMITHING_TABLE;
                        case 3->Blocks.FLETCHING_TABLE;default->Blocks.CRAFTING_TABLE;
                    };
                    put(x,y+1,z,bench);
                }
                if(u==width-1 && v==depth-1) {
                    put(x,y+1,z,Blocks.FURNACE);fill(x,z,y+2,y+eaves+3,m.trim);
                }
                if(u==width-2 && v==depth-1) put(x,y+1,z,Blocks.BARREL);
                if(u==width-1 && v==1-depth) {
                    put(x,y+1,z,Blocks.CHEST);
                    net.minecraft.world.RandomizableContainer.setBlockEntityLootTable(world,world.getRandom(),new BlockPos(x,y+1,z),CityStores.LOOT);
                }
                if(u==1-width && (v==0||v==1)) set(x,y+1,z,Blocks.RED_BED.defaultBlockState()
                        .setValue(BedBlock.FACING,facing(Direction.SOUTH)).setValue(BedBlock.PART,v==0?BedPart.FOOT:BedPart.HEAD));
            } else {
                if(au==width-2 && v%5==0) fill(x,z,y+1,y+eaves,m.trim);
                if(au==width-3 && av<depth-2 && v%3==0) put(x,y+1,z,Blocks.OAK_STAIRS);
                if(u==0 && v==1-depth) put(x,y+1,z,Blocks.CARTOGRAPHY_TABLE);
            }
            int rise=width-au;
            if(shire || underground) {
                int crown=eaves+1+rise/2;
                fill(x,z,y+crown-1,y+crown,underground?Blocks.STONE:Blocks.DIRT);
                put(x,y+crown+1,z,underground?Blocks.COBBLESTONE:Blocks.GRASS_BLOCK);
                if(av==depth) fill(x,z,y+eaves+1,y+crown-1,m.wall);
            } else if(site.style()==Style.JUNGLE && hall) {
                int crown=eaves+1+Math.min(rise,depth-av)/2*2;
                fill(x,z,y+eaves+1,y+crown,m.trim);
            } else if(southern || site.style()==Style.SHADOW || site.style()==Style.GONDOR && hall) {
                put(x,y+eaves+1,z,m.roof);
                if(boundary && (southern || (x+z)%3!=0)) put(x,y+eaves+2,z,m.trim);
                if(hall && au==width && av==depth) fill(x,z,y+eaves+2,y+eaves+5,m.trim);
                if(southern && hall && au<5 && av<5) put(x,y+eaves+2+(int)Math.sqrt(32-u*u-v*v),z,m.roof);
            } else {
                int crown=eaves+1+(rise+1)/2;
                if(av==depth) fill(x,z,y+eaves+1,y+crown-1,m.wall);
                put(x,y+crown,z,m.roof);
                if(hall && u==0 && av>=depth-1) put(x,y+crown+1,z,m.trim);
            }
            if(hall && site.id().equals("bywater") && v==depth && u==3)
                put(x,y+3,z,Blocks.GREEN_GLAZED_TERRACOTTA);
            if(hall && site.id().equals("rhun_capital") && au==width && av==depth)
                put(x,y+eaves+6,z,Blocks.GOLD_BLOCK);
            if(!boundary && u==0 && v==0) put(x,y+eaves,z,Blocks.SHROOMLIGHT);
        }
    }
}

