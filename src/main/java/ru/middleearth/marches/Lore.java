package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Lore.Rune.*;

/** Stable save keys use the school and node identifiers, never translated text. */
final class Lore {
    enum Rune {
        SIGHT("ночное зрение"), WARD("сопротивление"), HASTE("спешка II"), SPEED("скорость II"),
        REGEN("регенерация II"), SHIELD("поглощение II"), FIRE("огнестойкость"), AIR("дыхание под водой"),
        FALL("плавное падение"), LEAP("прыгучесть II"), SNEAK("невидимость"), CURE("очищение"), HEAL("+6 здоровья"),
        MARK("подсветка",true), FRAIL("слабость II",true), CHILL("замедление III",true), ROOT("оковы",true),
        SCORCH("поджог",true), PUSH("отбрасывание",true), SMITE("6 урона",true), SIP("4 урона и отток сил",true);
        boolean timed(){
            return switch(this){case CURE,HEAL,PUSH,SMITE,SIP->false;default->true;};
        }
        final String label;
        final boolean hostile;
        Rune(String label){this(label,false);}
        Rune(String label,boolean hostile){this.label=label;this.hostile=hostile;}
    }
    record Weave(int index,int radius,int seconds,Rune first,Rune second,Rune echo){}
    enum Art {
        STAR("Star of Elbereth",11,55,true,"Луч звёздного света наносит врагу 6 ед. урона."),
        LANTERN("Lamp of Fëanor",10,300,false,"Дарует ночное зрение на 45 секунд."),
        DAWN("Dawn of the West",13,180,false,"На 12 секунд отмечает светом врагов в радиусе 16 блоков."),
        SILMARIL("Light of the Two Trees",17,480,false,"Вспышка в радиусе 10 блоков ранит врагов и ослепляет их на 8 секунд."),

        MEND("Hands of the King",10,160,false,"Восстанавливает 5 единиц здоровья."),
        ATHELAS("Athelas",11,180,false,"Снимает отравление, иссушение и слабость. Возвращает 2 ед. здоровья."),
        HAVEN("Haven of Imladris",13,260,false,"Восстанавливает здоровье постепенно на протяжении 12 секунд."),
        ESTEL("Gift of Estel",17,600,false,"Лечит вас и союзных игроков рядом на 8 единиц и дарует поглощение."),

        VEIL("Veil of Mithril",12,240,false,"Даёт сопротивление урону на 6 секунд."),
        FORGE("Heart of the Forge",11,320,false,"Гасит пламя и защищает от огня на 30 секунд."),
        DELVE("Durin's Craft",12,360,false,"Ускоряет добычу руды и обработку камня на 35 секунд."),
        MOUNTAIN("Stone of Khazad-dûm",17,540,false,"Укрепляет тело на 14 секунд и отталкивает врагов в радиусе 7 блоков."),

        ROOT("Binding Roots",11,100,true,"Оплетает ноги врага корнями на 6 секунд."),
        GREEN("Green Road",11,240,false,"Ускоряет шаг и усиливает прыжок на 18 секунд."),
        THORN("Thorns of Fangorn",14,200,false,"Шипы ранят и замедляют врагов в радиусе 7 блоков."),
        ENT("Last March of the Ents",17,520,false,"Сковывает врагов в радиусе 12 блоков и восстанавливает ваше здоровье."),

        FEATHER("Eagle's Grace",9,120,false,"Замедляет падение на 15 секунд и защищает от удара о землю."),
        GUST("Breath of Manwë",11,100,false,"Порыв ветра отбрасывает врагов в радиусе 8 блоков."),
        STRIDE("East Wind",13,160,false,"Рывок по направлению взгляда с защитой от падения на 8 секунд."),
        STORM("Storm over Caradhras",17,440,false,"Буря ранит и отбрасывает врагов в радиусе 12 блоков."),

