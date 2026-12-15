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
            case NORTH -> new House("Последняя свеча","Бран","bree_innkeeper",SPRUCE_PLANKS,DARK_OAK_LOG,DEEPSLATE_TILES,ORANGE_STAINED_GLASS,RED_BED,2);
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
        int next=start+96;
        cursor.put(t,next>=3200?-30:next);
        if(search(p.serverLevel(),d,t,start,next))MarketCommands.say(p,"Открыт трактир «"+find(r,t).name+"» · /marches inn");
    }
    static boolean search(ServerLevel l,Marches.Ledger d,Town t,int start,int end){
        if(find(d.realm,t)!=null)return true;
        var h=house(style(t));
        // The Stone City has a continuous living canopy immediately above the fourth block.
        if(t.id.equals("jungle_city_stone"))h=new House(h.name,h.keeper,h.actor,h.wall,h.post,h.roof,h.glass,h.bed,-1);
        // Existing stone plazas and a side gallery of the underground market.
        BlockPos square=switch(t.id){
            case "khazad_dum" -> new BlockPos(43521,88,18026);
            case "dale_city" -> new BlockPos(83771,89,-14630);
            case "fornost" -> new BlockPos(11199,68,-9888);
            case "jungle_city_watch" -> new BlockPos(99891,85,282942);
            case "jungle_city_stone" -> new BlockPos(54613,78,263340);
            case "minas_tirith" -> new BlockPos(78009,153,66232);
            default -> null;
        };
        int width=t.id.equals("fornost")?2:3;
        if(square!=null&&plaza(l,d.realm,square,h,width)&&build(l,d,t,square,h,width))return true;
        if(t.id.equals("dale_city")){
            for(var pad:List.of(new BlockPos(83767,89,-14630),new BlockPos(83783,97,-14654)))
                if(plaza(l,d.realm,pad,h,3)&&build(l,d,t,pad,h,3))return true;
        }
        if(t.id.equals(Delving.CITY))return false;
        for(int i=start;i<end;i++){
            double angle=i*2.3999632297;
            double radius=Math.sqrt(144+i*1.05);
            int shift=switch(t.id){
                case "osgiliath_west" -> 91;
                case "mount_gram" -> -88;
                default -> 0;
            };
            int x=t.x+shift+(int)Math.round(Math.cos(angle)*radius),z=t.z+(int)Math.round(Math.sin(angle)*radius);
            BlockPos surface=Scenery.surface(l,x,z);
            if(surface==null||t.id.equals("minas_tirith")&&surface.getY()>175)continue;
            var o=surface.north(3);
            if(!l.hasChunkAt(o.offset(-4,0,-3))||!l.hasChunkAt(o.offset(4,0,8))||
               !l.hasChunkAt(o.offset(4,0,-3))||!l.hasChunkAt(o.offset(-4,0,8)))continue;
            int w=i<1100?3:2;
            var floor=fit(l,d.realm,t,o,h,w);
            if(floor!=null&&build(l,d,t,floor,h,w))return true;
        }
        return false;
    }
    private static boolean plaza(ServerLevel l,Realm r,BlockPos origin,House h,int width){
        for(var b:BlockPos.betweenClosed(origin.offset(-width,0,-2),origin.offset(width,0,6))){
            if(!l.hasChunkAt(b)||Scenery.claimed(r,b,null))return false;
            var floor=l.getBlockState(b.below());
            if(!floor.isFaceSturdy(l,b.below(),Direction.UP)||
                !floor.is(GRASS_BLOCK)&&!floor.is(MOSSY_COBBLESTONE)&&!BuiltInRegistries.BLOCK.getKey(floor.getBlock()).getPath().endsWith("bricks"))return false;
            for(int n=0;n<=(h.pitch<0?4:Math.max(5,4+h.pitch));n++)
                if(!clear(l,b.above(n))||r.justice.at(b.above(n).asLong())!=null)return false;
        }
        return l.getEntities((net.minecraft.world.entity.Entity)null,new AABB(origin.offset(-3,0,0)).expandTowards(6,7,6),e->true).isEmpty();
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
    private static BlockPos soil(ServerLevel l,int x,int z){
        var b=Scenery.surface(l,x,z);
        if(b==null)return null;
        for(int i=0;i<36;i++){
            var floor=b.below();
            if(ground(l,floor))return b;
            var state=l.getBlockState(floor);
            if(!clear(l,floor)&&!state.is(net.minecraft.tags.BlockTags.LOGS)&&
                !BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_log"))return null;
            b=floor;
        }
        return null;
    }
    private static BlockPos fit(ServerLevel l,Realm r,Town t,BlockPos o,House h,int w){
        int min=999,max=-999;
        for(int dx=-w;dx<=w;dx++)for(int dz=-2;dz<=6;dz++){
            if(dz<0&&Math.abs(dx)>1)continue;
            var b=soil(l,o.getX()+dx,o.getZ()+dz);
            if(b==null||!l.getWorldBorder().isWithinBounds(b))return null;
            max=Math.max(max,b.getY());min=Math.min(min,b.getY());
            if(max-min>2)return null;
        }
        o=new BlockPos(o.getX(),max,o.getZ());
        if(l.isOutsideBuildHeight(o.above(7))||r.nearest(o.getX(),o.getZ())!=t)return null;
        for(int dx=-w;dx<=w;dx++)for(int dz=-2;dz<=6;dz++){
            if(dz<0&&Math.abs(dx)>1)continue;
            var b=o.offset(dx,0,dz);
            if(Scenery.claimed(r,b,null))return null;
            int y=soil(l,b.getX(),b.getZ()).getY();
            if(dz<0&&Math.abs(dx)<=1&&max-y>1)return null;
            for(int dy=y-max;dy<=Math.max(5,4+h.pitch);dy++){
                var pos=b.above(dy);
                if(!clear(l,pos)||r.justice.at(pos.asLong())!=null)return null;
            }
        }
        if(!l.getEntities((net.minecraft.world.entity.Entity)null,new AABB(o.offset(-3,-1,0)).expandTowards(6,7,6),e->true).isEmpty())return null;
        return o;
    }
    static boolean build(ServerLevel l,Marches.Ledger d,Town t,BlockPos o,House h,int w){
        var r=d.realm;
        var hostType=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("lotr:"+h.actor));
        if(hostType==null||!(hostType.create(l) instanceof Mob host))return false;
        var inn=new WaysideInn.Site();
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
        var desk=o.offset(1-w,0,2);var board=o.offset(w-1,0,2);
        var door=o.offset(w-2,0,3);var bed=o.offset(w-1,0,4);var chest=o.offset(-1,0,5);
        host.setNoAi(true);host.setPersistenceRequired();host.setInvulnerable(true);
        host.setCustomName(Component.literal(h.keeper+" · "+h.name));host.setCustomNameVisible(true);
        host.moveTo(desk.getX()+.5,desk.getY(),desk.getZ()+.5,180,0);
        if(!l.addFreshEntity(host))return false;
        inn.name=h.name;inn.keeper=h.keeper;inn.host=host.getStringUUID();inn.desk=desk.asLong();inn.board=board.asLong();
        for(int x=-w;x<=w;x++)for(int z=0;z<=6;z++){
            var pos=o.offset(x,0,z);
            // No excavation — support the low edge instead of flattening the hill.
            for(int n=1;n<=2&&clear(l,pos.below(n));n++)l.setBlock(pos.below(n),COBBLESTONE.defaultBlockState(),2);
            int top=h.pitch<=0?4:4+(w-Math.abs(x))*h.pitch/w;
            boolean side=Math.abs(x)==w,front=z==0,border=side||front||z==6;
            for(int y=0;y<=top;y++){
                Block b=AIR;
                if(y==top)b=h.roof;
                else if(border){
                    b=side&&(z%3==0)||front&&Math.abs(x)==1?h.post:h.wall;
                    if(y==1&&(side&&(z==1||z==4)||!side&&Math.abs(x)==w-1))b=h.glass;
                    if(y==0&&b!=h.post)b=trim;
                    if(y==3&&(side||front||h.pitch==0))b=h.post;
                    if(front&&y==2&&x==0)b=trim;
                    if(front&&x==0&&y<=1)b=AIR;
                }else if(y==3)b=h.post;
                else if(z==3&&(x!=w-2||y==2))b=h.wall;
                else if(z==1&&x==1-w&&y==0)b=h.wall;
                l.setBlock(pos.above(y),b.defaultBlockState(),2);
            }
            if(h.pitch==0&&(side&&z%3==0||border&&x==0))
                l.setBlock(pos.above(5),trim.defaultBlockState(),2);
            if(h.pitch==2&&x==0&&(front||z==6))l.setBlock(pos.above(top),h.post.defaultBlockState(),2);
            if(h.pitch>0&&border&&!side&&Math.abs(x)==1)l.setBlock(pos.above(top-1),trim.defaultBlockState(),2);
        }
        if(w==3){
            l.setBlock(o.offset(2,0,1),DARK_OAK_STAIRS.defaultBlockState(),2);
            l.setBlock(o.offset(-2,0,4),BOOKSHELF.defaultBlockState(),2);
            l.setBlock(o.offset(-2,1,4),LANTERN.defaultBlockState(),2);
        }
        l.setBlock(o.offset(1-w,2,1),LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true),2);
        for(int z:new int[]{0,1,2,4,5})l.setBlock(o.offset(0,0,z),runner.defaultBlockState(),2);
        if(w==3)l.setBlock(o.offset(1,0,5),DARK_OAK_STAIRS.defaultBlockState(),2);
        for(int z:new int[]{1,5})l.setBlock(o.offset(0,2,z),LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true),2);
        frontage(l,o,h);
        l.setBlock(board,LECTERN.defaultBlockState().setValue(LecternBlock.FACING,Direction.NORTH),2);
        var ds=SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING,Direction.SOUTH);
        l.setBlock(door,ds,2);l.setBlock(door.above(),ds.setValue(DoorBlock.HALF,DoubleBlockHalf.UPPER),2);
        var bs=h.bed.defaultBlockState().setValue(BedBlock.FACING,Direction.SOUTH);
        l.setBlock(bed,bs,2);l.setBlock(bed.south(),bs.setValue(BedBlock.PART,BedPart.HEAD),2);
        l.setBlock(chest,CHEST.defaultBlockState(),2);
        var room=new Justice.Room();room.tier=2;room.town=t.id;
        room.door=door.asLong();room.chest=chest.asLong();room.bed=bed.asLong();
        room.doorType=Wards.type(l,door);room.chestType=Wards.type(l,chest);room.bedType=Wards.type(l,bed);
        r.justice.attach(room,room.door,door.above().asLong(),room.chest,room.bed,bed.south().asLong());
        inn.room=room.id;r.inns.put(room.id,inn);d.setDirty();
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
