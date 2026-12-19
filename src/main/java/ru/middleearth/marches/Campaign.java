package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Realm.*;

/** Server-owned orders. The scene only reads outcomes and must never settle a trip. */
final class Campaign {
    record Writ(String town,String ruler,int reign,int deadline,int count,int pay){}
    record Change(String town,String before,String after,int hour,int tax){}
    Map<String,Integer> peace=new HashMap<>();
    List<Change> history=new ArrayList<>();
    List<String> ledger=new ArrayList<>();
    static String name(String key){
        return switch(key){
            case "gondor"->"Гондор";case "rohan"->"Рохан";case "mordor"->"Мордор";
            case "bree"->"Бри";case "shire"->"Шир";case "dwarves"->"Гномы";
            case "elven"->"Эльфы";case "harad"->"Харад";case "east"->"Восток";
            case "snow"->"Форохель";case "jungle"->"Дальний Харад";default->key;
        };
    }
    int remaining(Realm r,String a,String b){
        return Math.max(0,peace.getOrDefault(r.key(a,b),0)-r.hour);
    }
    String stance(Realm r,String a,String b){
        if(a.equals(b))return "Свои земли";
        int n=remaining(r,a,b),score=r.relations(a,b);
        if(n>0)return "Перемирие · "+n+" ч";
        return score>=75?"Союз":score<=-50?"Граница закрыта":score<0?"Напряжение":score>0?"Торговля":"Нейтралитет";
    }
    void embassy(Realm r,Citizen c,Town a,Town b,boolean armistice){
        require(!a.ruler.equals(b.ruler),"Обе земли под одной властью.");
        int old=r.relations(a.ruler,b.ruler);
        require(armistice?old<0&&remaining(r,a.ruler,b.ruler)==0:old<75,"Договор уже действует или недоступен.");
        int price=armistice?12:20;
        require(c.coins>=price,"Посольству нужно "+price+" серебра.");
        c.coins-=price;b.treasury+=price;
        String key=r.key(a.ruler,b.ruler);
        if(armistice)peace.put(key,r.hour+72);
        else r.diplomacy.put(key,Math.min(80,old+25));
        r.report(name(a.ruler)+" и "+name(b.ruler)+" · "+stance(r,a.ruler,b.ruler)+" · отношения "+r.relations(a.ruler,b.ruler));
    }
    static int toll(Realm r,Town a,Town b,Passage kind){
        int fee=kind==Passage.RIVER?2:1;
        int score=r.relations(a.ruler,b.ruler);
        int adjustment=a.ruler.equals(b.ruler)?0:score>=75?-1:score<0?2:0;
        return fee+Math.max(0,b.tax+adjustment);
    }
    void record(Realm r,String message){
        ledger.add(0,Exchange.stamp(r.hour)+" · "+message);
        if(ledger.size()>24)ledger.removeLast();
        r.report(message);
    }
    void capture(Realm r,Town t,String faction){
        if(t.ruler.equals(faction))return;
        String old=t.ruler;
        t.ruler=faction;t.reign++;t.tax=t.tax%4+1;t.unrest+=3;
        t.guildClosedUntil=r.hour+24;
        history.add(0,new Change(t.id,old,faction,r.hour,t.tax));
        if(history.size()>32)history.removeLast();
        for(var c:r.citizens.values()){
            if(c.writ!=null&&c.writ.town.equals(t.id)){
                c.writ=null;c.note("Приказ снят · в "+t.name+" сменился гарнизон. Припасы остались у вас.");
            }
            if(c.guild.member||c.guild.trial.equals(t.id))c.note(t.name+" · гильдия приостановила заказы на сутки.");
        }
    }
    void tick(Realm r){
        peace.values().removeIf(h->h<=r.hour);
        for(var c:r.citizens.values())if(c.writ!=null){
            var w=c.writ;var t=r.towns.get(w.town);
            if(t==null||t.reign!=w.reign||!w.ruler.equals(t.ruler)||t.guards<=0||r.hour>=w.deadline){
                c.writ=null;c.note("Приказ гарнизона закрыт · истёк срок или сменился заказчик.");
            }
        }

    }
    boolean recall(Realm r,Trip j){
        Town a=r.towns.get(j.from),b=r.towns.get(j.to);
        if(a==null||b==null)return false;
        boolean force=j.kind==Passage.ARMY||j.kind==Passage.RELIEF;
        boolean cargo=j.kind==Passage.ROAD&&!j.westTrade&&!j.northTrade&&!j.fishRoad&&!j.riverTrade&&!j.fortSupply;
        if(!force&&!cargo)return false;
        String reason=null;
        if(!j.destinationPower.isEmpty()&&(!j.destinationPower.equals(b.ruler)||!j.faction.equals(a.ruler)
            ||j.fromReign!=a.reign||j.toReign!=b.reign))reason="смена власти";
        else if(cargo&&r.relations(a.ruler,b.ruler)<=-50)reason="закрытая граница";
        else if(j.kind==Passage.ARMY&&(remaining(r,a.ruler,b.ruler)>0||r.relations(a.ruler,b.ruler)>=0||
            a.truceUntil>r.hour||b.truceUntil>r.hour))reason="перемирие";
        else if(j.kind==Passage.RELIEF&&r.relations(a.ruler,b.ruler)<=0)reason="союз расторгнут";
        if(reason==null||!r.trips.remove(j))return false;
        a.guards+=j.guards;
        if(!j.escort.isEmpty())r.citizen(j.escort).escort="";
        String msg="№"+j.id+" · "+a.name+" → "+b.name+" · возврат · "+reason;
        if(force)a.add(Good.BREAD,j.load);
        else {
            b.treasury+=j.paid;
            if(j.owner.isEmpty())a.add(j.good,j.load);
            else{
                var owner=r.citizen(j.owner);
                Plot source=j.source==null?null:owner.plots.stream().filter(q->q.town.equals(j.from)&&
                    q.x==j.source.x()&&q.y==j.source.y()&&q.z==j.source.z()).findFirst().orElse(null);
                if(source!=null)source.add(j.good,j.load);
                else owner.account.receipts.add(new Exchange.Goods(j.good,j.load));
                owner.note(msg+" · "+j.load+" ед. "+(source==null?"на выдаче в банке":"на складе"));
                owner.account.line(r.hour,"Возврат №"+j.id+" · "+reason);
            }
        }
        record(r,msg);return true;
    }
    static void accept(Realm r,Citizen c,Town t,int reign){
        require(c.writ==null&&t.guards>0&&t.reign==reign&&c.nextWrit<=r.hour,"Приказ уже взят или ещё не доступен.");
        int amount=t.unrest>0?8:4;
        require(t.treasury>=amount*3,"Казна не может оплатить заказ.");
        c.writ=new Writ(t.id,t.ruler,reign,r.hour+24,amount,amount*3);
        c.note("Дозор · "+t.name+" ждёт хлеб ×"+amount+" за сутки.");
    }
    static void supply(Realm r,Citizen c,Town t,Writ w,Runnable take){
        require(w!=null&&c.writ==w&&t.id.equals(w.town)&&t.ruler.equals(w.ruler)&&t.reign==w.reign&&
            t.guards>0&&r.hour<w.deadline&&t.treasury>=w.pay,"Приказ недействителен или казна пуста.");
        int balance=Math.addExact(c.coins,w.pay);Math.addExact(t.get(Good.BREAD),w.count);
        take.run();t.add(Good.BREAD,w.count);t.treasury-=w.pay;c.coins=balance;
        t.localSupport=Math.min(6,t.localSupport+1);t.unrest=Math.max(0,t.unrest-1);
        c.credit(t,2);c.writ=null;c.nextWrit=r.hour+24;c.note("Снабжение · "+t.name+" · +"+w.pay+" серебра.");
    }
}