        DREAD("Whisper of Angmar",12,120,true,"Ослабляет врага и замедляет его на 9 секунд."),
        MIST("Shroud of Mist",13,260,false,"На 12 секунд скрывает вас от глаз. Доспехи остаются видны."),
        DRAIN("Pale Touch",14,200,true,"Отнимает у врага до 6 ед. здоровья. Половина утраченного здоровья возвращается вам."),
        NIGHT("Night of the Witch-king",18,560,false,"Насылает слабость и замедление на врагов в радиусе 12 блоков на 15 секунд."),

        SILVER_WATCH(54,"Silver Watch",11,8,0,16,SIGHT,WARD,HASTE),
        MOON_COMPASS(57,"Moon Compass",14,13,12,7,MARK,SPEED,WARD),
        FIRST_RAY(63,"First Ray",11,6,-1,5,SMITE,MARK,SPEED),
        SUNBREAK(66,"Sunbreak",14,13,8,7,SMITE,FRAIL,WARD),
        KINGSFOIL(72,"Kingsfoil",11,8,0,16,CURE,REGEN,SHIELD),
        HEARTH_TEA(75,"Hearth Tea",12,11,0,20,HEAL,HASTE,WARD),
        QUIET_PULSE(81,"Quiet Pulse",11,8,0,16,SHIELD,REGEN,SPEED),
        MERCY_BELL(84,"Mercy Bell",14,13,8,7,CURE,HEAL,SHIELD),
        CINDER_CLOAK(90,"Cinder Cloak",11,8,0,16,FIRE,SHIELD,HASTE),
        RED_BELLOWS(93,"Red Bellows",14,13,7,7,PUSH,SCORCH,FIRE),
        DEEP_DELVER(99,"Deep Delver",11,8,0,16,HASTE,AIR,SIGHT),
        SLATE_STEP(102,"Slate Step",12,11,0,20,SPEED,HASTE,FALL),
        MOSS_MANTLE(108,"Moss Mantle",11,8,0,16,SNEAK,REGEN,AIR),
        OAK_SHELTER(111,"Oak Shelter",14,13,6,7,SHIELD,WARD,REGEN),
        BRIAR_HOOK(117,"Briar Hook",11,6,-1,5,Rune.ROOT,SMITE,REGEN),
        SAP_OF_WINTER(120,"Sap of Winter",14,13,7,7,CHILL,FRAIL,FALL),
        HAWK_LEAP(126,"Hawk Leap",11,8,0,16,LEAP,FALL,SIGHT),
        CLOUD_RUNNER(129,"Cloud Runner",12,11,0,20,SPEED,FALL,LEAP),
        SQUALL(135,"Squall",13,10,7,5,PUSH,CHILL,SPEED),
        THUNDERHEAD(138,"Thunderhead",12,9,-1,7,SMITE,FRAIL,FALL),
        GREY_MANTLE(144,"Grey Mantle",11,8,0,16,SNEAK,SPEED,SIGHT),
        HOLLOW_STEP(147,"Hollow Step",12,11,0,20,SNEAK,FALL,WARD),
        ICE_BRAND(153,"Ice Brand",11,6,-1,5,CHILL,SMITE,SHIELD),
        COLD_HUNGER(156,"Cold Hunger",12,9,-1,7,FRAIL,SIP,WARD),
        TWILIGHT_VEIL(162,"Twilight Veil",11,8,0,16,SIGHT,SNEAK,FALL),
        COLD_FRONT(165,"Cold Front",13,10,7,5,CHILL,SPEED,FALL),
        STONEWING(168,"Stonewing",11,8,0,16,FALL,WARD,LEAP),
        WARM_HEARTH(171,"Warm Hearth",11,8,0,16,FIRE,REGEN,WARD),
        DEW_OF_LIFE(174,"Dew of Life",11,8,0,16,AIR,REGEN,SPEED),
        MOONLIT_TRAIL(177,"Moonlit Trail",11,8,0,16,SIGHT,SPEED,REGEN),
        EVENING_STAR(180,"Evening Star",15,16,14,9,MARK,HEAL,WARD),
        GOLD_AND_SILVER(183,"Gold and Silver",15,16,11,9,SMITE,REGEN,SIGHT),
        BREATH_OF_SPRING(189,"Breath of Spring",15,16,10,9,CURE,SHIELD,WARD),
        UNDYING_HOPE(192,"Undying Hope",15,16,14,9,HEAL,REGEN,FIRE),
        RUNE_OF_THE_VAULT(198,"Rune of the Vault",15,16,11,9,WARD,FIRE,HASTE),
        ECHO_OF_THE_DEEP(201,"Echo of the Deep",15,16,12,9,PUSH,SMITE,SHIELD),
        VERDANT_CIRCLE(207,"Verdant Circle",15,16,12,9,Rune.ROOT,HEAL,SPEED),
        AWAKENING(210,"Awakening",15,16,14,9,FRAIL,REGEN,WARD),
        SKY_PASSAGE(216,"Sky Passage",15,16,10,9,LEAP,FALL,SPEED),
        THUNDER_OF_TANIQUETIL(219,"Thunder of Taniquetil",15,16,14,9,SMITE,CHILL,FALL),
        FADING_WILL(225,"Fading Will",15,16,12,9,FRAIL,CHILL,SNEAK),
        ENDLESS_DUSK(228,"Endless Dusk",15,16,12,9,SIP,Rune.ROOT,SPEED),
        SEVEN_LAMPS(234,"Seven Lamps",15,16,16,9,MARK,FRAIL,REGEN),
        CROWN_OF_NOON(240,"Crown of Noon",15,16,12,9,SMITE,Rune.ROOT,SIGHT),
        GARDEN_OF_PEACE(246,"Garden of Peace",15,16,9,9,REGEN,FIRE,SHIELD),
        SONG_OF_THE_HOUSES(252,"Song of the Houses",15,16,12,9,HEAL,WARD,REGEN),
        SECRET_ANVIL(258,"Secret Anvil",15,16,9,9,SCORCH,FRAIL,SHIELD),
        PILLAR_OF_IRON(264,"Pillar of Iron",15,16,10,9,Rune.ROOT,HASTE,WARD),
        SONG_OF_THE_GROVE(270,"Song of the Grove",15,16,10,9,Rune.ROOT,REGEN,SHIELD),
        WRATH_OF_THE_WOOD(276,"Wrath of the Wood",15,16,9,9,Rune.ROOT,SCORCH,WARD),
        FLIGHT_OF_GWAIHIR(282,"Flight of Gwaihir",15,16,12,9,SPEED,FALL,SHIELD),
        WHITE_HURRICANE(288,"White Hurricane",15,16,13,9,PUSH,Rune.ROOT,WARD),
        SILENT_COMPANY(294,"Silent Company",15,16,8,9,SNEAK,SIGHT,SPEED),
        WINTER_THRONE(300,"Winter Throne",15,16,10,9,CHILL,SIP,SNEAK),
        PALE_BEACON(306,"Pale Beacon",14,13,9,7,MARK,SIP,WARD),
        MIDNIGHT_SUN(309,"Midnight Sun",15,16,11,9,MARK,Rune.ROOT,SNEAK),
        GHOST_FLIGHT(315,"Ghost Flight",12,11,0,20,SNEAK,LEAP,FALL),
        HOWLING_PASS(318,"Howling Pass",15,16,10,9,PUSH,FRAIL,SNEAK),
        SUMMIT_ROAD(324,"Summit Road",14,13,9,7,SPEED,HASTE,FIRE),
        AVALANCHE(327,"Avalanche",15,16,11,9,PUSH,CHILL,SHIELD),
        SILVER_SALVE(333,"Silver Salve",14,13,8,7,SHIELD,HEAL,FIRE),
        OATH_OF_GRANITE(336,"Oath of Granite",15,16,10,9,CURE,WARD,REGEN),
        ROSE_SANCTUARY(342,"Rose Sanctuary",14,13,8,7,Rune.ROOT,CURE,SHIELD),
        WILD_RENEWAL(345,"Wild Renewal",15,16,11,9,HEAL,SPEED,REGEN),
        SILVER_BOUGH(351,"Silver Bough",12,9,-1,7,Rune.ROOT,MARK,SHIELD),
        STARLIT_GLADE(354,"Starlit Glade",15,16,11,9,MARK,REGEN,AIR);

