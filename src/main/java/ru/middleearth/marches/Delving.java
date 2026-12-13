package ru.middleearth.marches;

import static ru.middleearth.marches.Realm.*;

/** The underground market trades via the two existing gates. One cycle per three economic hours. */
final class Delving {
    static final String CITY="khazad_dum";
    static Town found(Realm r){
        var t=new Town(CITY,"Кхазад-дум","dwarves",43520,18048,false);
        t.fixedCity=true;t.regional=true;t.housing=12;
        t.meeting=new Place(43520,88,18048);
        String[] names={"Бруни","Тельви","Нали","Грима","Фундин","Дарви","Хорин","Вига","Трорин","Кара","Руни","Сигна"};
        for(int i=0;i<names.length;i++){
            String job=i<4?"farmer":i<8?"smith":i<10?"builder":"cook";
            t.residents.add(new Resident("kd_"+i,names[i],job,i));
        }
        Society.seed(t);
        r.towns.put(CITY,t);
        return t;
    }
    static boolean staffed(Town t,int i){
        return (t.hallStations&(1<<i))!=0&&t.residents.get(i).employer.isEmpty();
    }
    static void work(Realm r,Town t){
        int hour=r.hour%24;
        if(hour==6||hour==18){
            exchange(r,t,r.towns.get("west_gate"));
            exchange(r,t,r.towns.get("dimrill_dale"));
        }
        if(hour<6||hour>18)return;
        for(int i=0;i<12;i++){
            if(!staffed(t,i))continue;
            if(i<4){
                if(hour>12||t.get(Good.ORE)>94||t.get(Good.TOOLS)<1)continue;
                if(hour==6)t.add(Good.TOOLS,-1);
                t.add(Good.ORE,2);t.hallMined+=2;
            }else if(i<8){
                if(hour<9||t.get(Good.ORE)<2||t.get(Good.WOOD)<1||t.get(Good.TOOLS)>=64)continue;
                t.add(Good.ORE,-2);t.add(Good.WOOD,-1);t.add(Good.TOOLS,1);t.hallForged++;
            }else if(i<10){
                if(hour==12&&t.get(Good.STONE)<78){t.add(Good.STONE,2);t.hallStone+=2;}
            }else if(hour==18&&t.get(Good.FLOUR)>=2&&t.get(Good.BREAD)<48){
                t.add(Good.FLOUR,-2);t.add(Good.BREAD,3);
            }
        }
    }
    private static void exchange(Realm r,Town t,Town gate){
        if(gate==null||gate.external||!gate.ruler.equals(t.ruler))return;
        if(r.hour%24==6){
            if(gate.get(Good.TOOLS)>=48)freight(r,gate,Good.TOOLS,16,true);
            if(gate.get(Good.FLOUR)<12)freight(r,gate,Good.FLOUR,12,false);
        }
        t.hallSold+=sell(t,gate,Good.TOOLS,12,4);
        t.hallImported+=sell(gate,t,Good.WOOD,6,8);
        t.hallImported+=sell(gate,t,Good.FLOUR,4,2);
    }
    // Only gate towns touch surface roads. Avoid duplicate orders while a wagon is away.
    private static void freight(Realm r,Town gate,Good g,int n,boolean outbound){
        if(r.trips.stream().anyMatch(j->j.good==g&&gate.id.equals(outbound?j.from:j.to)))return;
        Town best=null;
        for(var other:r.towns.values()){
            if(other==gate||other.external||CITY.equals(other.id)||other.id.equals("west_gate")
                ||other.id.equals("dimrill_dale")||other.id.equals("minas_tirith")
                ||r.relations(gate.ruler,other.ruler)<0)continue;
            Town buyer=outbound?other:gate;
            if(outbound?other.get(g)>24:other.get(g)<n+12)continue;
            if(buyer.treasury<n*buyer.quote(g,0,false,r.hour))continue;
            if(best==null||gate.distance(other.x,other.z)<gate.distance(best.x,best.z))best=other;
        }
        if(best==null)return;
        var j=WorldEconomy.dispatch(r,outbound?gate:best,outbound?best:gate,g,n,Passage.ROAD,"",null);
        j.driver="Обоз Мории";j.leg=1;
    }
    private static int sell(Town from,Town to,Good g,int reserve,int limit){
        int price=g.base;
        int n=Math.min(Math.min(limit,from.get(g)-reserve),Math.min(to.treasury/price,(g==Good.TOOLS?84:48)-to.get(g)));
        if(n<=0)return 0;
        from.add(g,-n);to.add(g,n);
        from.treasury+=n*price;to.treasury-=n*price;
        return n;
    }
}
