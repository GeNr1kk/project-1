package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Mastery.Perk.*;

final class Mastery {
    enum Perk {
        SPEED("Быстрый выпад","+5% к скорости атаки"),
        POWER("Тяжёлая рука","+0,5 к урону в ближнем бою"),
        STEP("Лёгкий шаг","+3% к скорости движения"),
        HEALTH("Крепкое сердце","+2 к максимуму здоровья"),
        ARMOR("Закалка","+1 к броне"),
        TOUGH("Слоёная защита","+1 к твёрдости брони"),
        RESIST("Опора","+8% к сопротивлению отбрасыванию"),
        FALL("Перекат","+2 блока безопасного падения"),
        SWEEP("Широкая дуга","+10% урона по соседним целям"),
        SNEAK("Мягкая поступь","+10% к скорости крадучись"),
        DIG("Знание породы","+15% к скорости добычи"),
        WILL("Ясность","+1 к проверкам магии D20"),
        ARROW("Верная тетива","+8% к урону стрел по врагам"),
        FORCE("Пролом","+3 давления на стойку при попадании"),
        PARRY("Отвод клинка","Ответ возвращает ещё 6 выносливости"),
        FINISH("Приговор","+12% урона врагам ниже 30% здоровья"),
        RUSH("С ходу","+10% урона врагам во время спринта"),
        DESPERATE("Вопреки судьбе","+12% урона врагам при здоровье ниже 40%"),
        HOLD("Несокрушимость","На земле без спринта урон от мобов ниже на 6%"),
        LAST("Второе дыхание","Ниже 40% здоровья урон от мобов ниже на 12%"),
        DUEL("Поединок","+8% урона врагам в пределах 3 блоков"),
        AMBUSH("Из засады","+12% урона врагам с полным здоровьем"),
        HUNT("Дальний рубеж","+12% урона врагам дальше 8 блоков"),

        COST("Размеренный вдох","Обычный приём тратит на 3 силы меньше"),
        READY("Ритм боя","Приём восстанавливается на 0,5 с быстрее"),
        REACH("Дальний зов","Дальность приёма против врагов +2 блока"),
        TEAM("Плечом к плечу","Радиус поддержки союзников +4 блока"),
        LONG("Долгое эхо","Основные эффекты приёма длятся на 2 с дольше"),
        HIT("Сокрушение","+12% к прямому урону классовых приёмов"),
        HEALING("Живой источник","+20% к прямому лечению основной способности"),
        COUNT("Кольцо битвы","Ещё 2 цели в области классового приёма"),
        FIRE("Неугасимость","Поджог чародея длится ещё 3 с"),
        RESTORE("Второй куплет","Песня восстанавливает ещё 10 сил"),
        CLEANSE("Чистая вода","Приём дополнительно очищает союзников от яда"),
        SHELTER("Под защитой","Приём даёт отряду поглощение на 4 с"),
        RALLY("Сбор войска","Приём возвращает отряду 5 сил"),
        HASTE("На крыльях","Приём даёт ускорение герою на 4 с"),

