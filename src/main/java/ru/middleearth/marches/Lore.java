package ru.middleearth.marches;

import java.util.*;

/** Stable save keys use the school and node identifiers, never translated text. */
final class Lore {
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
        NIGHT("Night of the Witch-king",18,560,false,"Насылает слабость и замедление на врагов в радиусе 12 блоков на 15 секунд.");

        final String title,description;
        final int dc,cooldown;
        final boolean targeted;
        Art(String title,int dc,int cooldown,boolean targeted,String description){
            this.title=title;this.dc=dc;this.cooldown=cooldown;this.targeted=targeted;this.description=description;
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
    static final int[] ACTIVE={0,-1,-1,1,2,-1,-1,-1,3};
    static final int[] PASSIVE={-1,0,1,-1,-1,2,3,4,-1};
    static final int SIZE=SCHOOLS.size()*9;
    static int node(Art art){return art.ordinal()/4*9+switch(art.ordinal()%4){case 0->0;case 1->3;case 2->4;default->8;};}
    static Art art(int n){int a=ACTIVE[n%9];return a<0?null:Art.values()[n/9*4+a];}
    static String id(int n){return SCHOOLS.get(n/9).title+":"+n%9;}
    static String name(int n){return art(n)!=null?art(n).title:SCHOOLS.get(n/9).names[PASSIVE[n%9]];}
    static String description(int n){
        var school=SCHOOLS.get(n/9);
        if(art(n)!=null)return art(n).description;
        return switch(n%9){
            case 1->"Все заклинания этой школы получают +1 к броску D20.";
            case 2->"Все заклинания этой школы восстанавливаются на 20% быстрее.";
            case 5->school.left;
            case 6->school.right;
            default->"Мастерство школы даёт ещё +2 к броску D20 и открывает путь к высшему заклинанию.";
        };
    }
    static boolean available(Set<String> learned,int n){
        for(int parent:PARENTS[n%9])if(!learned.contains(id(n/9*9+parent)))return false;
        return true;
    }
    static boolean has(Set<String> learned,Art art,int branch){return learned.contains(id(node(art)/9*9+branch));}
    static int bonus(Set<String> learned,Art art){return (has(learned,art,1)?1:0)+(has(learned,art,7)?2:0);}
    static int ticks(Set<String> learned,Art art){return has(learned,art,2)?art.cooldown*4/5:art.cooldown;}
    static Art prepared(Realm.Citizen c){
        for(Art art:Art.values())if(art.name().equals(c.preparedArt)&&c.lore.contains(id(node(art))))return art;
        return null;
    }
}
