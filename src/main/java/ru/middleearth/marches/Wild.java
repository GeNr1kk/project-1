package ru.middleearth.marches;

import java.util.*;

final class Wild {
    record Page(String id,String name,String region,String tale,String tip,String type,int health){}
    static final List<Page> pages=List.of(
        new Page("barrow_wight","Умертвие Могильников","Могильники","Только в сумерках и ночью. Холод усыпальницы сковывает ноги и ослабляет руки. На солнце дух отступает.","Уходите за край бледного круга.","Дух",32),
        new Page("misty_goblin","Гоблин перевалов","Мглистые горы","Стреляет по прежней позиции цели. Соседние гоблины слышат его крик и вступают в схватку.","Меняйте направление после замаха.","Стрелок",16),
        new Page("grey_warg","Серый варг","Горные предгорья","На закате и ночью охотится на оленей. Зов стаи собирает других варгов. После удачной охоты ненадолго сыт.","Отойдите вбок до прыжка.","Хищник",24),
        new Page("dunland_raider","Налётчик Дунланда","Дунланд","Воин из отряда Сарумана. Подняв топор, бьёт по широкой дуге. Тяжёлый удар выбивает щит из стойки.","Держите дистанцию при замахе.","Налётчик",28),
        new Page("harad_lancer","Копейщик Харада","Ближний Харад","Отряды на южных дорогах и в Итилиэне. Копейщик запоминает направление и бьёт по узкой линии.","Сойдите с линии копья.","Копейщик",25),
        new Page("umbar_corsair","Корсар Умбара","Умбар и побережье","Крюком подтягивает жертву. В портах Умбара держится и на суше, в Гондоре ищет берег.","Укройтесь за препятствием.","Корсар",23),
        new Page("woodland_stag","Лесной олень","Леса и предгорья","Пасётся при свете дня. Стадо бежит от варгов и шумных путников. В северном лесу можно встретить белого оленя.","Крадитесь, чтобы подойти ближе.","Травоядное",14),
        new Page("woodland_boar","Лесной вепрь","Рохан и Дунланд","Роется в подлеске. Раненый зверь бросается на обидчика, но не преследует его за пределами поляны.","После удара отойдите на 12 блоков.","Зверь",22),
        new Page("morgai_tracker","Следопыт Моргая","Моргай","Орк охотится с луком. Когда противник подходит близко, стрелок отступает.","Заходите под прикрытием.","Стрелок",16),
        new Page("mordor_uruk","Урук Мордора","Мордор","Тяжёлый орк разгоняется перед натиском. Не теряйте его из виду на открытой местности.","Сместитесь в сторону.","Воин",26),
        new Page("gorgoroth_troll","Тролль Горгорота","Горгорот","Удар по земле задевает всех вокруг. Пепел отмечает опасный круг.","Покиньте круг до удара.","Тролль",54),
        new Page("olog_breaker","Олог-хай","Мордор","Не боится дневного света. Широкий удар чудовища выбрасывает противника из строя.","Не стойте спиной к обрыву.","Тролль",68),
        new Page("morgul_stalker","Орк Минас Моргула","Моргульская долина","Выпад замедляет цель. Орк разрывает дистанцию сразу после удара.","Не гонитесь за ним вслепую.","Засада",20),
        new Page("white_hand_rider","Наездник Белой Руки","Изенгард","Наездник сражается верхом на варге. После гибели зверя продолжает бой пешим.","Разделите всадника и зверя.","Всадник",15),
        new Page("isengard_warg","Варг Изенгарда","Изенгард","Боевой варг разворачивается к цели и совершает прыжок вместе с наездником.","Уклоняйтесь поперёк прыжка.","Хищник",22),
        new Page("white_hand_vanguard","Урук-хай Изенгарда","Владения Сарумана","Боец Белой Руки способен вывести щит из строя и продолжить атаку вторым ударом.","Не полагайтесь только на щит.","Воин",30),
        new Page("rhun_axeman","Секироносец Руна","Земли Руна","Воин восточан описывает лезвием широкую дугу. Следите за положением его плеч.","Разорвите дистанцию.","Воин",26),
        new Page("rohan_horse","Роханская лошадь","Равнины Рохана","Табун меняет пастбища в полдень. К ночи лошади возвращаются к месту сбора.","Приручите лошадь и оседлайте её.","Табун",26),
        new Page("mountain_sheep","Горная овца","Мглистые горы","Держится на доступных склонах. Стадо ищет пологий путь к следующему пастбищу.","После заката опасайтесь гоблинов.","Стадо",12),
        new Page("forest_hind","Лесная лань","Долина Андуина и Лихолесье","Ищет корм у опушки, уступает дорогу варгам. В дождь следы быстро теряются.","Присядьте рядом со следом.","Стадо",14));
    static final Map<String,Page> byId=new LinkedHashMap<>();
    static {for(var a:pages)byId.put(a.id,a);}
    static class Record {
        int kills;
        long last;
        int x,z;
        String land="";
    }
    static class Journal {
        Map<String,Record> entries=new LinkedHashMap<>();
        void record(String name,String land,long time,int x,int z,boolean kill){
            if(!byId.containsKey(name))return;
            var item=entries.computeIfAbsent(name,k->new Record());
            item.land=land;item.last=time;item.x=x;item.z=z;
            if(kill)item.kills++;
        }
        int count(){return entries.size();}
    }
    // Entries refer to immutable IDs in the first eight pages.
    static int encounter(String region,boolean night,boolean wet,boolean coast,int roll){
        return switch(region){
            case "barrow_downs" -> night?0:-1;
            case "misty_mountains" -> night?1:18;
            case "rohan" -> night?-1:17;
            case "anduin_vale" -> night?2:19;
            case "misty_mountains_foothills" -> night?2:6;
            case "anduin_hills" -> night?2:6;
            case "dunland" -> night?3:7;
            case "rohan_uruk_highlands" -> night?3:7;
            case "near_harad","near_harad_hills","near_harad_fertile","near_harad_semi_desert",
                 "ithilien","ithilien_hills","ithilien_wasteland" -> 4;
            case "umbar","umbar_hills","umbar_forest" -> 5;
            case "pelargir","anduin_mouth","lebennin" -> coast?5:-1;
            case "mirkwood_north" -> night?-1:roll<50?19:6;
            case "woodland_realm","woodland_realm_hills","chetwood","lindon_woodlands" -> night?-1:6;
            case "rohan_woodlands","gondor_woodlands","fangorn_clearing" -> night?-1:wet||roll<65?7:6;
            default -> -1;
        };
    }
    static final int VANGUARD=pages.indexOf(byId.get("white_hand_vanguard"));
    static int companion(int kind,String land,int roll){
        if(kind==2&&land.equals("misty_mountains_foothills"))return 1;
        if(kind==3&&land.equals("rohan_uruk_highlands"))return VANGUARD;
        if(kind==5&&land.equals("umbar_hills"))return 4;
        if(roll<25&&kind==1)return 2;
        if(roll<25&&kind==5&&land.equals("umbar"))return 4;
        return -1;
    }
    static int size(int i,int roll){
        if(i==0||i==7)return 1;
        if(i>=17)return roll<40?3:2;
        if(i==6)return roll<50?2:3;
        return roll<(i==1||i==2?60:25)?2:1;
    }
}