        FLOW("Приток","+1 заряда за зачтённое действие"),
        RESERVE("Запас сил","Высшая способность тратит на 5 сил меньше"),
        RETURN("Отзвук","После высшей способности остаётся 12 заряда"),
        CYCLE("Круг времён","Высшая способность восстанавливается на 4 с быстрее"),
        STRIKE("Разящий клинок","Усиление следующего удара растёт с 35 до 50%"),
        VIGOR("Неутомимость","Дар возвращает 22 силы вместо 15"),
        WIND("Попутный ветер","Ускорение дара длится 9 с вместо 5"),
        BURN("Огненный венец","Поджог дара длится 7 с вместо 4"),
        WARD("Золотой щит","Дар даёт поглощение II вместо I"),
        HEAL("Руки целителя","Дар лечит отряд на 4 здоровья вместо 2"),
        MARK("Зоркий взгляд","Радиус подсветки дара растёт с 20 до 28"),
        ROOT("Цепкие корни","Замедление дара длится 7 с вместо 4");
        final String title,desc;
        Perk(String title,String desc){this.title=title;this.desc=desc;}
    }
    static final String[] LANES={"Приём","Мастерство","Высший дар"};
    static final int SIZE=15;
    static int start(){return Paths.NODES.size()+Careers.specs.size();}
    static int earned(int xp){return 1+Math.clamp(xp,0,160)*14/160;}
    static int next(int xp){return Math.min(160,(earned(xp)*160+13)/14);}
    static int free(int xp,int mask){return Math.max(0,earned(xp)-Integer.bitCount(mask));}
    static boolean available(int n,int mask){
        return n>=0&&n<SIZE&&(mask&(1<<n))==0&&(n%5==0||(mask&(1<<(n-1)))!=0);
    }
    static boolean buy(Careers.Record a,int code){
        if(code<0||code>=Careers.specs.size()*SIZE)return false;
        var spec=Careers.specs.get(code/SIZE);
        if(spec!=a.current())return false;
        int mask=a.mask(),n=code%SIZE;
        if(free(a.xp(),mask)==0||!available(n,mask))return false;
        a.talents.put(a.chosen,mask|(1<<n));return true;
    }
    private static final Map<String,List<Perk>> nodes=new LinkedHashMap<>();
    private static void add(String id,Perk... traits){
        var spec=Careers.find(id);
        var row=new ArrayList<Perk>(switch(spec.role().key()){
            case "blade","monk"->List.of(COST,COUNT,READY,REACH,HIT);
            case "guard","rune"->List.of(TEAM,LONG,READY,HIT,RALLY);
            case "knight"->List.of(COST,TEAM,REACH,LONG,HIT);
            case "chief"->List.of(TEAM,READY,LONG,RALLY,SHELTER);
            case "hunter"->List.of(REACH,COST,LONG,READY,HIT);
            case "bow"->List.of(REACH,COUNT,COST,READY,HIT);
            case "shade"->List.of(LONG,COST,REACH,HASTE,HIT);
            case "knife"->List.of(COST,REACH,HASTE,READY,HIT);
            case "scout"->List.of(TEAM,REACH,LONG,COST,RALLY);
            case "flame"->List.of(COST,COUNT,FIRE,REACH,HIT);
            case "frost"->List.of(REACH,READY,COUNT,LONG,HIT);
            case "sage"->List.of(TEAM,LONG,HIT,COUNT,SHELTER);
            case "healer"->List.of(COST,TEAM,CLEANSE,READY,HEALING);
            case "song"->List.of(TEAM,COST,HEALING,RESTORE,CLEANSE);
            case "wild"->List.of(LONG,TEAM,REACH,HIT,CLEANSE);
            case "smith"->List.of(LONG,REACH,COUNT,HIT,RALLY);
            default->throw new IllegalArgumentException(id);
        });
        row.addAll(List.of(traits));
        row.addAll(List.of(FLOW,RESERVE,RETURN,CYCLE,Perk.valueOf(spec.gift().name())));
        if(row.size()!=SIZE||new HashSet<>(row).size()!=SIZE||nodes.put(id,List.copyOf(row))!=null)
            throw new IllegalStateException(id);
    }
    static List<Perk> of(String id){return nodes.get(id);}
    static {
        add("blade.1",SPEED,PARRY,POWER,SWEEP,FINISH);
        add("blade.2",POWER,FORCE,HEALTH,SPEED,DESPERATE);
        add("blade.3",STEP,SPEED,PARRY,FALL,DUEL);
        add("blade.4",SWEEP,POWER,FORCE,HEALTH,FINISH);
        add("guard.1",ARMOR,FORCE,HEALTH,RESIST,HOLD);
        add("guard.2",HEALTH,TOUGH,ARMOR,RESIST,LAST);
        add("guard.3",PARRY,ARMOR,STEP,HEALTH,HOLD);
        add("guard.4",FORCE,POWER,RESIST,TOUGH,LAST);
        add("knight.1",STEP,FORCE,POWER,SPEED,DUEL);
        add("knight.2",HEALTH,WILL,ARMOR,POWER,LAST);
        add("knight.3",ARMOR,TOUGH,RESIST,HEALTH,HOLD);
        add("knight.4",SPEED,STEP,PARRY,POWER,RUSH);
        add("chief.1",WILL,HEALTH,RESIST,STEP,LAST);
        add("chief.2",SPEED,ARMOR,FORCE,POWER,HOLD);
        add("chief.3",TOUGH,PARRY,HEALTH,SWEEP,DUEL);
        add("hunter.1",STEP,FALL,ARROW,SPEED,AMBUSH);
        add("hunter.2",SNEAK,STEP,FORCE,ARROW,HUNT);
        add("hunter.3",POWER,ARROW,TOUGH,HEALTH,FINISH);
        add("hunter.4",HEALTH,FALL,STEP,ARROW,LAST);
        add("bow.1",ARROW,SNEAK,STEP,FALL,HUNT);
        add("bow.2",SPEED,ARROW,FALL,HEALTH,AMBUSH);
        add("bow.3",ARMOR,FORCE,ARROW,RESIST,FINISH);
        add("bow.4",STEP,ARROW,SPEED,SNEAK,RUSH);
        add("shade.1",SNEAK,SPEED,STEP,FALL,AMBUSH);
        add("shade.2",DIG,SNEAK,WILL,STEP,DUEL);
        add("shade.3",FALL,ARROW,SNEAK,SPEED,HUNT);
        add("shade.4",POWER,STEP,SWEEP,SNEAK,RUSH);
        add("knife.1",SPEED,SNEAK,POWER,FORCE,FINISH);
        add("knife.2",STEP,SNEAK,PARRY,FALL,AMBUSH);
        add("knife.3",POWER,FORCE,SWEEP,TOUGH,DESPERATE);
        add("scout.1",STEP,FALL,HEALTH,SNEAK,LAST);
        add("scout.2",WILL,SNEAK,ARROW,STEP,HUNT);
        add("scout.3",HEALTH,STEP,FALL,RESIST,RUSH);
        add("rune.1",DIG,ARMOR,WILL,FORCE,HOLD);
        add("rune.2",HEALTH,RESIST,WILL,ARMOR,LAST);
        add("rune.3",DIG,WILL,TOUGH,POWER,DESPERATE);
        add("rune.4",SPEED,WILL,ARMOR,FORCE,DUEL);
        add("flame.1",POWER,WILL,FORCE,STEP,DESPERATE);
        add("flame.2",SPEED,WILL,PARRY,HEALTH,FINISH);
        add("flame.3",ARMOR,RESIST,WILL,FALL,LAST);
        add("flame.4",HEALTH,WILL,SPEED,TOUGH,HOLD);
        add("frost.1",WILL,SPEED,FORCE,RESIST,FINISH);
        add("frost.2",STEP,WILL,FALL,HEALTH,RUSH);
        add("frost.3",WILL,STEP,SPEED,ARROW,HUNT);
        add("sage.1",WILL,HEALTH,SNEAK,FALL,AMBUSH);
        add("sage.2",WILL,ARMOR,HEALTH,RESIST,LAST);
        add("sage.3",ARMOR,WILL,TOUGH,PARRY,HOLD);
        add("healer.1",STEP,WILL,HEALTH,FALL,RUSH);
        add("healer.2",HEALTH,WILL,RESIST,TOUGH,LAST);
        add("healer.3",ARMOR,HEALTH,WILL,TOUGH,HOLD);
        add("healer.4",WILL,STEP,SPEED,PARRY,DESPERATE);
        add("song.1",HEALTH,STEP,SPEED,WILL,RUSH);
        add("song.2",WILL,RESIST,ARMOR,HEALTH,HOLD);
        add("song.3",SPEED,SWEEP,POWER,WILL,DUEL);
        add("wild.1",HEALTH,WILL,TOUGH,RESIST,LAST);
        add("wild.2",STEP,SNEAK,ARROW,FORCE,HUNT);
        add("wild.3",WILL,SPEED,HEALTH,SNEAK,AMBUSH);
        add("smith.1",POWER,DIG,FORCE,SPEED,FINISH);
        add("smith.2",ARMOR,DIG,TOUGH,RESIST,HOLD);
        add("smith.3",WILL,DIG,POWER,HEALTH,DESPERATE);
        add("monk.1",STEP,FALL,SPEED,PARRY,RUSH);
        add("monk.2",SPEED,FORCE,POWER,PARRY,DUEL);
        add("monk.3",HEALTH,RESIST,WILL,FALL,LAST);
        add("monk.4",ARMOR,PARRY,RESIST,STEP,HOLD);
    }
}
