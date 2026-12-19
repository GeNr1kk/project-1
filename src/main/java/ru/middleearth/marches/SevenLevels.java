package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import static ru.middleearth.marches.Restoration.*;

/** Surveyed premises in the White City. Coordinates never grant access by themselves. */
final class SevenLevels {
    record Site(int tier,BlockPos key,BlockPos desk,String kind){
        TownWindow.Page page(){
            if(kind.startsWith("CITY_"))return TownWindow.Page.valueOf(kind);
            return switch(kind){
                case "market" -> TownWindow.Page.TRADE;
                case "library" -> TownWindow.Page.ADDRESSES;
                case "hall" -> TownWindow.Page.DISTRICTS;
                case "weaver" -> TownWindow.Page.WORK;
                default -> null;
            };
        }
    }
    static final Map<BlockPos,Site> sites=new HashMap<>();
    private static final Map<BlockPos,Site> desks=new HashMap<>();
    static {
        for(String line:file("seven")){
            var a=line.split(" ");
            var key=read(a[4]);
            var site=new Site(Integer.parseInt(a[0]),key,read(a[9]),a[1]);
            if(sites.put(key,site)!=null)throw new IllegalArgumentException(line);
            if(site.page()!=null&&desks.put(site.desk(),site)!=null)throw new IllegalArgumentException(line);
        }
        for(var room:Citadel.rooms.values())if(room.page()!=null){
            var f=room.fit();
            var desk=new Site(sites.get(f.key()).tier(),f.key(),f.station(),room.page().name());
            if(desks.put(desk.desk(),desk)!=null)throw new IllegalStateException(desk.toString());
        }
    }
    private static boolean active(ServerPlayer p,Site site){
        var level=p.serverLevel();
        if(site.desk().distToCenterSqr(p.position())>36||!StaticMap.middleEarth(level))return false;
        var town=Marches.ledger(p.server).realm.towns.get(MinasBakery.CITY);
        return town!=null&&town.interiors.contains(site.key.asLong())
            &&(!site.kind().startsWith("CITY_")||town.citadel.contains(site.key.asLong()))
            &&level.getBlockState(site.desk()).is(Blocks.CARTOGRAPHY_TABLE);
    }
    static boolean near(ServerPlayer p){
        for(var site:desks.values())if(active(p,site))return true;
        return false;
    }
    static boolean open(ServerPlayer p,BlockPos pos){
        var site=desks.get(pos);
        if(site==null||p.isSpectator()||p.isShiftKeyDown()||!active(p,site))return false;
        TownWindow.open(p,site.page());
        return true;
    }
}
