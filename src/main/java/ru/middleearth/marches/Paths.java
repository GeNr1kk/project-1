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
    static final int HERO_MAX=HYBRID-SPECIALTIES.size()/2*9+LINKS.size()*3;
    static final List<Node> NODES=catalog();
    private static List<Node> catalog(){
        var nodes=new ArrayList<>(BASE);
        for(var spec:SPECIALTIES)nodes.addAll(spec.nodes);
        for(var link:LINKS)nodes.addAll(link.nodes);
        return List.copyOf(nodes);
    }
    private static final int[] SPECIAL_COST={1,1,1,2,2,2,2,3,4}, LINK_COST={2,3,5};
    static int cost(int n){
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
