package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Paths.Effect.*;

/** Save keys remain stable when the English display names change. */
final class Paths {
    record Path(String title,String subtitle,int color) {}
    static final List<Path> ALL=List.of(
        new Path("Воин","Воин · Всадники Рохана",0xff843620),
        new Path("Страж","Страж · Белая башня",0xff405372),
        new Path("Следопыт","Следопыт · Дунэдайн",0xff355b35),
        new Path("Мастер","Ремесло · Эребор",0xff734522),
        new Path("Взломщик","Взломщик · Тихие тропы",0xff59406a),
        new Path("Торговец","Торговец · Дороги Дейла",0xff805324));
    enum Effect {
        ERRAND("Опыт за поручение или покупку со скидкой",""), ROUGH("Эффективность движения по трудной местности"," п. п."),
        SWIM("Эффективность движения в воде"," п. п."), OXYGEN("Запас дыхания под водой"," ур."),
        DIG("Эффективность подходящего инструмента",""), JUMP("Сила прыжка","%"),
        DAMAGE("Урон в ближнем бою", ""), SPEED("Скорость атаки", "%"),
        KILL("Опыт за победу над врагом", ""), SWEEP("Доля урона по соседним целям", "%"),
        ARMOR("Броня", ""), TOUGH("Твёрдость брони", ""), HEALTH("Максимум здоровья", ""),
        RESIST("Стойкость к отбрасыванию", "%"), DISCOVER("Опыт за новое место", ""),
        RUN("Скорость движения", "%"), FALL("Безопасная высота падения в блоках", ""),
        RUMOR("Слухи · бонус D20", ""), RUMOR_TIME("Ожидание между расспросами", " с"),
        MINE("Скорость разрушения блоков", "%"), REACH("Дальность работы с блоками", " бл."),
        WATER("Скорость добычи под водой от обычной", "%"),
        LOCK("Тайники · бонус D20", ""), LOCK_TIME("Ожидание между попытками открыть тайник", " с"),
        SNEAK("Скорость крадучись от обычной", "%"), TRADE("Опыт за торговлю", ""),
        BARGAIN("Торг · бонус D20", ""), RETRY("Ожидание между попытками торга", " с"),
        DURATION("Срок действия скидки", " с"), DISCOUNT("Скидка при успешном торге", " п. п.");
        final String label,unit;
        Effect(String label,String unit){this.label=label;this.unit=unit;}
    }
    record Node(String id,String name,Effect effect,double amount) {
        String format(double value){
            String number=java.math.BigDecimal.valueOf(value).stripTrailingZeros().toPlainString().replace('.',',');
            return (value>0?"+":"")+number+effect.unit;
        }
        String description(){return effect.label+" "+format(amount)+".";}
    }
    static final int[] COST={1,1,1,2,2,3,3,4,5};
    static final List<Node> BASE=List.of(
        new Node("muster","The Muster",KILL,2),
        new Node("grip","Steady Grip",DAMAGE,0.5),
        new Node("tempo","Rider’s Rhythm",SPEED,4),
        new Node("arc","Wide Arc",SWEEP,10),
        new Node("vanguard","Vanguard",KILL,3),
        new Node("mark","Might of the Mark",DAMAGE,0.5),
        new Node("gallop","Wild Gallop",SPEED,6),
        new Node("eored","Éored",SWEEP,15),
        new Node("marshal","Marshal of Rohan",DAMAGE,1),

        new Node("watch","First Watch",ARMOR,1),
        new Node("stone","Stone Resolve",RESIST,5),
        new Node("heart","Stout Heart",HEALTH,1),
        new Node("rampart","Rampart",TOUGH,1),
        new Node("mail","Silver Mail",ARMOR,1),
        new Node("wall","Unbroken Line",RESIST,10),
        new Node("endure","Enduring Vigil",HEALTH,1),
        new Node("citadel","Citadel Guard",TOUGH,1),
        new Node("tower","Warden of the Tower",HEALTH,2),

        new Node("road","The Road Goes On",DISCOVER,5),
        new Node("stride","Long Stride",RUN,2),
        new Node("ear","Keen Ear",RUMOR,1),
        new Node("landing","Gentle Landing",FALL,1),
        new Node("news","Tidings",RUMOR_TIME,-5),
        new Node("wind","West Wind",RUN,3),
        new Node("lore","Woodland Lore",RUMOR,1),
        new Node("stars","Under the Stars",DISCOVER,10),
        new Node("north","Ranger of the North",FALL,2),

        new Node("apprentice","Apprentice",MINE,5),
        new Node("chisel","Fine Chisel",MINE,10),
        new Node("ford","River Stone",WATER,10),
        new Node("scale","Mason’s Measure",REACH,0.25),
        new Node("wells","Deep Wells",WATER,15),
        new Node("granite","Granite Vein",MINE,10),
        new Node("sunken","Sunken Halls",WATER,20),
        new Node("arches","Vaulted Arches",REACH,0.25),
        new Node("erebor","Master of Erebor",MINE,15),

        new Node("key","Little Key",LOCK,1),
        new Node("feet","Quiet Feet",SNEAK,5),
        new Node("patience","Patience",LOCK_TIME,-1),
        new Node("leaf","Falling Leaf",FALL,1),
        new Node("click","Faint Click",LOCK,1),
        new Node("shadow","In the Shadows",SNEAK,10),
        new Node("fingers","Nimble Fingers",LOCK_TIME,-1),
        new Node("moon","Moonless Night",SNEAK,10),
        new Node("barrel","Barrel Rider",LOCK,1),

        new Node("stall","Market Stall",TRADE,2),
        new Node("voice","Silver Tongue",BARGAIN,1),
        new Node("terms","Fair Terms",DURATION,30),
        new Node("return","Return Visit",RETRY,-10),
        new Node("tally","Tally Book",TRADE,3),
        new Node("handshake","Firm Handshake",BARGAIN,1),
        new Node("promise","Word of Honour",DURATION,30),
        new Node("caravan","Caravan Master",RETRY,-10),
        new Node("dale","Merchant of Dale",DISCOUNT,5));

