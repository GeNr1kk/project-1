package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import static ru.middleearth.marches.Realm.*;

final class Regions {
    private static final Set<LevelChunk> scanned=Collections.newSetFromMap(new WeakHashMap<>());
    static void assign(Town t,String culture){
        if(Objects.equals(t.culture,t.ruler))t.ruler=culture;
        t.culture=culture;
    }
    static String biome(String b){
        if(b.startsWith("shire")||b.equals("white_downs"))return "shire";
        if(b.startsWith("rohan")||Set.of("wold","adornland","entwash_mouth","dunland","nan_curunir").contains(b))return "rohan";
        if(b.startsWith("gondor")||b.startsWith("ithilien")||b.startsWith("lamedon")||b.startsWith("dor_en_ernil")
            ||Set.of("anduin_mouth","pelennor","pelargir","lebennin","lossarnach","imloth_melui","pinnath_gelin","blackroot_vale","harondor","tolfalas","andrast").contains(b))return "gondor";
        if(b.startsWith("blue_mountains")||b.startsWith("grey_mountains")||b.startsWith("misty_mountains")
            ||b.startsWith("red_mountains")||b.equals("erebor")||b.equals("iron_hills"))return "dwarves";
        if(b.startsWith("mordor")||b.startsWith("angmar")||b.startsWith("nurn")||Set.of("gorgoroth","udun","morgul_vale","nan_ungol","dol_guldur","mirkwood_corrupted","dagorlad").contains(b))return "mordor";
        if(b.startsWith("rivendell")||b.startsWith("lindon")||b.startsWith("lothlorien")||b.startsWith("woodland_realm")||b.equals("mirkwood_north")||b.equals("eregion"))return "elven";
        if(b.startsWith("rhun")||b.startsWith("dorwinion"))return "east";
        if(b.startsWith("far_harad")||b.startsWith("tauredain")||b.equals("half_troll_forest"))return "jungle";
        if(b.contains("harad")||b.startsWith("umbar")||b.equals("harnedor"))return "harad";
        if(b.startsWith("forodwaith")||b.equals("tundra"))return "snow";
        if(b.startsWith("bree")||b.startsWith("eriador")||b.equals("dale")||b.equals("chetwood"))return "bree";
        return null;
    }
    static String at(ServerLevel l,BlockPos center){
        if(l.hasChunkAt(center)){
            var key=l.getBiome(center).unwrapKey().orElseThrow().location();
            var found=biome(key.getPath());
            if(found!=null)return found;
        }
        return SettlementAtlas.index().byId().values().stream().filter(s->s.plan()!=SettlementAtlas.Plan.RUIN)
            .min(Comparator.comparingDouble(s->Math.hypot(center.getX()-s.x(),center.getZ()-s.z())))
            .map(SettlementAtlas::culture).orElse("bree");
    }
    static void load(ServerLevel l,Marches.Ledger d){
        for(var site:SettlementAtlas.index().byId().values())SettlementAtlas.register(site,d);
        for(var t:d.realm.towns.values()){
            if(!t.external&&!SettlementAtlas.index().byId().containsKey(t.id)&&!t.regional){
                t.regional=true;d.setDirty();
            }
            if(WestRoad.town(t.id)&&!t.westSettled){WestRoad.settle(t);d.setDirty();}
            if(t.regional)AtlasVillages.include(t.id);
            if(MarketSites.seed(t))d.setDirty();
            if(Society.seed(t))d.setDirty();
        }
    }
    static void scan(ServerLevel l,Marches.Ledger d){
        var registry=l.registryAccess().registryOrThrow(Registries.STRUCTURE);
        for(var player:l.players()){
            var c=player.chunkPosition();
            for(int dx=-6;dx<=6;dx++)for(int dz=-6;dz<=6;dz++){
                var chunk=l.getChunkSource().getChunkNow(c.x+dx,c.z+dz);
                if(chunk==null||!scanned.add(chunk))continue;
                for(var entry:chunk.getAllStarts().entrySet()){
                    var key=registry.getKey(entry.getKey());
                    if(key==null||!entry.getValue().isValid())continue;
                    String kind=key.getPath();
                    boolean village=kind.contains("village");
                    boolean camp=kind.endsWith("_tent")||kind.endsWith("_outpost");
                    if(!(key.getNamespace().equals("lotr")&&(village||camp)
                            ||key.getNamespace().equals("minecraft")&&kind.startsWith("village_")))continue;
                    var center=entry.getValue().getBoundingBox().getCenter();
                    var bounds=entry.getValue().getBoundingBox();
                    if(StaticMap.nearCity(bounds.minX(),bounds.minZ(),bounds.maxX(),bounds.maxZ(),300))continue;
                    String id="region_"+cpos(chunk);
                    var realm=d.realm;
                    if(realm.towns.containsKey(id)||realm.towns.values().stream().anyMatch(t->t.distance(center.getX(),center.getZ())<48))continue;
                    String culture=null;
                    if(key.getNamespace().equals("lotr")&&kind.equals("legacy_village")&&!entry.getValue().getPieces().isEmpty()){
                        var context=net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext.fromLevel(l);
                        var piece=entry.getValue().getPieces().getFirst().createTag(context);
                        culture=biome(piece.getString("Biome").replace("lotr:",""));
                    }
                    if(culture==null)culture=at(l,center);
                    realm.town(id,(camp?"Лагерь":"Поселение")+" · "+Society.label(culture)+" "+center.getX()+" "+center.getZ(),culture,center.getX(),center.getZ(),0,0,false);
                    var t=realm.towns.get(id);
                    t.regional=true;t.atlasVillage=village;t.fixedCity=camp;
                    AtlasVillages.include(id);Society.seed(t);d.setDirty();
                    if(net.neoforged.fml.ModList.get().isLoaded("millenaire"))AtlasVillages.sync(l,t);
                }
            }
        }
    }
    private static String cpos(LevelChunk chunk){return chunk.getPos().x+"_"+chunk.getPos().z;}
}
