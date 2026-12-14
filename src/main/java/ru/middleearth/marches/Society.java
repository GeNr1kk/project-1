package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Realm.*;

final class Society {
    enum Trait {
        WARM("Приветливый","Хорошо, что заглянули. Как дорога?"),
        QUIET("Молчаливый","У дальней стены тише. Там и посижу."),
        PROUD("Гордый","За работу моего дома мне краснеть не приходится."),
        GENEROUS("Щедрый","Разделим хлеб, если вы голодны."),
        BLUNT("Прямой","Говорите прямо, что вам нужно."),
        CURIOUS("Любознательный","Что нового видели за перевалом?");
        final String title,line;
        Trait(String title,String line){this.title=title;this.line=line;}
    }
    static List<Resident> people(Town t){return t.external?t.visitors:t.residents;}
    static boolean seed(Town t){
        boolean changed=false;
        var people=people(t);
        for(var v:people){
            if(v.trait!=null)continue;
            int hash=Objects.hash(t.id,v.id);
            v.trait=Trait.values()[Math.floorMod(hash^(hash>>>12),Trait.values().length)];
            v.outfit=Math.floorMod(hash,8);
            if(v.familyId.isEmpty()){
                String group=v.id.startsWith("settled_")?v.id:v.origin.isEmpty()?"house"+v.home/2:"arrivals"+v.origin;
                v.familyId=t.id+"/"+group;
                String[] names=switch(t.culture){
                    case "dwarves" -> new String[]{"Медный Молот","Каменный Свод","Серебряная Жила","Стальная Наковальня"};
                    case "shire" -> new String[]{"Верески","Норники","Луговики","Ореховники"};
                    case "rohan" -> new String[]{"Белая Грива","Быстрый Брод","Золотой Колос","Серый Холм"};
                    case "gondor" -> new String[]{"Дом Эрен","Дом Фалас","Дом Арвенор","Дом Кален"};
                    case "elven" -> new String[]{"Звёздная Роса","Лунный Лист","Светлая Ветвь","Речная Песнь"};
                    case "east" -> new String[]{"Янтарная Степь","Дом Медника","Золотой Лён","Берег Рун"};
                    case "harad" -> new String[]{"Дом Солнца","Белый Парус","Красные Пески","Южный Берег"};
                    case "jungle" -> new String[]{"Высокие Пальмы","Длинная Река","Зелёный Камень","Певчие Птицы"};
                    case "snow" -> new String[]{"Полярная Звезда","Белый Лис","Тихий Залив","Ледяной Мыс"};
                    default -> new String[]{"Северный Ветер","Старый Мост","Высокий Дуб","Дальний Путь"};
                };
                v.surname=names[Math.floorMod(v.familyId.hashCode(),names.length)];
            }
            changed=true;
        }
        if(!t.external){
            for(var v:people)if(!v.origin.isEmpty()&&v.parent.isEmpty()&&!v.id.startsWith("settled_")){
                for(var elder:people)if(kin(v,elder)&&elder.home<v.home&&elder.parent.isEmpty()){
                    v.parent=elder.id;changed=true;break;
                }
            }
        }
        return changed;
    }
    static String familyRole(Resident viewer,Resident relative){
        if(viewer.spouse.equals(relative.id))return "Супруги";
        if(Lineage.parentOf(relative,viewer))return "Родитель";
        if(Lineage.parentOf(viewer,relative))return relative.minor()?"Ребёнок":"Взрослый ребёнок";
        if(!viewer.parent.isEmpty()&&viewer.parent.equals(relative.parent))return "Брат или сестра";
        return "Родня";
    }
    static boolean kin(Resident a,Resident b){return a.spouse.equals(b.id)||Lineage.related(a,b);}
    static int affinity(Resident a,Resident b){
        String pair=a.id.compareTo(b.id)<0?a.id+"/"+b.id:b.id+"/"+a.id;
        int start=Math.floorMod(Integer.rotateLeft(pair.hashCode()*0x9e3779b9,13),41)-15;
        return a.bonds.getOrDefault(b.id,kin(a,b)?45:start);
    }
    static String relation(int n){return n>=65?"Близкие друзья":n>=25?"Дружба":n<=-25?"Ссора":n<0?"Недоверие":"Знакомство";}
    static void meet(Resident a,Resident b,boolean sharedMeal){
        int change=sharedMeal?6:2;
        if(a.trait==Trait.WARM||b.trait==Trait.WARM||a.trait==Trait.GENEROUS||b.trait==Trait.GENEROUS)change+=3;
        if(a.trait==Trait.QUIET||b.trait==Trait.QUIET)change--;
        if(a.trait==Trait.PROUD&&b.trait==Trait.BLUNT||b.trait==Trait.PROUD&&a.trait==Trait.BLUNT)change=-6;
        int n=Math.clamp(affinity(a,b)+change,-100,100);
        a.bonds.put(b.id,n);b.bonds.put(a.id,n);
    }
    static boolean evening(Town t,int hour){
        int day=hour/24;
        if(hour%24<21||t.socialDay>=day||t.external)return false;
        t.socialDay=day;
        for(int i=0;i<t.residents.size();i++)for(int j=0;j<i;j++){
            var a=t.residents.get(i);var b=t.residents.get(j);
            boolean meal=a.lastSupperDay==day&&b.lastSupperDay==day;
            if(meal||a.lastDeliveryDay==day&&b.lastDeliveryDay==day)meet(a,b,meal);
        }
        return true;
    }
    static String label(String culture){
        return switch(culture){
            case "shire"->"Шир";case "bree"->"Север";case "dwarves"->"Гномы";case "mordor"->"Земли Тени";
            case "gondor"->"Гондор";case "rohan"->"Рохан";case "elven"->"Эльфы";case "east"->"Восток";
            case "jungle"->"Дальний Харад";case "harad"->"Харад";case "snow"->"Форохель";default->culture;
        };
    }
}