    record Specialty(String title,List<Node> nodes) {}
    record Link(String title,int a,int b,List<Node> nodes) {
        int partner(int school){return a==school?b:a;}
    }
    static final List<Specialty> SPECIALTIES=List.of(
        new Specialty("Дуэлянт",List.of(
            new Node("duelist_0","First Salute",SPEED,2),
            new Node("duelist_1","Light Step",RUN,1),
            new Node("duelist_2","Riposte",DAMAGE,0.25),
            new Node("duelist_3","Measured Cut",KILL,1),
            new Node("duelist_4","Quick Feint",SPEED,2),
            new Node("duelist_5","True Edge",DAMAGE,0.25),
            new Node("duelist_6","Second Wind",HEALTH,1),
            new Node("duelist_7","Perfect Tempo",SPEED,3),
            new Node("duelist_8","Last Word",DAMAGE,0.5))),
        new Specialty("Капитан",List.of(
            new Node("captain_0","Rally",KILL,2),
            new Node("captain_1","Drum Beat",SWEEP,5),
            new Node("captain_2","Standard Bearer",ARMOR,1),
            new Node("captain_3","Firm Ground",RESIST,4),
            new Node("captain_4","Wheel About",SWEEP,5),
            new Node("captain_5","Battle Cry",KILL,2),
            new Node("captain_6","Home Guard",HEALTH,1),
            new Node("captain_7","Riders United",SWEEP,5),
            new Node("captain_8","Golden Banner",DAMAGE,0.5))),
        new Specialty("Бастион",List.of(
            new Node("bastion_0","Cornerstone",RESIST,3),
            new Node("bastion_1","Gatehouse",ARMOR,1),
            new Node("bastion_2","Iron Pins",TOUGH,1),
            new Node("bastion_3","Outer Court",RESIST,4),
            new Node("bastion_4","Inner Court",HEALTH,1),
            new Node("bastion_5","High Parapet",ARMOR,1),
            new Node("bastion_6","Crenels",TOUGH,1),
            new Node("bastion_7","Keep",RESIST,5),
            new Node("bastion_8","Living Fortress",HEALTH,2))),
        new Specialty("Дозорный",List.of(
            new Node("sentinel_0","Dawn Bell",HEALTH,1),
            new Node("sentinel_1","Swift Relief",RUN,1),
            new Node("sentinel_2","Beacon Keeper",DISCOVER,2),
            new Node("sentinel_3","Long Vigil",RESIST,5),
            new Node("sentinel_4","Safe Descent",FALL,1),
            new Node("sentinel_5","White Lantern",ARMOR,1),
            new Node("sentinel_6","Tower Stairs",RUN,1),
            new Node("sentinel_7","Night Patrol",KILL,2),
            new Node("sentinel_8","First Light",HEALTH,2))),
        new Specialty("Разведчик",List.of(
            new Node("scout_0","Fresh Tracks",DISCOVER,3),
            new Node("scout_1","Hidden Ford",SNEAK,3),
            new Node("scout_2","Hill Runner",RUN,1),
            new Node("scout_3","Deep Roots",FALL,1),
            new Node("scout_4","Far Horizon",DISCOVER,4),
            new Node("scout_5","Deer Trail",SNEAK,4),
            new Node("scout_6","Sure Foot",RUN,1),
            new Node("scout_7","Pathfinder",DISCOVER,5),
            new Node("scout_8","Grey Wanderer",RUN,2))),
        new Specialty("Вестник",List.of(
            new Node("herald_0","Local Guide",RUMOR_TIME,-2),
            new Node("herald_1","Road Letters",RUN,1),
            new Node("herald_2","Quiet Counsel",RUMOR,1),
            new Node("herald_3","Inn Tales",TRADE,2),
            new Node("herald_4","Waystone",DISCOVER,4),
            new Node("herald_5","Open Doors",RUMOR_TIME,-2),
            new Node("herald_6","Long Memory",DISCOVER,4),
            new Node("herald_7","Trusted Voice",DURATION,15),
            new Node("herald_8","Herald of the West",RUMOR,1))),
        new Specialty("Зодчий",List.of(
            new Node("mason_0","Chalk Line",MINE,4),
            new Node("mason_1","Plumb Bob",FALL,1),
            new Node("mason_2","Scaffold",REACH,0.25),
            new Node("mason_3","Limestone",MINE,5),
            new Node("mason_4","Keystone",RESIST,3),
            new Node("mason_5","Broad Arch",MINE,5),
            new Node("mason_6","High Gallery",HEALTH,1),
            new Node("mason_7","Master Plan",REACH,0.25),
            new Node("mason_8","Hall of Kings",MINE,10))),
        new Specialty("Рудокоп",List.of(
            new Node("miner_0","Ore Seam",MINE,5),
            new Node("miner_1","Shaft Light",WATER,5),
            new Node("miner_2","Stone Lung",HEALTH,1),
            new Node("miner_3","Flooded Pit",WATER,5),
            new Node("miner_4","Prospector",MINE,5),
            new Node("miner_5","River Silver",WATER,5),
            new Node("miner_6","Beneath the Lake",MINE,10),
            new Node("miner_7","Black Marble",WATER,5),
            new Node("miner_8","Heart of the Deep",MINE,10))),
        new Specialty("Тень",List.of(
            new Node("shade_0","Soft Leather",SNEAK,3),
            new Node("shade_1","Low Profile",RUN,1),
            new Node("shade_2","Rooftops",FALL,1),
            new Node("shade_3","Cat Walk",SNEAK,3),
            new Node("shade_4","Dark Alley",DISCOVER,3),
            new Node("shade_5","Slip Away",RUN,1),
            new Node("shade_6","Silent Landing",SNEAK,4),
            new Node("shade_7","Night Wind",FALL,1),
            new Node("shade_8","Unseen",SNEAK,5))),
        new Specialty("Ключник",List.of(
            new Node("keeper_0","Brass Key",LOCK,1),
            new Node("keeper_1","Old Hinges",SNEAK,3),
            new Node("keeper_2","Wax Seal",TRADE,1),
            new Node("keeper_3","Whispered Code",RUMOR_TIME,-2),
            new Node("keeper_4","Clever Hands",LOCK_TIME,-1),
            new Node("keeper_5","Safe Passage",SNEAK,3),
            new Node("keeper_6","Hidden Drawer",DISCOVER,4),
            new Node("keeper_7","Secret Ledger",TRADE,2),
            new Node("keeper_8","Vault Keeper",LOCK,1))),
        new Specialty("Посредник",List.of(
            new Node("broker_0","First Offer",TRADE,1),
            new Node("broker_1","Fine Print",DURATION,15),
            new Node("broker_2","Market Gossip",RETRY,-5),
            new Node("broker_3","Better Terms",RUMOR,1),
            new Node("broker_4","Good Faith",BARGAIN,1),
            new Node("broker_5","Short Recess",RETRY,-5),
            new Node("broker_6","Fair Share",DISCOUNT,1),
            new Node("broker_7","Signed Deed",DURATION,30),
            new Node("broker_8","Royal Charter",DISCOUNT,2))),
        new Specialty("Фактор",List.of(
            new Node("factor_0","New Port",TRADE,2),
            new Node("factor_1","Pack Train",DISCOVER,3),
            new Node("factor_2","Local Goods",DURATION,20),
            new Node("factor_3","Steady Pace",RUN,1),
            new Node("factor_4","Open Market",TRADE,2),
            new Node("factor_5","Wayside Inn",RETRY,-10),
            new Node("factor_6","Trade Route",DISCOVER,5),
            new Node("factor_7","Long Contract",DURATION,40),
            new Node("factor_8","Golden Road",TRADE,4))));

