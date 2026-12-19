package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Realm.*;

/** Saved by symbolic names. Dates are the first recorded day, including imported progress. */
final class Chronicle {
    enum Source {
        ROADS("открытия"), MARKET("торговлю"), HUNT("победы"), ERRAND("поручения");
        final String label;
        Source(String text){label=text;}
    }
    enum Past {
        COURIER("Гонец","Вы носили письма между заставами. На последней переправе вас спасли лодочники.",
                "Попутный ветер","Плохой торг",Source.ROADS,Source.MARKET,Good.BREAD,3,Good.WOOD,4,"Вернуть лодочникам древесину для ремонта."),
        FACTOR("Приказчик","Вы вели счета на постоялом дворе и помните цену каждой меры муки.",
                "Верный счёт","Домосед",Source.MARKET,Source.ROADS,Good.GRAIN,6,Good.BREAD,4,"Накормить путников за счёт старого долга."),
        RANGER("Следопыт","Вы водили обозы мимо засад. Однажды караван ушёл без двух вьючных лошадей.",
                "Зоркий глаз","Нелюдимость",Source.HUNT,Source.ERRAND,Good.LEATHER,2,Good.GRAIN,8,"Запасти корм для новых лошадей."),
        HEALER("Лекарь","Вы учились у деревенской знахарки. Она попросила помочь зимнему приюту.",
                "Милосердие","Мирный нрав",Source.ERRAND,Source.HUNT,Good.WOOL,2,Good.WOOL,5,"Собрать шерсть для тёплых одеял."),
        MINER("Рудознатец","Вы находили жилы в глухих горах. Мастер доверил вам последний запас руды.",
                "Чутьё к тропам","Одиночка",Source.ROADS,Source.ERRAND,Good.ORE,3,Good.STONE,12,"Передать камень для укрепления шахты."),
        SMITH("Подмастерье","Вы выросли у горна. Однажды кузнец заплатил за вас дорожную пошлину.",
                "Знаток ремесла","Осторожность",Source.MARKET,Source.HUNT,Good.TOOLS,2,Good.ORE,5,"Пополнить запас руды для кузнеца."),
        WARDEN("Дозорный","Вы держали ночные смены у ворот. Старый караул всё ещё ждёт припасов.",
                "Ветеран","Неуступчивость",Source.HUNT,Source.MARKET,Good.BREAD,4,Good.TOOLS,3,"Принести железо для ремонта ворот."),
        HOST("Трактирщик","Ваш кров часто был открыт для странников. Соседи помогли пережить неурожай.",
                "Радушие","Привычка к дому",Source.ERRAND,Source.ROADS,Good.WOOD,4,Good.GRAIN,10,"Вернуть соседям зерно для посева.");
        final String label,story,strength,weakness,promise;
        final Source plus,minus;
        final Good gift,due;
        final int amount,need;
        Past(String label,String story,String strength,String weakness,Source plus,Source minus,Good gift,int amount,Good due,int need,String promise){
            this.label=label;this.story=story;this.strength=strength;this.weakness=weakness;
            this.plus=plus;this.minus=minus;this.gift=gift;this.amount=amount;this.due=due;this.need=need;this.promise=promise;
        }
    }
    static String itemName(Good good){
        return switch(good){
            case TOOLS -> "железные слитки";
            case GRAIN -> "пшеница";
            case WOOD -> "дубовые брёвна";
            case STONE -> "булыжник";
            case ORE -> "необработанное железо";
            case WOOL -> "белая шерсть";
            default -> good.label;
        };
    }
    enum Deed {
        ROOTS("Родная земля","Выбрать родину",1), WORD("Человек слова","Исполнить обещание прошлого",1),
        DELIVERY("Хлеб для путников","Сдать первое поручение",1), GROWTH("Первые уроки","Достичь второго уровня",2),
        TRAIL("За горизонтом","Открыть пять мест",5), ATLAS("Знаток дорог","Открыть двадцать мест",20),
        TRADE("Рыночный ряд","Довести торговый опыт до десяти",10), SILVER("Золотые весы","Довести торговый опыт до тридцати",30),
        LAND("Своя земля","Купить участок",1), VILLAGE("Первый колокол","Основать деревню",1),
        CRAFT("Мастер своего дела","Открыть три предприятия",3), LORE("Хранитель знаний","Изучить три искусства",3);
        final String label,task;final int goal;
        Deed(String label,String task,int goal){this.label=label;this.task=task;this.goal=goal;}
    }
    enum Title {
        KEEPER("Хранитель слова",Deed.ROOTS,Deed.WORD,"+1 к положительным изменениям доверия поселений"),
        FRIEND("Друг путников",Deed.DELIVERY,Deed.GROWTH,"+10 опыта за поручение"),
        EXPLORER("Землепроходец",Deed.TRAIL,Deed.ATLAS,"+8 опыта за открытие места"),
        BROKER("Мастер торга",Deed.TRADE,Deed.SILVER,"+5 опыта героя за торговлю"),
        LORD("Землевладелец",Deed.LAND,Deed.VILLAGE,"+1 к росту доверия в своей деревне, +5 опыта за поручение"),
        SCHOLAR("Мастер традиций",Deed.CRAFT,Deed.LORE,"+4 опыта за победу");
        final String label,effect;final Deed first,second;
        Title(String name,Deed first,Deed second,String effect){label=name;this.first=first;this.second=second;this.effect=effect;}
    }
    Past past;
    Title title;
    boolean fulfilled;
    Map<Deed,Integer> dates=new EnumMap<>(Deed.class);

