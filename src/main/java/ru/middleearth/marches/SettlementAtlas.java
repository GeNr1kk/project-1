package ru.middleearth.marches;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

final class SettlementAtlas {
    enum Plan {
        NATIVE(0), GATE(23), VILLAGE(35), CITY(74), PORT(58), FORT(45), HALL(40), RUIN(44);
        final int radius;
        Plan(int radius) { this.radius=radius; }
    }
    enum Style { SHIRE, NORTH, ROHAN, GONDOR, ELVEN, DWARVEN, SHADOW, EAST, HARAD, JUNGLE, SNOW }
    record Site(String id,String name,int x,int z,Style style,Plan plan) {}
    record Entry(Style style,Plan plan) {}
    record Index(Map<String,Site> byId,Map<Long,List<Site>> byChunk,Map<Long,List<Site>> approach) {}
    private static class Holder { static final Index DATA=load(); }
    static Index index() { return Holder.DATA; }

    private static Index load() {
        if(!ModList.get().isLoaded("lotr")) return new Index(Map.of(),Map.of(),Map.of());
        Map<String,Entry> entries=new LinkedHashMap<>();
        try(var stream=Objects.requireNonNull(SettlementAtlas.class.getResourceAsStream("/marches/atlas.tsv"));
            var reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))) {
            for(String line:reader.lines().toList()) {
                if(line.isBlank() || line.startsWith("#")) continue;
                String[] row=line.split("\\s+");
                Entry entry=new Entry(Style.valueOf(row[0]),Plan.valueOf(row[1]));
                for(int i=2;i<row.length;i++) if(entries.put(row[i],entry)!=null)
                    throw new IllegalStateException("Duplicate settlement "+row[i]);
            }
        } catch(IOException ex) { throw new UncheckedIOException(ex); }
        return NativeMap.resolve(entries);
    }

    // Keep LOTR linkage out of the standalone fallback. The very same records drive the LOTR travel map.
    private static class NativeMap {
        static Index resolve(Map<String,Entry> entries) {
            Map<String,Site> sites=new TreeMap<>();
            Map<Long,List<Site>> chunks=new HashMap<>(), approach=new HashMap<>();
            for(var marker:lotr.modern.world.w.adN) {
                Entry entry=entries.remove(marker.id());
                if(entry==null) continue;
                Site site=new Site(marker.id(),marker.name(),marker.x(),marker.z(),entry.style(),entry.plan());
                sites.put(site.id(),site);
                addApproach(approach,site,site.x,site.z);
                if(site.id.equals("helms_deep")) addApproach(approach,site,HORNBURG_X,HORNBURG_Z);
                int radius=site.plan.radius;
                if(radius==0) continue;
                for(int cx=(site.x-radius)>>4;cx<=(site.x+radius)>>4;cx++)
                    for(int cz=(site.z-radius)>>4;cz<=(site.z+radius)>>4;cz++)
                        chunks.computeIfAbsent(ChunkPos.asLong(cx,cz),k->new ArrayList<>()).add(site);
            }
            if(!entries.isEmpty()) throw new IllegalStateException("Unresolved LOTR waypoints "+entries.keySet());
            return new Index(Collections.unmodifiableMap(sites),Map.copyOf(chunks),Map.copyOf(approach));
        }
    }
    private static void addApproach(Map<Long,List<Site>> cells,Site site,int x,int z) {
        for(int cx=(x-112)>>8;cx<=(x+112)>>8;cx++)
            for(int cz=(z-112)>>8;cz<=(z+112)>>8;cz++) {
                var nearby=cells.computeIfAbsent(ChunkPos.asLong(cx,cz),k->new ArrayList<>());
                if(!nearby.contains(site)) nearby.add(site);
            }
    }
    static boolean nativeChunk(int cx,int cz) { return lotr.modern.world.genst.b.V(cx,cz)!=null; }

    // Garrison anchor within the native masonry.
    static final int HORNBURG_X=40904, HORNBURG_Z=49160;
    static void visit(ServerPlayer player,Marches.Ledger data) {
        if(!data.realm.dimension.equals("lotr:middle_earth")) return;
        for(Site site:index().approach.getOrDefault(ChunkPos.asLong(player.getBlockX()>>8,player.getBlockZ()>>8),List.of())) {
            boolean atMarker=Math.hypot(player.getX()-site.x,player.getZ()-site.z)<=112;
            boolean atKeep=site.id.equals("helms_deep") && Math.hypot(player.getX()-HORNBURG_X,player.getZ()-HORNBURG_Z)<=112;
            if(!atMarker && !atKeep) continue;
            var citizen=data.realm.citizen(player.getStringUUID());
            if(citizen.discovered.add(site.id)) {
                BookMenu.event(player,RedBook.Task.ROADS);
                HeroProgress.reward(player,Chronicle.Source.ROADS,40+citizen.hero.paths.points(Paths.Effect.DISCOVER));
                player.sendSystemMessage(Component.literal("Открыто место · ").append(Component.translatable("lotr.waypoint."+site.id)));
                data.setDirty();
            }
            register(site,data);
        }
    }

    static void register(Site site,Marches.Ledger data) {
        if(data.realm.towns.containsKey(site.id) || site.plan==Plan.RUIN || !StaticMap.villageAllowed(site)) return;
        String culture=culture(site);
        create(site,data,culture);
    }
    static String culture(Site site){
        return switch(site.style) {
            case SHIRE -> "shire"; case DWARVEN -> "dwarves"; case SHADOW -> "mordor";
            case NORTH -> "bree"; default -> site.style.name().toLowerCase(Locale.ROOT);
        };
    }
    private static void create(Site site,Marches.Ledger data,String culture){
        data.realm.town(site.id,site.name,culture,site.x,site.z,0,0,site.plan==Plan.PORT);
        configure(data.realm.towns.get(site.id),site);
        data.setDirty();
    }

    static void configure(Realm.Town town,Site site){
        Regions.assign(town,culture(site));
        town.fixedCity=fixed(site);
        town.atlasVillage=site.plan==Plan.VILLAGE&&StaticMap.villageAllowed(site);
        if(town.grows()&&!town.villageProjectsInitialized){
            town.millOperating=town.millOperating||town.built>=2;
            town.villageProjectsInitialized=true;
        }
    }
    static boolean fixed(Site site) {
        return site.plan!=Plan.VILLAGE && !Set.of("hobbiton","archet","combe","staddle").contains(site.id);
    }
    static int describe(net.minecraft.commands.CommandSourceStack source,String value) {
        var sites=index().byId;
        if(sites.isEmpty()) {
            source.sendFailure(Component.literal("Для атласа нужна карта LOTR DL.")); return 0;
        }
        if(value.isBlank() || value.matches("[0-9]{1,3}")) {
            long generated=sites.values().stream().filter(s->s.plan!=Plan.NATIVE && StaticMap.villageAllowed(s)).count();
            int pages=(sites.size()+11)/12, page=value.isBlank()?1:Integer.parseInt(value);
            if(page<1 || page>pages) { source.sendFailure(Component.literal("Страницы 1–"+pages)); return 0; }
            source.sendSuccess(()->Component.literal("Атлас Средиземья · "+sites.size()+" меток, застройка дополнения у "+generated+" · "+page+"/"+pages),false);
            sites.values().stream().skip((page-1)*12L).limit(12).forEach(site->source.sendSuccess(()->
                Component.translatable("lotr.waypoint."+site.id).append("  "+site.x+", "+site.z)
                .withStyle(s->s.withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,"/marches atlas "+site.id))),false));
            if(page<pages) source.sendSuccess(()->Component.literal("Следующая страница →").withStyle(s->s.withColor(net.minecraft.ChatFormatting.GOLD)
                    .withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.RUN_COMMAND,"/marches atlas "+(page+1)))),false);
            return sites.size();
        }
        Site site=sites.get(value);
        if(site==null) { source.sendFailure(Component.literal("В атласе нет метки "+value)); return 0; }
        String plan=switch(site.plan) {
            case NATIVE -> "Застройка LOTR DL";
            case CITY -> "Город за стенами";
            case VILLAGE -> StaticMap.villageAllowed(site)?"Деревня":"Путевая метка на открытой местности";
            case PORT -> "Порт с причалом";
            case FORT -> "Крепость";
            case GATE -> "Укреплённые ворота";
            case HALL -> "Чертоги";
            case RUIN -> "Руины";
        };
        source.sendSuccess(()->Component.translatable("lotr.waypoint."+site.id).append(" · "+plan+" · X "+site.x+" · Z "+site.z+" · lotr:middle_earth"),false);
        var route=Moria.of(site.id);
        if(route!=null)source.sendSuccess(()->Component.literal("Проводник у входа · Y "+route.gate.getY()+" · Подземный рынок · "+route.market().toShortString()),false);
        if(site.id.equals("helms_deep")) source.sendSuccess(()->Component.literal("Стены Хорнбурга · X "+HORNBURG_X+" · Z "+HORNBURG_Z+" · рядом с площадкой прибытия"),false);
        return 1;
    }
}