    static final List<Link> LINKS=List.of(
        new Link("Страж каравана",0,5,List.of(
            new Node("escort_0","Paid Watch",KILL,2),
            new Node("escort_1","Safe Roads",TRADE,2),
            new Node("escort_2","Captain’s Bargain",BARGAIN,1))),
        new Link("Тайный агент",5,4,List.of(
            new Node("agent_0","Private Sale",TRADE,2),
            new Node("agent_1","Old Contacts",RUMOR,1),
            new Node("agent_2","Sealed Pact",LOCK,1))),
        new Link("Ловчий",4,2,List.of(
            new Node("tracker_0","Hushed Step",SNEAK,4),
            new Node("tracker_1","Secret Trail",DISCOVER,5),
            new Node("tracker_2","Forest Whispers",RUMOR,1))),
        new Link("Хранитель границ",2,1,List.of(
            new Node("warden_0","Border Post",DISCOVER,3),
            new Node("warden_1","High Pass",FALL,1),
            new Node("warden_2","Wild Resolve",HEALTH,2))),
        new Link("Инженер",1,3,List.of(
            new Node("engineer_0","Stone Brace",MINE,5),
            new Node("engineer_1","Deep Foundation",ARMOR,1),
            new Node("engineer_2","Fortress Builder",REACH,0.25))),
        new Link("Кузнец дружины",3,0,List.of(
            new Node("smith_0","Forge Rhythm",MINE,5),
            new Node("smith_1","Tempered Steel",TOUGH,1),
            new Node("smith_2","Anvil Song",DAMAGE,0.5))));