        final String title,description;
        final int dc,cooldown;
        final boolean targeted;
        final Weave weave;
        Art(int index,String title,int dc,int cooldownSeconds,int radius,int duration,Rune first,Rune second,Rune extra){
            this.title=title;this.dc=dc;cooldown=cooldownSeconds*20;targeted=radius<0;
            weave=new Weave(index,radius,duration,first,second,extra);
            String aim=targeted?"Цель до 24 м":radius==0?"На себя":"Радиус "+radius+" м";
            description=aim+" · "+first.label+" и "+second.label+".";
        }
        Art(String title,int dc,int cooldown,boolean targeted,String description){
            this.title=title;this.dc=dc;this.cooldown=cooldown;this.targeted=targeted;weave=null;this.description=description;
        }
    }
    record School(String title,String subtitle,int color,String[] names,String left,String right) {}
    static final List<School> SCHOOLS=List.of(
        new School("Eldar","Свет эльдар",0xff295e77,new String[]{"Star Lore","Silver Thread","Eyes of Varda","Sunlit Path","Song of Valinor"},
            "Ночное зрение также позволяет дышать под водой.","Рассвет дополнительно ослабляет отмеченных врагов."),
        new School("Healing","Дома исцеления",0xff31633b,new String[]{"Herbal Lore","Gentle Hands","White Blossom","Elven Rest","The King's Return"},
            "Ателас также снимает слепоту и замедление.","Haven of Imladris также утоляет голод."),
        new School("Khazad","Руны гномов",0xff88441c,new String[]{"Runes of Stone","Deep Rhythm","Ember Ward","Miner's Sight","Oath of Durin"},
            "Защита горна также дарует поглощение.","Во время добычи руды вы видите в темноте."),
        new School("Yavanna","Песни леса",0xff406124,new String[]{"Root Lore","Leaf Dance","Forest Shelter","Briar Crown","Shepherd of Trees"},
            "Зелёная дорога также дарует плавное падение.","Шипы дополнительно ослабляют врагов."),
        new School("Manwë","Владыка ветров",0xff365879,new String[]{"High Skies","Swift Current","Northern Gale","Wind Rider","Lord of Eagles"},
            "Порыв ветра также замедляет отброшенных врагов.","Рывок дарует ускорение на 8 секунд."),
        new School("Angmar","Тени Ангмара",0xff693653,new String[]{"Dark Counsel","Silent Steps","Night Walker","Cold Grasp","Iron Crown"},
            "Туман также дарует ночное зрение.","Прикосновение дополнительно замедляет поражённого врага.")
    );
    static final int[] COST={1,2,2,3,3,4,4,5,7};
    static final int[][] PARENTS={{},{0},{0},{1},{2},{3},{4},{5,6},{7}};
    static final int[] PASSIVE={-1,0,1,-1,-1,2,3,4,-1};
    static final int BASE=54, SIZE=360;
    private static final String[] BRANCHES={
        "Звёздная стража",
        "Глашатаи зари",
        "Травники",
        "Белые целители",
        "Мастера углей",
        "Камнерезы",
        "Хранители рощ",
        "Терновники",
        "Орлиные тропы",
        "Буревестники",
        "Сумеречники",
        "Морозные клятвы",
        "Свет двух древ",
        "Песнь надежды",
        "Сердце горы",
        "Древний лес",
        "Повелители неба",
        "Чёрная корона",
        "Затмение",
        "Северный ветер",
        "Горный ветер",
        "Живая сталь",
        "Цветение",
        "Лунная роща"
    };
    enum Sigil {
        FOCUS("Focus","+1 к броску d20"), PACE("Rhythm","Перезарядка короче на 20%"),
        LENGTH("Vigil","Длительность эффектов +50%"), ECHO("Echo",""), RESOLVE("Resolve","+2 к d20 при здоровье до половины");
        final String name,text;
        Sigil(String name,String text){this.name=name;this.text=text;}
    }
    record Inscription(Art spell,Sigil sigil){}
    private static final Art[] ARTS=new Art[SIZE];
    private static final Inscription[] MARKS=new Inscription[SIZE];
    // Deferred because the shared map itself uses the nine-node layout below.
    private static final class Graph {
        static final int[][] parents=new int[SIZE][];
        static {
            for(int n=0;n<SIZE;n++){
                final int target=n;
                parents[n]=DestinyMap.EDGES.stream().filter(e->e.to()==target).mapToInt(DestinyMap.Edge::from).toArray();
            }
        }
    }
    private static final String[] KEYS=new String[SIZE];
    static {
        for(Art a:Art.values())ARTS[node(a)]=a;
        for(int n=BASE;n<SIZE;){
            int count=n<Paths.HYBRID?9:n<Paths.CROWN?3:Paths.mastery(n)?6:9;
            Art a=Objects.requireNonNull(ARTS[n]);
            mark(n+1,a,Sigil.FOCUS);mark(n+2,a,Sigil.PACE);
            if(count==9){
                Art b=Objects.requireNonNull(ARTS[n+3]);
                mark(n+4,a,Sigil.ECHO);mark(n+5,b,Sigil.FOCUS);mark(n+6,a,Sigil.LENGTH);
                mark(n+7,b,Sigil.PACE);mark(n+8,b,Sigil.ECHO);
            }else if(count==6){
                mark(n+3,a,Sigil.LENGTH);mark(n+4,a,Sigil.ECHO);mark(n+5,a,Sigil.RESOLVE);
            }
            n+=count;
        }
        for(int n=0;n<SIZE;n++){
            KEYS[n]=n<BASE?SCHOOLS.get(n/9).title+":"+n%9:
                "weave:"+source(n).name()+(MARKS[n]==null?"":":"+MARKS[n].sigil);
        }
    }
    private static void mark(int n,Art a,Sigil sigil){MARKS[n]=new Inscription(a,sigil);}
    static int branch(int n){
        if(n<Paths.HYBRID)return (n-BASE)/9;
        if(n<Paths.CROWN)return 18+(n-Paths.HYBRID)/3;
        if(n<Paths.MASTERY)return 12+(n-Paths.CROWN)/9;
        if(n<Paths.CONCORD)return (n-Paths.MASTERY)/6;
        return 18+(n-Paths.CONCORD)/9;
    }
    static String title(int n){return n<BASE?SCHOOLS.get(n/9).subtitle:BRANCHES[branch(n)];}
    static int school(int n){
        if(n<BASE)return n/9;
        int b=branch(n);
        return b<12?b/2:b<18?b-12:DestinyMap.ORDER[b-18];
    }
    static int partner(int n){return n>=BASE&&branch(n)>=18?DestinyMap.ORDER[(branch(n)-17)%6]:-1;}
    static Art source(int n){return MARKS[n]==null?ARTS[n]:MARKS[n].spell;}
    static int cost(int n){return n<BASE?COST[n%9]:ARTS[n]==null?1:Paths.mastery(n)?4:2;}
    static int[] parents(int n){return Graph.parents[n];}
    static boolean valid(int n){return n>=0&&n<SIZE;}
    static int node(Art art){return art.weave!=null?art.weave.index:art.ordinal()/4*9+switch(art.ordinal()%4){case 0->0;case 1->3;case 2->4;default->8;};}
    static Art art(int n){return ARTS[n];}
    static String id(int n){return KEYS[n];}
    static String name(int n){
        if(ARTS[n]!=null)return ARTS[n].title;
        if(n<BASE)return SCHOOLS.get(n/9).names[PASSIVE[n%9]];
        return source(n).title+" · "+MARKS[n].sigil.name;
    }
    static String description(int n){
        if(ARTS[n]!=null)return ARTS[n].description;
        if(n>=BASE){
            var m=MARKS[n];
            return m.sigil==Sigil.ECHO?"При успехе на себя · "+m.spell.weave.echo.label+" на 6 с":m.sigil.text+".";
        }
        var school=SCHOOLS.get(n/9);
        return switch(n%9){
            case 1->"Все заклинания этой школы получают +1 к броску D20.";
            case 2->"Все заклинания этой школы восстанавливаются на 20% быстрее.";
            case 5->school.left;
            case 6->school.right;
            default->"Мастерство школы даёт ещё +2 к броску D20 и открывает путь к высшему заклинанию.";
        };
    }
    static boolean available(Set<String> learned,int n){
        if(!valid(n))return false;
        for(int parent:Graph.parents[n])if(!learned.contains(id(parent)))return false;
        return true;
    }
    static boolean has(Set<String> learned,Art art,int branch){return learned.contains(id(school(node(art))*9+branch));}
    private static boolean inscribed(Set<String> learned,Art a,Sigil sigil){
        return a.weave!=null&&learned.contains("weave:"+a.name()+":"+sigil);
    }
    static int mastery(Set<String> learned,int s){
        return (learned.contains(id(s*9+1))?1:0)+(learned.contains(id(s*9+7))?2:0);
    }
    static int bonus(Set<String> learned,Art art){return casting(learned,art,s->0,false);}
    static int casting(Set<String> learned,Art a,java.util.function.IntUnaryOperator stat,boolean wounded){
        int n=node(a),s=school(n),other=partner(n);
        int total=stat.applyAsInt(s)+mastery(learned,s);
        if(other>=0)total=Math.max(total,stat.applyAsInt(other)+mastery(learned,other));
        return total+(inscribed(learned,a,Sigil.FOCUS)?1:0)+(wounded&&inscribed(learned,a,Sigil.RESOLVE)?2:0);
    }
    static int ticks(Set<String> learned,Art art){
        boolean quick=has(learned,art,2);
        int other=partner(node(art));
        if(other>=0)quick|=learned.contains(id(other*9+2));
        int t=quick?art.cooldown*4/5:art.cooldown;
        return inscribed(learned,art,Sigil.PACE)?t*4/5:t;
    }
    static int duration(Set<String> learned,Art art){
        return art.weave==null||!(art.weave.first.timed()||art.weave.second.timed())?0:art.weave.seconds*(inscribed(learned,art,Sigil.LENGTH)?30:20);
    }
    static boolean echo(Set<String> learned,Art a){return inscribed(learned,a,Sigil.ECHO);}
    static Art known(Realm.Citizen c,String key){
        for(Art art:Art.values())if(art.name().equals(key)&&c.lore.contains(id(node(art))))return art;
        return null;
    }
    static Art prepared(Realm.Citizen c){return known(c,c.preparedArt);}
    static boolean choose(Realm.Citizen c,int n,boolean creative){
        if(!valid(n))return false;
        Art a=art(n);
        if(!c.lore.contains(id(n))){
            if(!available(c.lore,n)||!c.hero.learn(cost(n),creative))return false;
            c.lore.add(id(n));
        }else if(a==null||a.name().equals(c.preparedArt))return false;
        if(a!=null){
            c.previousArt=c.preparedArt;
            c.preparedArt=a.name();
        }
        return true;
    }
}
