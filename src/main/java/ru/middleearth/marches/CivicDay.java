package ru.middleearth.marches;

import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.RoadCycle.Sky;

/** Decisions are stable across reloads. The solar clock controls visits, ledger time limits rewards. */
final class CivicDay {
    enum Act {
        PUBLIC("В городском зале"), HOME("Дома"), MARKET("На рынке"), INN("В трактире"), FAMILY("В кругу семьи"),
        TALK("За беседой"), PLAY("Играет"), LEARN("Учится ремеслу"), WORK("За работой"),
        REFUGE("Ищет укрытие"), SHELTER("Пережидает непогоду"), REST("Отдыхает"),
        SLEEP("Сон"), DELIVERY("Доставка");
        final String label;
        Act(String label){this.label=label;}
    }
    record Custom(int fair,int rest,int gathering,String meeting) {}
    static Custom custom(String culture){
        return switch(culture){
            case "dwarves" -> new Custom(7,12,18,"Совет мастеров");
            case "elven" -> new Custom(8,14,19,"Вечер песен");
            case "gondor" -> new Custom(9,13,17,"Новости у фонтана");
            case "rohan" -> new Custom(7,11,17,"Вести с пастбищ");
            case "shire" -> new Custom(10,12,16,"Полдник");
            case "east" -> new Custom(8,13,19,"Вечерний торг");
            case "harad" -> new Custom(6,12,19,"Базар на закате");
            case "jungle" -> new Custom(7,13,18,"Речной торг");
            case "mordor" -> new Custom(6,11,16,"Смена караула");
            case "snow" -> new Custom(10,13,17,"Общий очаг");
            default -> new Custom(8,12,17,"Вести с тракта");
        };
    }
    enum Gathering {
        SONG("Песни"), TALES("Предания"), DANCE("Хоровод"), TOAST("Здравицы");
        final String label;
        Gathering(String label){this.label=label;}
    }
    static Gathering gathering(String town,int hour,boolean inn){
        int day=Math.floorDiv(hour,24);
        return Gathering.values()[Math.floorMod(day+town.hashCode()+(inn?2:0),4)];
    }
    static int seed(Resident v){return Math.floorMod(Integer.rotateLeft(v.id.hashCode()*0x9e3779b9,11),997);}
    static Act plan(Town t,Resident v,Profession job,int hour,Sky sky,boolean alarm,boolean family){
        var base=Routine.plan(v,job,hour);
        var c=custom(t.culture);
        int h=Math.floorMod(hour,24), n=seed(v), day=hour/24;
        if(alarm)return Act.REFUGE;
        if(base==Routine.SLEEP)return Act.SLEEP;
        if(base==Routine.DELIVER)return Act.DELIVERY;
        boolean severe=sky==Sky.BLIZZARD||sky==Sky.DUST;
        if(severe||sky==Sky.RAIN&&(v.minor()||!t.culture.equals("elven")||n%3==0))return Act.SHELTER;
        if(v.minor()){
            if(h<9||h>=17)return family?Act.FAMILY:Act.HOME;
            if(h>=10&&h<13&&!v.apprenticeship.isEmpty())return Act.LEARN;
            return sky==Sky.FOG?Act.HOME:Act.PLAY;
        }
        if(job==Profession.INNKEEPER&&job.shift(hour))return Act.WORK;
        if(h==c.fair+(n%2)&&((n+day)%3!=0||v.trait==Society.Trait.CURIOUS))return Act.MARKET;
        if(h==c.rest+n%2)return family&&n%2==0?Act.FAMILY:Act.REST;
        if((t.culture.equals("harad")||t.culture.equals("jungle"))&&h==14)return Act.HOME;
        if(h==c.gathering&&v.trait!=Society.Trait.QUIET)return Act.TALK;
        if(h>=18&&h<=20){
            if(family&&(h==20||n%2==0))return Act.FAMILY;
            if(v.trait==Society.Trait.QUIET)return Act.HOME;
            return h==18+(n+day)%2||v.trait==Society.Trait.WARM?Act.INN:Act.TALK;
        }
        if(base==Routine.WORK)return Act.WORK;
        if(h>=21||h<7||sky==Sky.FOG)return Act.HOME;
        return (n+day)%3==0?Act.MARKET:Act.TALK;
    }
    static boolean buyBread(Town t,Resident v,int hour){
        int day=hour/24;
        // Keep the evening ration for every household. A market snack counts
        // toward today's consumption and cannot be purchased twice on reload.
        if(v.minor()||v.lastMarketDay>=day||t.get(Good.BREAD)<=Math.max(2,t.residents.size()/2))return false;
        t.add(Good.BREAD,-1);
        t.mealsServed++;
        v.lastMarketDay=day;
        return true;
    }
    static boolean converse(Resident a,Resident b,int hour,boolean meal){
        int slot=hour/6;
        if(a==b||a.lastVisitSlot>=slot||b.lastVisitSlot>=slot)return false;
        Society.meet(a,b,meal);
        a.lastVisitSlot=b.lastVisitSlot=slot;
        a.lastCompanion=b.id;b.lastCompanion=a.id;
        return true;
    }
}