    int progress(Citizen c,Deed d){
        return switch(d){
            case ROOTS -> c.origin.isEmpty()?0:1;
            case WORD -> fulfilled?1:0;
            case DELIVERY -> c.firstPaid?1:0;
            case GROWTH -> c.hero.level;
            case TRAIL,ATLAS -> c.discovered.size();
            case TRADE,SILVER -> c.skill;
            case LAND -> c.plots.size();
            case VILLAGE -> c.founded.isEmpty()?0:1;
            case CRAFT -> (int)c.plots.stream().filter(q->q.trade!=null).count();
            case LORE -> c.lore.size();
        };
    }
    boolean record(Citizen c,int hour){
        boolean changed=false;
        for(var d:Deed.values())if(!dates.containsKey(d)&&progress(c,d)>=d.goal){
            dates.put(d,1+hour/24);changed=true;
        }
        return changed;
    }
    void choose(Citizen c,Past choice){
        require(!c.origin.isEmpty(),"Сначала выберите родину.");
        require(past==null&&choice!=null,"Прошлое уже выбрано.");
        past=choice;c.note("Моё прошлое · "+choice.label+". "+choice.promise);
    }
    void fulfill(Citizen c,Town town,Runnable take){
        require(past!=null&&!fulfilled,"Нет невыполненного обещания.");
        Math.addExact(town.get(past.due),past.need);
        take.run();
        town.add(past.due,past.need);fulfilled=true;
        c.credit(town,3);c.hero.skills++;
        c.note("Обещание исполнено · "+town.name+". Получено очко навыков.");
    }
    boolean unlocked(Title t){return t!=null&&dates.containsKey(t.first)&&dates.containsKey(t.second);}
    void equip(Title t){
        require(t==null||unlocked(t),"Сначала выполните оба условия.");
        title=t;
    }
    int xp(Source source,int base){
        int value=past==null?base:past.plus==source?base+Math.round(base*.25f):past.minus==source?base-Math.round(base*.2f):base;
        if(!unlocked(title))return value;
        return value+switch(title){
            case FRIEND -> source==Source.ERRAND?10:0;
            case LORD -> source==Source.ERRAND?5:0;
            case EXPLORER -> source==Source.ROADS?8:0;
            case BROKER -> source==Source.MARKET?5:0;
            case SCHOLAR -> source==Source.HUNT?4:0;
            default -> 0;
        };
    }
    int trust(Citizen c,Town t,int amount){
        return amount>0&&unlocked(title)&&(title==Title.KEEPER||title==Title.LORD&&t.id.equals(c.founded))?amount+1:amount;
    }
}
