package ru.middleearth.marches;

import static ru.middleearth.marches.Realm.*;

/** Two offset departures a day in each direction. Contract prices are fixed at the base price. */
final class NorthTrade {
    static final String DALE="dale_city", MOUNTAIN="erebor";
    static boolean city(String id){return DALE.equals(id)||MOUNTAIN.equals(id);}
    static boolean pair(Town a,Town b){return a!=b&&city(a.id)&&city(b.id);}
    static boolean open(Realm r){
        var a=r.towns.get(DALE);var b=r.towns.get(MOUNTAIN);
        return a!=null&&b!=null&&!a.external&&!b.external&&"bree".equals(a.ruler)&&"dwarves".equals(b.ruler)
            &&r.relations(a.ruler,b.ruler)>-50;
    }
    static boolean staffed(Town t,String job){
        return t.residents.stream().anyMatch(v->job.equals(v.job)&&v.employer.isEmpty());
    }
    static void work(Realm r,Town t){
        if(r.hour%12!=0)return;
        boolean dale=DALE.equals(t.id);
        if(dale){
            if(staffed(t,"farmer")&&(t.northDisabled&1)==0&&t.get(Good.GRAIN)<=180){
                int tools=Math.min(4,t.get(Good.TOOLS));
                int harvest=8+3*tools;
                t.add(Good.TOOLS,-tools);t.add(Good.GRAIN,harvest);t.northOutput+=harvest;
            }
            if(staffed(t,"miller")&&(t.northDisabled&2)==0&&t.get(Good.GRAIN)>=8&&t.get(Good.FLOUR)<=96){
                t.add(Good.GRAIN,-8);t.add(Good.FLOUR,8);
            }
        }else{
            if(staffed(t,"farmer")&&(t.northDisabled&1)==0&&t.get(Good.ORE)<=180)t.add(Good.ORE,8);
            if(staffed(t,"builder")&&t.get(Good.WOOD)<100)t.add(Good.WOOD,4);
            if(staffed(t,"smith")&&(t.northDisabled&2)==0&&t.get(Good.TOOLS)<=92){
                int n=Math.min(4,Math.min(t.get(Good.ORE)/2,t.get(Good.WOOD)));
                t.add(Good.ORE,-2*n);t.add(Good.WOOD,-n);t.add(Good.TOOLS,n);t.northOutput+=n;
            }
            if(staffed(t,"miller")&&t.get(Good.GRAIN)>=12&&t.get(Good.FLOUR)<=96){
                t.add(Good.GRAIN,-12);t.add(Good.FLOUR,8);
            }
        }
        if(staffed(t,"miller")&&t.get(Good.FLOUR)>=8&&t.get(Good.BREAD)<=40){
            t.add(Good.FLOUR,-8);t.add(Good.BREAD,8);
        }
    }
    static Trip wagon(Realm r,String from){
        for(var j:r.trips)if(j.northTrade&&j.from.equals(from))return j;
        return null;
    }
    static Good cargo(String from){return DALE.equals(from)?Good.GRAIN:Good.TOOLS;}
    static int quantity(String from){return DALE.equals(from)?12:4;}
    static int waitHours(int hour,String from){
        return 12-Math.floorMod(hour-(DALE.equals(from)?6:0),12);
    }
    static String hold(Realm r,String from){
        if(!open(r))return "Граница закрыта";
        if(wagon(r,from)!=null)return "В пути";
        Town a=r.towns.get(from),b=r.towns.get(DALE.equals(from)?MOUNTAIN:DALE);
        Good g=cargo(from);int n=quantity(from);
        if(a.get(g)<n+(g==Good.GRAIN?8:4))return "Мало товара сверх резерва";
        if(b.get(g)+n>96)return "Склад получателя полон";
        if(b.treasury<g.base*n)return "Не хватает серебра";
        return "";
    }
    static void depart(Realm r){
        if(r.hour%6!=0||!open(r))return;
        String from=r.hour%12==6?DALE:MOUNTAIN;
        if(!hold(r,from).isEmpty())return;
        Town a=r.towns.get(from),b=r.towns.get(DALE.equals(from)?MOUNTAIN:DALE);
        Good g=cargo(from);
        Trip j=WorldEconomy.dispatch(r,a,b,g,quantity(from),Passage.ROAD,"",null,g.base);
        j.northTrade=true;j.leg=1;
        j.driver=DALE.equals(from)?"Зерновой обоз Дейла":"Кузнечный обоз Эребора";
    }
}
