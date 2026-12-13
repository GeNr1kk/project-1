package ru.middleearth.marches;

import static ru.middleearth.marches.Realm.*;

/** The stores are separate from trade stock and run even with both cities unloaded. */
final class FortSupply {
    static final String CITY="helms_deep";
    static boolean open(Town a,Town b){
        return a!=null&&b!=null&&!a.external&&!b.external&&"rohan".equals(a.ruler)&&"rohan".equals(b.ruler);
    }
    static int ration(Town t){return (t.guards+3)/4;}
    static void initialize(Town t){
        if(!t.fortInitialized){
            int grain=Math.min(16,t.get(Good.GRAIN)), wool=Math.min(4,t.get(Good.WOOL));
            t.add(Good.GRAIN,-grain);t.add(Good.WOOL,-wool);
            t.fortGrain+=grain;t.fortWool+=wool;t.fortInitialized=true;
        }
    }
    static void tick(Realm r){
        var t=r.towns.get(CITY);
        if(t==null||t.external)return;
        initialize(t);
        if(r.hour%12==0){
            int food=ration(t);
            boolean ready=t.fortGrain>=food&&t.fortWool>0;
            t.fortGrain=Math.max(0,t.fortGrain-food);
            if(r.hour%24==0&&t.fortWool>0)t.fortWool--;
            if(ready){
                t.fortShortage=0;
                if(r.hour%24==0&&t.guards<Math.min(16,14+t.garrisonBonus))t.guards++;
            }else{
                if(++t.fortShortage==1)r.report("Хорнбург просит зерно и шерсть для гарнизона.");
                if(t.fortShortage%2==0&&t.guards>2)t.guards--;
            }
        }
        var a=r.towns.get("edoras");
        if(!open(a,t)||r.relations(a.ruler,t.ruler)<-50)return;
        if(r.hour%24==0){
            // The royal farms deliver their daily tithe before merchants open.
            if(a.get(Good.GRAIN)<64)a.add(Good.GRAIN,12);
            if(a.get(Good.WOOL)<24)a.add(Good.WOOL,3);
        }
        if(r.hour%6!=0)return;
        if(t.fortGrain<=16)order(r,a,t,Good.GRAIN,24-t.fortGrain,8);
        if(t.fortWool<=4)order(r,a,t,Good.WOOL,8-t.fortWool,1);
    }
    private static void order(Realm r,Town a,Town b,Good g,int wanted,int keep){
        if(r.trips.stream().anyMatch(j->j.fortSupply&&j.good==g))return;
        int n=Math.min(wanted,Math.min(a.get(g)-keep,b.treasury/Math.max(1,b.quote(g,0,false,r.hour))));
        if(n<=0)return;
        var j=WorldEconomy.dispatch(r,a,b,g,n,Passage.ROAD,"",null);
        j.fortSupply=true;j.leg=1;j.driver="Обоз Хорнбурга";
        j.end=r.hour+12+(a.floodUntil>r.hour||b.floodUntil>r.hour?6:0);
    }
    static void arrive(Realm r,Trip j,Town a,Town b){
        if(!open(a,b)){
            if(a!=null)a.add(j.good,j.load);
            if(b!=null)b.treasury+=j.paid;
            r.report("Путь в Хорнбург закрыт. Обоз вернулся в Эдорас.");
            return;
        }
        a.treasury+=j.paid;
        if(j.good==Good.GRAIN)b.fortGrain+=j.load;
        else b.fortWool+=j.load;
        b.fortLastSupply=r.hour;b.fortShipments++;
        r.report("Хорнбург получил из Эдораса "+j.good.label+" ×"+j.load+".");
    }
}
