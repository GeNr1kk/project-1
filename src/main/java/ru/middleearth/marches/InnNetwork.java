package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.AABB;
import static net.minecraft.world.level.block.Blocks.*;
import static ru.middleearth.marches.SettlementAtlas.*;
import static ru.middleearth.marches.Realm.*;

final class InnNetwork {
    record House(String name,String keeper,String actor,Block wall,Block post,Block roof,Block glass,Block bed,int pitch){}
    static House house(Style s){
        return switch(s){
            case SHIRE -> new House("Плющ и кружка","Пип","hobbit_bartender",OAK_PLANKS,STRIPPED_OAK_LOG,MOSS_BLOCK,LIME_STAINED_GLASS,GREEN_BED,1);
            case NORTH -> new House("Последняя свеча","Бран","bree_innkeeper",STRIPPED_BIRCH_WOOD,DARK_OAK_LOG,DEEPSLATE_TILES,YELLOW_STAINED_GLASS,RED_BED,2);
            case ROHAN -> new House("Гнедой жеребец","Хальд","rohan_meadhost",STRIPPED_SPRUCE_WOOD,OAK_LOG,HAY_BLOCK,YELLOW_STAINED_GLASS,GREEN_BED,2);
            case GONDOR -> new House("Серебряная башня","Дорон","gondor_bartender",CALCITE,QUARTZ_PILLAR,DEEPSLATE_BRICKS,BLUE_STAINED_GLASS,BLUE_BED,1);
            case ELVEN -> new House("Лунная роща","Иврэн","wood_elf",BIRCH_PLANKS,STRIPPED_BIRCH_LOG,OXIDIZED_CUT_COPPER,CYAN_STAINED_GLASS,CYAN_BED,2);
            case DWARVEN -> new House("Медный свод","Борин","dwarf",DEEPSLATE_BRICKS,POLISHED_BASALT,CUT_COPPER,ORANGE_STAINED_GLASS,RED_BED,0);
            case SHADOW -> new House("Копоть и пепел","Граш","mordor_orc",POLISHED_BLACKSTONE_BRICKS,BASALT,RED_NETHER_BRICKS,RED_STAINED_GLASS,BLACK_BED,0);
            case EAST -> new House("Медное солнце","Тархан","easterling_bartender",BRICKS,ACACIA_LOG,RED_TERRACOTTA,YELLOW_STAINED_GLASS,ORANGE_BED,1);
            case HARAD -> new House("Янтарный караван","Рафан","near_harad_drinks_trader",SMOOTH_SANDSTONE,CUT_SANDSTONE,RED_SANDSTONE,RED_STAINED_GLASS,ORANGE_BED,0);
            case JUNGLE -> new House("Дым над рекой","Туран","tauredain_farmer",JUNGLE_PLANKS,JUNGLE_LOG,MOSSY_COBBLESTONE,GREEN_STAINED_GLASS,BROWN_BED,2);
            case SNOW -> new House("Северный огонь","Арвик","ranger_north",SPRUCE_WOOD,STRIPPED_SPRUCE_LOG,SNOW_BLOCK,LIGHT_BLUE_STAINED_GLASS,WHITE_BED,2);
        };
    }
    static Style style(Town t){
        if(t.id.equals(Delving.CITY))return Style.DWARVEN;
        var site=index().byId().get(t.id);
        if(site!=null)return site.style();
        return switch(t.culture){
            case "dwarves" -> Style.DWARVEN; case "mordor" -> Style.SHADOW; case "bree" -> Style.NORTH;
            default -> {try{yield Style.valueOf(t.culture.toUpperCase(Locale.ROOT));}catch(Exception ignored){yield Style.NORTH;}}
        };
    }
    static WaysideInn.Site find(Realm r,Town t){
        for(var i:r.inns.values())if(r.justice.rooms.get(i.room).town.equals(t.id))return i;
        return null;
    }
    // A small search slice per second. No chunk tickets or modifications until a site passes.
    private static final Map<Town,Integer> cursor=new WeakHashMap<>();
    static void tick(ServerPlayer p,Marches.Ledger d){
        var r=d.realm;
        if(!MarketCommands.here(p,r)||!r.dimension.equals("lotr:middle_earth"))return;
        Town t;
        try{t=MarketCommands.local(p,r);}catch(IllegalArgumentException ex){
            t=r.nearest(p.getBlockX(),p.getBlockZ());
            if(t.distance(p.getBlockX(),p.getBlockZ())>112)return;
        }
        if(t.external||t.regional&&!t.id.equals(Delving.CITY)||find(r,t)!=null)return;
        int start=cursor.getOrDefault(t,0);
        if(start<0){cursor.put(t,start+1);return;}
        int next=start+24;
        cursor.put(t,next>=3200?-30:next);
        if(search(p.serverLevel(),d,t,start,next))MarketCommands.say(p,"Открыт трактир «"+find(r,t).name+"» · /marches inn");
    }
    static boolean search(ServerLevel l,Marches.Ledger d,Town t,int start,int end){
        if(find(d.realm,t)!=null)return true;
        var h=house(style(t));
        if(t.id.equals("minas_tirith")&&start==0){
            for(var pad:List.of(new BlockPos(78053,153,66221),new BlockPos(77988,153,66218),
                new BlockPos(78050,153,66242),new BlockPos(77992,153,66215),
                new BlockPos(78042,153,66212),new BlockPos(78054,153,66233),
                new BlockPos(78047,153,66223),new BlockPos(77988,153,66220)))
                if(place(l,d,t,pad))return true;
        }
        if(t.id.equals(Delving.CITY)){
            // Search the market level only, never the mountain above it.
            for(int i=start;i<end;i++){
                double angle=i*2.3999632297, radius=Math.sqrt(i*3.0);
                var pad=new BlockPos(43521+(int)(Math.cos(angle)*radius),88,18026+(int)(Math.sin(angle)*radius));
                if(place(l,d,t,pad))return true;
            }
            return false;
        }
        for(int i=start;i<end;i++){
            double angle=i*2.3999632297;
            double radius=Math.sqrt(324+i*3.0);
            int shift=switch(t.id){
                case "osgiliath_west" -> 91;
                case "mount_gram" -> -88;
                default -> 0;
            };
            int x=t.x+shift+(int)Math.round(Math.cos(angle)*radius),z=t.z+(int)Math.round(Math.sin(angle)*radius);
            BlockPos surface=Scenery.surface(l,x,z);
            if(surface==null||t.id.equals("minas_tirith")&&surface.getY()>175)continue;
            var origin=surface.north(7);
            var floor=fit(l,d.realm,t,origin,false);
            if(floor!=null&&build(l,d,t,floor,h))return true;
        }
        return false;
    }
    static boolean place(ServerLevel l,Marches.Ledger d,Town t,BlockPos o){
        if(find(d.realm,t)!=null)return false;
        var floor=fit(l,d.realm,t,o,true);
        return floor!=null&&build(l,d,t,floor,house(style(t)));
    }
    private static final Set<String> UNDERGROWTH=Set.of("grass_short","fallen_jungle_leaves",
        "fallen_oak_leaves","fallen_mahogany_leaves","bluebell","lavender","marigold");
    private static boolean clear(ServerLevel l,BlockPos pos){
        var s=l.getBlockState(pos);
        return s.isAir()||s.is(SHORT_GRASS)||s.is(TALL_GRASS)||s.is(FERN)||s.is(SNOW)||s.is(VINE)||s.is(net.minecraft.tags.BlockTags.LEAVES)
            ||s.is(net.minecraft.tags.BlockTags.FLOWERS)
            ||s.getFluidState().isEmpty()&&s.canBeReplaced()&&!s.hasBlockEntity()&&
                !s.is(net.minecraft.tags.BlockTags.CROPS)&&s.getBlock() instanceof BushBlock
            ||UNDERGROWTH
                .contains(BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath());
    }
    private static boolean ground(ServerLevel l,BlockPos pos){
        var s=l.getBlockState(pos);
        if(s.hasBlockEntity()||!s.isFaceSturdy(l,pos,Direction.UP)||!s.getFluidState().isEmpty())return false;
        String path=BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
        return s.is(net.minecraft.tags.BlockTags.DIRT)||s.is(net.minecraft.tags.BlockTags.SAND)
            ||s.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)||s.is(GRAVEL)||s.is(CLAY)||s.is(SNOW_BLOCK)
            ||s.is(TERRACOTTA)||path.equals("grass_block")||path.endsWith("_grass_block")||path.endsWith("_dirt")||path.endsWith("_rock");
    }
    private static BlockPos fit(ServerLevel l,Realm r,Town t,BlockPos origin,boolean level){
        if(r.nearest(origin.getX(),origin.getZ()+7)!=t)return null;
        int max=Integer.MIN_VALUE,min=Integer.MAX_VALUE;
        int w=GreatInn.wide(style(t))?13:9;
        int front=w==13?9:4;
        int top=w==13?18:16;
        int[] heights=new int[(2*w+1)*(16+front)];
        int i=0;
        for(var b:BlockPos.betweenClosed(origin.offset(-w,0,-front),origin.offset(w,0,15))){
            if(!l.hasChunkAt(b)||!l.getWorldBorder().isWithinBounds(b))return null;
            var air=level?b:Scenery.surface(l,b.getX(),b.getZ());
            if(air==null)return null;
            if(!level)while(air.getY()>l.getMinBuildHeight()&&clear(l,air.below()))air=air.below();
            var base=air.below();
            var state=l.getBlockState(base);
            if(level?(!state.isFaceSturdy(l,base,Direction.UP)||state.hasBlockEntity()||!state.getFluidState().isEmpty()
                ||t.id.equals("minas_tirith")&&!state.is(STONE)&&!BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("bricks")
                ||t.id.equals(Delving.CITY)&&!BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("bricks")):!ground(l,base))return null;
            int y=heights[i++]=air.getY();
            max=Math.max(max,y);min=Math.min(min,y);
            if(max-min>3)return null;
        }
        var o=new BlockPos(origin.getX(),max+1,origin.getZ());
        if(l.isOutsideBuildHeight(o.above(top)))return null;
        i=0;
        for(var b:BlockPos.betweenClosed(o.offset(-w,0,-front),o.offset(w,0,15))){
            int bottom=heights[i++]-o.getY();
            if(Scenery.claimed(r,b,null)||b.getZ()==o.getZ()-front&&Math.abs(b.getX()-o.getX())<=1&&bottom< (w==13?-3:-1))return null;
            for(int y=bottom;y<=top;y++){
                var pos=b.above(y);
                if(!l.getFluidState(pos).isEmpty()||!clear(l,pos)||r.justice.at(pos.asLong())!=null)return null;
            }
        }
        return l.getEntities((net.minecraft.world.entity.Entity)null,new AABB(o.offset(-w,-4,-front)).expandTowards(2*w+1,top+5,16+front),e->true).isEmpty()?o:null;
    }
    static boolean build(ServerLevel l,Marches.Ledger d,Town t,BlockPos o,House h){
        var r=d.realm;
        var hostType=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("lotr:"+h.actor));
        if(hostType==null||!(hostType.create(l) instanceof Mob host))return false;

        var culture=style(t);
        var trim=switch(culture){
            case ELVEN -> SMOOTH_QUARTZ;
            case GONDOR -> CHISELED_QUARTZ_BLOCK;
            case HARAD -> CHISELED_SANDSTONE;
            case EAST -> CUT_COPPER;
            case DWARVEN -> CHISELED_DEEPSLATE;
            case SHADOW -> CHISELED_POLISHED_BLACKSTONE;
            case JUNGLE -> CHISELED_STONE_BRICKS;
            case ROHAN -> STRIPPED_OAK_WOOD;
            case SHIRE -> MOSSY_STONE_BRICKS;
            case NORTH,SNOW -> STONE_BRICKS;
        };
        var runner=switch(culture){
            case ELVEN -> CYAN_CARPET;
            case GONDOR -> BLUE_CARPET;
            case HARAD,EAST -> ORANGE_CARPET;
            case DWARVEN -> BROWN_CARPET;
            case SHADOW -> BLACK_CARPET;
            case JUNGLE,ROHAN,SHIRE -> GREEN_CARPET;
            case SNOW -> LIGHT_BLUE_CARPET;
            default -> RED_CARPET;
        };
        var desk=o.offset(0,0,11);var board=o.offset(3,0,2);
        host.setNoAi(true);host.setPersistenceRequired();host.setInvulnerable(true);
        host.setCustomName(Component.literal(h.keeper+" · "+h.name));host.setCustomNameVisible(true);
        host.moveTo(desk.getX()+.5,desk.getY(),desk.getZ()+.5,180,0);
        if(!l.addFreshEntity(host))return false;
        new GreatInn(l,o,h,trim,runner,culture).raise();
        frontage(l,o,h);
        InnGuests.fill(l,t,o);

        l.setBlock(board,LECTERN.defaultBlockState().setValue(LecternBlock.FACING,Direction.NORTH),2);
        for(int y:new int[]{5,9})for(int x:new int[]{5,0,-5}){
            var inn=new WaysideInn.Site();
            inn.name=h.name;inn.keeper=h.keeper;inn.host=host.getStringUUID();inn.desk=desk.asLong();inn.board=board.asLong();
            var door=o.offset(x,y,10);var bed=o.offset(x+1,y,12);var chest=o.offset(x-1,y,12);
            var ds=SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.SOUTH);
            l.setBlock(door,ds,2);l.setBlock(door.above(),ds.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),2);
            var bs=h.bed.defaultBlockState().setValue(BedBlock.FACING,Direction.SOUTH);
            l.setBlock(bed,bs,2);l.setBlock(bed.south(),bs.setValue(BedBlock.PART,BedPart.HEAD),2);
            l.setBlock(chest,CHEST.defaultBlockState(),2);
            var room=new Justice.Room();room.tier=2;room.town=t.id;
            room.door=door.asLong();room.chest=chest.asLong();room.bed=bed.asLong();
            room.doorType=Wards.type(l,door);room.chestType=Wards.type(l,chest);room.bedType=Wards.type(l,bed);
            r.justice.attach(room,room.door,door.above().asLong(),room.chest,room.bed,bed.south().asLong());
            inn.room=room.id;r.inns.put(room.id,inn);
        }
        d.setDirty();
        return true;
    }

    private static void frontage(ServerLevel l,BlockPos o,House h){
        var above=o.north().above(2);
        for(int side:new int[]{-1,1}){
            var bracket=above.offset(side,1,0);
            l.setBlock(bracket,h.post.defaultBlockState(),2);
            l.setBlock(bracket.below(),LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true),2);
        }
        l.setBlock(above.above(),h.roof.defaultBlockState(),2);
        l.setBlock(above,DARK_OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING,Direction.NORTH),2);
        if(l.getBlockEntity(above) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign){
            String[] parts=h.name.split(" ",2);
            var text=sign.getFrontText().setColor(net.minecraft.world.item.DyeColor.YELLOW).setHasGlowingText(true)
                .setMessage(0,Component.literal("– Трактир –")).setMessage(1,Component.literal(parts[0]))
                .setMessage(2,Component.literal(parts[1])).setMessage(3,Component.literal("✦"));
            sign.setText(text,true);sign.setWaxed(true);
        }
    }
}
