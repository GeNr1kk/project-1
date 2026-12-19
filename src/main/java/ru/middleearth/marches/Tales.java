package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Realm.*;

/** Persist accepted terms, never re-roll a live adventure when a town changes. */
final class Tales {
    enum Kind {
        BREAD("Пустые печи","За воротами ночуют семьи с тракта. Пекарь просит разделить с ними хлеб.",Good.BREAD,4,44),
        GRAIN("До первого снега","Амбарщик отложил последнее зерно на посев. Помогите пополнить запас.",Good.GRAIN,8,38),
        WOOD("Сломанный частокол","Ночной ветер повалил ограду. Плотники ждут брёвна у ворот.",Good.WOOD,6,42),
        PATROL("Сигнальные огни","Два дозорных поста не ответили на сигнал. Проверьте окраины по порядку.",null,2,54),
        NIGHT("Ночная смена","Караульные слышат шаги за стенами. Обойдите обе стороны города после заката.",null,2,76),
        HUNT("Тени на тракте","Дозор ищет тех, кто грабит обозы. Победите бойца вражеского отряда за городом.",null,1,90),
        HERD("Тропа копыт","Пастух потерял стадо. Найдите дикое животное и рассмотрите его, крадучись.",null,1,56),
        AID("Чужой костёр","На дорогах ждут помощи путники. Почините повозку, накормите беженцев или сверьте карты.",null,1,68),
        LETTER("Под сургучом","Печать посланника треснула. Доставьте устное предупреждение соседям и получите ответ.",null,1,120),
        BEACON("Последний огонь","Вашим донесениям верят. Посетите три сигнальных рубежа и вернитесь с вестью.",null,3,126);
        final String title,text;
        final Good good;
        final int count,pay;
        Kind(String title,String text,Good good,int count,int pay){
            this.title=title;this.text=text;this.good=good;this.count=count;this.pay=pay;
        }
        boolean patrol(){return this==PATROL||this==NIGHT||this==BEACON;}
    }
    record Offer(Kind kind,String home,String other,int day,int turn,int silver,int experience){
        Offer(Kind kind,String home,String other,int day,int turn,int silver){
            this(kind,home,other,day,turn,silver,0);
        }
        // Preserve accepted legacy terms when the price or the reward table changes.
        int baseXp(){return experience>0?experience:25+silver/4;}
    }
    static Offer terms(Kind k,Town town,Town other,int day,int turn,int hour){
        int distance=k==Kind.LETTER?other.distance(town.x,town.z):0;
        int pay=k.pay+Math.min(140,distance/150);
        if(k.good!=null){
            // Account for each unit withdrawn, never pay commodity inflation as XP.
            int replacement=town.supplyCost(k.good,k.count,hour);
            pay=Math.max(k.pay,replacement+10)+(town.get(k.good)<10?6:0);
        }
        int xp=switch(k){
            case BREAD,GRAIN,WOOD->35;
            case PATROL,HERD->42;
            case AID,NIGHT->54;
            case HUNT->65;
            case BEACON->78;
            case LETTER->55+Math.min(35,distance/600);
        };
        return new Offer(k,town.id,k==Kind.LETTER?other.id:"",day,turn,pay,xp);
    }
    static final class Log {
        Offer active;
        long until;
        int step,wins,gifts,expired;
        Map<String,Integer> closed=new HashMap<>(),service=new HashMap<>();
        List<String> history=new ArrayList<>();
        boolean tracking=true;
        void note(String line){history.add(0,line);while(history.size()>12)history.removeLast();}
        boolean expire(long now){
            if(active==null||now<until)return false;
            note(active.kind.title+" · срок истёк");expired++;active=null;return true;
        }
        void abandon(Offer expected){
            verify(expected);note(active.kind.title+" · отказ");active=null;
        }
        void verify(Offer expected){require(active!=null&&active.equals(expected),"Это поручение уже закрыто.");}
        void accept(Offer offer,Realm r,Town town,long now){
            require(active==null,"Сначала завершите текущее дело.");
            require(offers(r,town,this,now).contains(offer),"Предложение изменилось. Откройте книгу снова.");
            active=offer;step=0;tracking=true;
            until=now+(offer.kind==Kind.LETTER||offer.kind==Kind.AID?144000L:96000L);
            closed.entrySet().removeIf(e->e.getValue()<offer.day);
            closed.put(key(offer.home,offer.kind),offer.day);
        }
        void advance(Kind event,long now){
            if(active!=null&&active.kind==event&&now<until&&step<event.count)step++;
        }
        void finish(Citizen c,Town town,Offer expected,long now,boolean gift){
            verify(expected);var k=active.kind;
            require(now<until&&town.id.equals(active.home)&&(k.good!=null||step>=k.count),"Поручение ещё не выполнено.");
            require(gift?town.treasury<=Integer.MAX_VALUE-active.silver:c.coins<=Integer.MAX_VALUE-active.silver,"Нет места для серебра.");
            if(k.good!=null)town.add(k.good,k.count);
            if(gift){town.treasury+=active.silver;gifts++;}else c.coins+=active.silver;
            c.credit(town,gift?4:2);
            if(k.patrol()||k==Kind.HUNT)town.unrest=Math.max(0,town.unrest-1);
            service.merge(town.id,1,Integer::sum);
            String line=town.name+" · "+k.title+(gift?" · дар городу":" · +"+active.silver+" серебра");
            note(line);c.note(line);wins++;active=null;
        }
    }
    static String key(String home,Kind kind){return home+"/"+kind;}
    static List<Offer> offers(Realm r,Town town,Log log,long now){
        int day=(int)(now/48000);
        int seed=Objects.hash(town.id,day);
        var options=new LinkedHashSet<Kind>();
        int completed=log.service.getOrDefault(town.id,0);
        if(completed>=3&&completed%4==3)options.add(Kind.BEACON);
        if(town.unrest>0||town.guards<6)options.add(Kind.HUNT);
        Kind supply=Kind.BREAD;
        for(var k:List.of(Kind.GRAIN,Kind.WOOD))
            if(town.get(k.good)<town.get(supply.good))supply=k;
        options.add(supply);options.add((seed&1)==0?Kind.PATROL:Kind.NIGHT);
        options.add((seed&2)==0?Kind.HERD:Kind.AID);
        options.add(Kind.LETTER);
        options.add(Kind.HUNT);
        var other=r.towns.values().stream().filter(t->!t.id.equals(town.id)&&t.distance(town.x,town.z)>400)
            .min(Comparator.comparingInt(t->t.distance(town.x,town.z))).orElse(null);
        var result=new ArrayList<Offer>();
        for(var k:options){
            if(log.closed.getOrDefault(key(town.id,k),-1)>=day||k==Kind.LETTER&&other==null)continue;
            result.add(terms(k,town,other,day,Math.floorMod(seed+k.ordinal(),4),r.hour));
        }
        return result;
    }
    record Place(int x,int z,int radius){
        boolean near(int a,int b){return Math.hypot((double)x-a,(double)z-b)<=radius;}
        String label(){return "X "+x+"  Z "+z+"  ·  радиус "+radius;}
    }
    static Place goal(Realm r,Offer a,int step){
        var t=r.towns.get(a.home);
        if(step>=a.kind.count||a.kind.good!=null)return new Place(t.x,t.z,180);
        if(a.kind==Kind.LETTER){
            var dest=r.towns.get(a.other);
            return dest==null?null:new Place(dest.x,dest.z,180);
        }
        if(!a.kind.patrol())return null;
        int dir=(a.turn+step)%4;
        int radius=a.kind==Kind.BEACON?300:215;
        return new Place(t.x+new int[]{1,0,-1,0}[dir]*radius,t.z+new int[]{0,1,0,-1}[dir]*radius,55);
    }
}