    static final int SPECIAL=BASE.size(), HYBRID=SPECIAL+9*SPECIALTIES.size();
    // Preserve the first 180 wire IDs. Each advanced trail starts at an existing capstone.
    static final int CROWN=HYBRID+3*LINKS.size(), MASTERY=CROWN+9*ALL.size(), CONCORD=MASTERY+6*SPECIALTIES.size();
    record Trail(String title,int parent,List<Node> nodes) {}
    static final List<Trail> TRAILS=List.of(
        new Trail("Честь дружины",0*9+8,List.of(
            new Node("honour_0","First Oath",ERRAND,2),
            new Node("honour_1","Steel Nerve",RESIST,2),
            new Node("honour_2","Fleet Hands",SPEED,1),
            new Node("honour_3","Dust and Thunder",ROUGH,3),
            new Node("honour_4","Earned Spurs",KILL,1),
            new Node("honour_5","Ride Together",SWEEP,4),
            new Node("honour_6","Veteran Guard",HEALTH,1),
            new Node("honour_7","Forth at Dawn",SPEED,2),
            new Node("honour_8","Lord of the Mark",DAMAGE,0.5))),
        new Trail("Клятва башни",1*9+8,List.of(
            new Node("oath_0","Pale Stone",ERRAND,2),
            new Node("oath_1","Tower Steps",ROUGH,3),
            new Node("oath_2","Bronze Clasp",RESIST,3),
            new Node("oath_3","Warden’s Call",DISCOVER,2),
            new Node("oath_4","Ancient Masonry",TOUGH,1),
            new Node("oath_5","Ring of Walls",ARMOR,1),
            new Node("oath_6","Hallowed Ground",RESIST,3),
            new Node("oath_7","The Last Gate",ERRAND,3),
            new Node("oath_8","White Mountain",HEALTH,2))),
        new Trail("Дикие земли",2*9+8,List.of(
            new Node("wild_0","Beyond the Ford",DISCOVER,2),
            new Node("wild_1","Wolf Paths",ROUGH,4),
            new Node("wild_2","Cairn Reader",RUMOR_TIME,-1),
            new Node("wild_3","Fox Leap",JUMP,1),
            new Node("wild_4","Tarn Crossing",SWIM,4),
            new Node("wild_5","Pine Ridge",FALL,1),
            new Node("wild_6","Kingfisher",OXYGEN,1),
            new Node("wild_7","Storm Trail",RUN,1),
            new Node("wild_8","Uncharted Lands",DISCOVER,6))),
        new Trail("Гильдия мастеров",3*9+8,List.of(
            new Node("guild_0","Guild Seal",ERRAND,2),
            new Node("guild_1","Chalk Mark",MINE,3),
            new Node("guild_2","Survey Stakes",ROUGH,2),
            new Node("guild_3","Sounding Stone",DIG,1),
            new Node("guild_4","River Cut",WATER,3),
            new Node("guild_5","Craftsman’s Due",TRADE,1),
            new Node("guild_6","Underpinning",RESIST,2),
            new Node("guild_7","Great Work",MINE,5),
            new Node("guild_8","Stonewright",REACH,0.25))),
        new Trail("Покров ночи",4*9+8,List.of(
            new Node("veil_0","Shuttered Window",SNEAK,2),
            new Node("veil_1","Slipstream",SWIM,3),
            new Node("veil_2","Read the Room",RUMOR_TIME,-1),
            new Node("veil_3","Quiet Roof",JUMP,1),
            new Node("veil_4","Inside Word",TRADE,1),
            new Node("veil_5","Silk Rope",FALL,1),
            new Node("veil_6","False Bottom",DISCOVER,2),
            new Node("veil_7","Midnight Errand",ERRAND,4),
            new Node("veil_8","Invisible Hand",LOCK,1))),
        new Trail("Купеческая лига",5*9+8,List.of(
            new Node("exchange_0","Letters of Credit",TRADE,1),
            new Node("exchange_1","High Street",ERRAND,2),
            new Node("exchange_2","Town Crier",DURATION,10),
            new Node("exchange_3","Weigh House",RETRY,-3),
            new Node("exchange_4","Foreign Coin",DISCOVER,2),
            new Node("exchange_5","Open Ledger",TRADE,1),
            new Node("exchange_6","Regular Route",RUN,1),
            new Node("exchange_7","Bond of Trust",DURATION,15),
            new Node("exchange_8","Master of Coin",DISCOUNT,1))),
        new Trail("Первый клинок",SPECIAL+0*9+8,List.of(
            new Node("tempo2_0","Measured Breath",SPEED,1),
            new Node("tempo2_1","Side Step",ROUGH,3),
            new Node("tempo2_2","Opening Move",KILL,1),
            new Node("tempo2_3","Last Measure",DAMAGE,0.25),
            new Node("tempo2_4","Counter Tempo",JUMP,1),
            new Node("tempo2_5","Grand Salute",SPEED,3))),
        new Trail("Знаменосец",SPECIAL+1*9+8,List.of(
            new Node("host_0","Pennant",KILL,1),
            new Node("host_1","Rallying Horn",SWEEP,3),
            new Node("host_2","Steady Ranks",RESIST,3),
            new Node("host_3","Wing of Riders",SPEED,1),
            new Node("host_4","Oathkeeper",ERRAND,3),
            new Node("host_5","Banner of Dawn",HEALTH,1))),
        new Trail("Стена крепости",SPECIAL+2*9+8,List.of(
            new Node("keep_0","Granite Heart",RESIST,2),
            new Node("keep_1","Watchful Rest",HEALTH,1),
            new Node("keep_2","Heavy Stone",TOUGH,1),
            new Node("keep_3","Tower Crown",ARMOR,1),
            new Node("keep_4","Solid Ground",ROUGH,4),
            new Node("keep_5","Iron Citadel",RESIST,5))),
        new Trail("Хранитель огней",SPECIAL+3*9+8,List.of(
            new Node("beacon_0","Light the Beacon",ERRAND,2),
            new Node("beacon_1","Beacon Chain",DISCOVER,3),
            new Node("beacon_2","Peak Watch",FALL,1),
            new Node("beacon_3","Mountain Road",ROUGH,4),
            new Node("beacon_4","First Warning",KILL,1),
            new Node("beacon_5","Dawn Runner",RUN,2))),
        new Trail("Соколиный глаз",SPECIAL+4*9+8,List.of(
            new Node("hawk_0","High Trail",DISCOVER,3),
            new Node("hawk_1","Through Bracken",ROUGH,4),
            new Node("hawk_2","Long Sight",ERRAND,2),
            new Node("hawk_3","Crag Walker",JUMP,1),
            new Node("hawk_4","Feather Step",SNEAK,2),
            new Node("hawk_5","Eagle Heights",DISCOVER,5))),
        new Trail("Посланник",SPECIAL+5*9+8,List.of(
            new Node("envoy_0","Sealed Letter",ERRAND,3),
            new Node("envoy_1","Swift Tidings",DURATION,10),
            new Node("envoy_2","Many Tongues",RUMOR_TIME,-1),
            new Node("envoy_3","Fresh Mount",RUN,1),
            new Node("envoy_4","Word of Peace",TRADE,1),
            new Node("envoy_5","Voice of the Realm",RUMOR,1))),
        new Trail("Строитель залов",SPECIAL+6*9+8,List.of(
            new Node("arch_0","Vault Key",MINE,3),
            new Node("arch_1","Dry Stone",DIG,1),
            new Node("arch_2","Open Span",ERRAND,2),
            new Node("arch_3","Marble Column",MINE,4),
            new Node("arch_4","Steady Scaffold",RESIST,3),
            new Node("arch_5","Cathedral Hall",REACH,0.25))),
        new Trail("Искатель глубин",SPECIAL+7*9+8,List.of(
            new Node("abyss_0","Riverbed",WATER,3),
            new Node("abyss_1","Pearl Diver",SWIM,4),
            new Node("abyss_2","Lode Finder",DIG,1),
            new Node("abyss_3","Submerged Vault",OXYGEN,1),
            new Node("abyss_4","Blue Crystal",WATER,4),
            new Node("abyss_5","Hidden Mithril",MINE,6))),
        new Trail("Ночной гость",SPECIAL+8*9+8,List.of(
            new Node("ghost_0","Dim Lantern",SNEAK,2),
            new Node("ghost_1","Behind the Curtain",ROUGH,2),
            new Node("ghost_2","Gutter Run",RUN,1),
            new Node("ghost_3","Long Shadow",SNEAK,2),
            new Node("ghost_4","Back Stair",JUMP,1),
            new Node("ghost_5","Vanish",SNEAK,3))),
        new Trail("Хранитель тайников",SPECIAL+9*9+8,List.of(
            new Node("vault_0","Secret Sign",ERRAND,2),
            new Node("vault_1","False Panel",DISCOVER,3),
            new Node("vault_2","Quiet Question",RUMOR_TIME,-1),
            new Node("vault_3","Covered Passage",SNEAK,2),
            new Node("vault_4","Buried Record",TRADE,1),
            new Node("vault_5","Final Tumbler",LOCK_TIME,-1))),
        new Trail("Советник",SPECIAL+10*9+8,List.of(
            new Node("treaty_0","Fair Hearing",DURATION,10),
            new Node("treaty_1","Friendly Terms",TRADE,1),
            new Node("treaty_2","Return Offer",RETRY,-4),
            new Node("treaty_3","Safe Conduct",ERRAND,3),
            new Node("treaty_4","Privy Council",DURATION,15),
            new Node("treaty_5","Guild Compact",BARGAIN,1))),
        new Trail("Хозяин причалов",SPECIAL+11*9+8,List.of(
            new Node("fleet_0","Harbour Lamp",TRADE,1),
            new Node("fleet_1","Coastal Trade",DURATION,15),
            new Node("fleet_2","Dockside Rumour",RUMOR_TIME,-1),
            new Node("fleet_3","Swift Current",SWIM,5),
            new Node("fleet_4","Sea Charts",DISCOVER,3),
            new Node("fleet_5","Fleet of Dale",DISCOUNT,1))),
        new Trail("Начальник обоза",HYBRID+0*3+2,List.of(
            new Node("convoy_0","Wagon Guard",ERRAND,2),
            new Node("convoy_1","Shared Burden",RESIST,2),
            new Node("convoy_2","Roadside Bargain",DURATION,10),
            new Node("convoy_3","Trusty Escort",KILL,1),
            new Node("convoy_4","Rest Station",RETRY,-3),
            new Node("convoy_5","Last Crossing",ROUGH,3),
            new Node("convoy_6","Fair Passage",TRADE,1),
            new Node("convoy_7","Supply Line",ERRAND,3),
            new Node("convoy_8","Free Company",HEALTH,1))),
        new Trail("Сеть осведомителей",HYBRID+1*3+2,List.of(
            new Node("network_0","Masked Client",RUMOR_TIME,-1),
            new Node("network_1","Hidden Cost",TRADE,1),
            new Node("network_2","Quiet Market",SNEAK,2),
            new Node("network_3","Local Contact",DISCOVER,2),
            new Node("network_4","Secret Discount",RETRY,-3),
            new Node("network_5","Letter Drop",ERRAND,2),
            new Node("network_6","Old Favour",DURATION,10),
            new Node("network_7","Court Informant",TRADE,1),
            new Node("network_8","Veiled Council",DISCOUNT,1))),
        new Trail("Тропа зверолова",HYBRID+2*3+2,List.of(
            new Node("night_0","Broken Twig",DISCOVER,2),
            new Node("night_1","Wind Reader",SNEAK,2),
            new Node("night_2","Still Water",SWIM,4),
            new Node("night_3","Heather Bed",ROUGH,3),
            new Node("night_4","Deep Marsh",OXYGEN,1),
            new Node("night_5","Narrow Ledge",JUMP,1),
            new Node("night_6","Hidden Fordmark",DISCOVER,3),
            new Node("night_7","Owl Flight",SNEAK,2),
            new Node("night_8","Silent Pursuit",RUN,2))),
        new Trail("Страж перевала",HYBRID+3*3+2,List.of(
            new Node("march_0","Frontier Stone",ERRAND,2),
            new Node("march_1","Uphill Path",ROUGH,3),
            new Node("march_2","Outpost Duty",KILL,1),
            new Node("march_3","Long Patrol",DISCOVER,2),
            new Node("march_4","Winter Camp",RESIST,3),
            new Node("march_5","Watch Hill",FALL,1),
            new Node("march_6","Guarded Ford",SWIM,4),
            new Node("march_7","Storm Guard",ARMOR,1),
            new Node("march_8","Highland Warden",HEALTH,1))),
        new Trail("Мостостроитель",HYBRID+4*3+2,List.of(
            new Node("bridge_0","First Pier",MINE,3),
            new Node("bridge_1","Cut Stone",DIG,1),
            new Node("bridge_2","Safe Mooring",SWIM,4),
            new Node("bridge_3","Rock Bed",RESIST,3),
            new Node("bridge_4","Tidal Gate",WATER,4),
            new Node("bridge_5","Bridge Deck",ERRAND,2),
            new Node("bridge_6","Stone Channel",OXYGEN,1),
            new Node("bridge_7","High Viaduct",MINE,4),
            new Node("bridge_8","Great Causeway",ROUGH,6))),
        new Trail("Мастер горна",HYBRID+5*3+2,List.of(
            new Node("forge_0","Banked Coals",MINE,3),
            new Node("forge_1","Apprentice’s Bell",ERRAND,2),
            new Node("forge_2","Hot Iron",TOUGH,1),
            new Node("forge_3","Hammer Beat",SPEED,1),
            new Node("forge_4","Foundry Floor",DIG,1),
            new Node("forge_5","Work Song",KILL,1),
            new Node("forge_6","Maker’s Mark",TRADE,1),
            new Node("forge_7","Blade Dance",SWEEP,4),
            new Node("forge_8","High Forge",DAMAGE,0.5))));

