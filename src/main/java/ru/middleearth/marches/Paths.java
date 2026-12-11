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
    static final List<Node> NODES=List.of(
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

    private final Set<String> learned=new LinkedHashSet<>();
    boolean known(int n){return learned.contains(NODES.get(n).id());}
    boolean available(int n){
        if(n<0||n>=NODES.size()||known(n))return false;
        for(int parent:Lore.PARENTS[n%9])if(!known(n/9*9+parent))return false;
        return true;
    }
    boolean buy(Hero h,int n,boolean creative){
        if(!available(n)||!h.learn(COST[n%9],creative))return false;
        learned.add(NODES.get(n).id());return true;
    }
    double bonus(Effect effect){
        double sum=0;
        for(Node n:NODES)if(n.effect==effect&&learned.contains(n.id))sum+=n.amount;
        return sum;
    }
    int points(Effect effect){return (int)bonus(effect);}
}
