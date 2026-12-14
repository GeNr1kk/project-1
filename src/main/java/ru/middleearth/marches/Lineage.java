package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Realm.*;

final class Lineage {
    static final int ADULT=18, APPRENTICE=10, COURTSHIP=65;
    static boolean parentOf(Resident a,Resident b){
        return a.id.equals(b.parent)||a.id.equals(b.secondParent);
    }
    static boolean related(Resident a,Resident b){
        return a==b||parentOf(a,b)||parentOf(b,a)||(!a.familyId.isEmpty()&&a.familyId.equals(b.familyId))
            ||a.ancestry.contains(b.familyId)||b.ancestry.contains(a.familyId)
            ||!Collections.disjoint(a.ancestry,b.ancestry);
    }
    static boolean eligible(Resident v){
        return !v.minor()&&v.spouse.isEmpty()&&!v.familyId.isEmpty()&&v.employer.isEmpty()
            &&v.lodging!=null&&!v.job.equals("captain");
    }
    static boolean canMove(Resident v){
        return !v.minor()&&v.spouse.isEmpty()&&v.employer.isEmpty();
    }
    static String stage(Resident v,int day){
        if(!v.minor())return v.spouse.isEmpty()?"Взрослый житель":"В браке";
        int age=Math.max(0,day-v.born);
        return (age<APPRENTICE?"Детство":"Ученичество")+" · день "+age+" из "+ADULT;
    }
    static void advance(Realm r,Town t,int day){
        if(t.external||t.familyDay>=day)return;
        t.familyDay=day;
        Society.seed(t);
        for(var v:t.residents)if(v.minor()&&day-v.born>=ADULT){
            v.job=v.apprenticeship;
            t.linked=false;
            r.report(t.name+" · "+v.name+" завершает учёбу. Новое ремесло — "+Profession.of(t,v).title+".");
        }
        // At most one wedding per settlement per day. Break ties by stable resident ID.
        Resident first=null,second=null;
        int best=COURTSHIP-1;
        for(var a:t.residents)if(eligible(a))for(var b:t.residents){
            if(a.id.compareTo(b.id)>=0||!eligible(b)||related(a,b))continue;
            int score=Math.min(Society.affinity(a,b),Society.affinity(b,a));
            if(score>best){best=score;first=a;second=b;}
        }
        if(first!=null){
            first.spouse=second.id;second.spouse=first.id;
            first.wedding=second.wedding=day;
            r.report(t.name+" · свадьба! "+first.name+" и "+second.name+" создали семью.");
        }
        if(!t.grows()||t.residents.size()>=t.housing||t.get(Good.BREAD)<12||t.unrest>0)return;
        for(var a:t.residents){
            if(a.spouse.isEmpty()||a.id.compareTo(a.spouse)>=0||day-a.wedding<4||a.lastBirth>=0)continue;
            var b=t.residents.stream().filter(v->v.id.equals(a.spouse)&&a.id.equals(v.spouse)).findFirst().orElse(null);
            if(b==null||b.lastBirth>=0||a.lodging==null||b.lodging==null||a.minor()||b.minor())continue;
            addChild(r,t,a,b,day);
            break;
        }
    }
    static Resident addChild(Realm r,Town t,Resident a,Resident b,int day){
        int slot=0;
        var taken=new HashSet<Integer>();
        for(var v:t.residents)taken.add(v.home);
        while(taken.contains(slot))slot++;
        var child=new Resident("r"+(++r.serial),childName(t,r.serial),"child",slot);
        child.parent=a.id;child.secondParent=b.id;child.born=day;
        child.familyId=a.familyId;child.surname=a.surname;
        for(var p:List.of(a,b)){
            child.ancestry.add(p.familyId);child.ancestry.addAll(p.ancestry);
            child.bonds.put(p.id,80);p.bonds.put(child.id,80);p.lastBirth=day;
        }
        child.apprenticeship=(r.serial%2==0?a:b).job;
        t.residents.add(child);Society.seed(t);
        t.linked=false;t.nextSurvey=0;
        r.report(t.name+" · у "+a.name+" и "+b.name+" пополнение. Имя ребёнка — "+child.name+".");
        return child;
    }
    private static String childName(Town t,int serial){
        String names=switch(t.culture){
            case "shire" -> "Лотта Тоби Мэлли Фредо";
            case "gondor" -> "Эрен Лотир Финдис Ардир";
            case "rohan" -> "Эльфвин Хальда Беорн Эдлин";
            case "elven" -> "Элиэн Финриэль Линвен Орелин";
            case "dwarves" -> "Нари Дори Руна Бруни";
            case "mordor" -> "Граш Мурз Лугаш Зог";
            case "east","harad","jungle" -> "Азир Мира Нури Фара";
            default -> "Рован Ида Одо Мэй";
        };
        return names.split(" ")[serial%4];
    }
}