    static boolean mastery(int n){return n>=MASTERY&&n<CONCORD;}
    static int start(int n){
        int first=n>=CONCORD?CONCORD:mastery(n)?MASTERY:CROWN;
        return n-(n-first)%(mastery(n)?6:9);
    }
    static Trail trail(int n){
        if(n>=CONCORD)return TRAILS.get(ALL.size()+SPECIALTIES.size()+(n-CONCORD)/9);
        if(mastery(n))return TRAILS.get(ALL.size()+(n-MASTERY)/6);
        return TRAILS.get((n-CROWN)/9);
    }
    private static final int[][] SHORT_PARENTS={{},{0},{0},{1},{2},{3,4}};
    static int[] parents(int n){
        int offset=n-start(n);
        return (mastery(n)?SHORT_PARENTS:Lore.PARENTS)[offset];
    }
    static final List<Node> NODES=catalog();
    static final int HERO_MAX=NODES.size()-ALL.size()*(9+6);
    private static List<Node> catalog(){
        var nodes=new ArrayList<>(BASE);
        for(var spec:SPECIALTIES)nodes.addAll(spec.nodes);
        for(var link:LINKS)nodes.addAll(link.nodes);
        for(var trail:TRAILS)nodes.addAll(trail.nodes);
        return List.copyOf(nodes);
    }
    private static final int[] SPECIAL_COST={1,1,1,2,2,2,2,3,4}, LINK_COST={2,3,5}, MASTERY_COST={1,1,1,2,2,4};
    static int cost(int n){
        if(n>=CROWN)return (mastery(n)?MASTERY_COST:COST)[n-start(n)];
        return n>=HYBRID?LINK_COST[(n-HYBRID)%3]:(n>=SPECIAL?SPECIAL_COST:COST)[n%9];
    }
    static int root(int school,int choice){return SPECIAL+(school*2+choice)*9;}
    static boolean decision(int n){return n>=SPECIAL&&n<HYBRID&&n%9==0;}
    static int opposite(int n){return SPECIAL+(((n-SPECIAL)/9)^1)*9;}
    static Link link(int n){return LINKS.get((n-HYBRID)/3);}
    static int[] partners(int school){
        return java.util.stream.IntStream.range(0,LINKS.size())
            .filter(i->LINKS.get(i).a==school||LINKS.get(i).b==school)
            .map(i->HYBRID+i*3).toArray();
    }

    // The server and the book use the same rules. Each missing group is one requirement.
    static String missing(int n,java.util.function.IntPredicate learned){
        if(n>=CROWN){
            int parent=trail(n).parent;
            if(mastery(n)&&learned.test(opposite(parent)))return "Уже выбрано · "+SPECIALTIES.get((opposite(parent)-SPECIAL)/9).title();
            if(n==start(n))return learned.test(parent)?"":"Нужно · "+NODES.get(parent).name();
            var missing=new ArrayList<String>();
            for(int offset:parents(n)){
                int id=start(n)+offset;
                if(!learned.test(id))missing.add(NODES.get(id).name());
            }
            return missing.isEmpty()?"":"Нужно · "+String.join(" + ",missing);
        }
        if(n>=HYBRID){
            int tier=(n-HYBRID)%3;
            if(tier>0&&!learned.test(n-1))return "Нужно · "+NODES.get(n-1).name();
            var link=link(n);
            var need=new ArrayList<String>();
            for(int school:new int[]{link.a,link.b}){
                if(tier==0){
                    if(!learned.test(school*9))need.add(ALL.get(school).title());
                }else{
                    int offset=tier==1?0:8;
                    if(!learned.test(root(school,0)+offset)&&!learned.test(root(school,1)+offset))
                        need.add(ALL.get(school).title());
                }
            }
            if(need.isEmpty())return "";
            return (tier==0?"Основы":tier==1?"Специализации":"Вершины специализаций")+" · "+String.join(" + ",need);
        }
        if(n>=SPECIAL){
            int other=opposite(n);
            if(learned.test(other))return "Уже выбрано · "+SPECIALTIES.get((other-SPECIAL)/9).title();
            if(decision(n)){
                int parent=(n-SPECIAL)/18*9+3+(n-SPECIAL)/9%2;
                if(!learned.test(parent))return "Основа · "+NODES.get(parent).name();
            }
        }
        var need=new ArrayList<String>();
        for(int parent:Lore.PARENTS[n%9]){
            int id=n/9*9+parent;
            if(!learned.test(id))need.add(NODES.get(id).name());
        }
        return need.isEmpty()?"":"Нужно · "+String.join(" + ",need);
    }

    private final Set<String> learned=new LinkedHashSet<>();
    boolean known(int n){return learned.contains(NODES.get(n).id());}
    boolean available(int n){
        if(n<0||n>=NODES.size()||known(n))return false;
        return missing(n,this::known).isEmpty();
    }
    boolean buy(Hero h,int n,boolean creative){
        if(!available(n)||!h.learn(cost(n),creative))return false;
        learned.add(NODES.get(n).id());return true;
    }
    double bonus(Effect effect){
        double sum=0;
        for(Node n:NODES)if(n.effect==effect&&learned.contains(n.id))sum+=n.amount;
        return sum;
    }
    int points(Effect effect){return (int)bonus(effect);}
}
