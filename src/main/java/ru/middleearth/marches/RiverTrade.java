package ru.middleearth.marches;

import java.util.List;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Realm.Good.*;

final class RiverTrade {
    static final String LAKE="long_lake", FOREST="thranduil_halls";
    static final List<Good> GOODS=List.of(FISH,WINE,LEMBAS);
    static boolean port(String id){return LAKE.equals(id)||FOREST.equals(id);}
    static boolean fishRoad(Town a,Town b){
        return LAKE.equals(a.id)&&NorthTrade.DALE.equals(b.id);
    }
    static boolean market(Town t,Good g){
        if(g.west())return WestRoad.town(t.id);
        return !g.riverGoods()||port(t.id)||g==FISH&&NorthTrade.DALE.equals(t.id);
    }
    static boolean pair(Town a,Town b){return a!=b&&port(a.id)&&port(b.id);}
    static boolean open(Realm r){
        var a=r.towns.get(LAKE);var b=r.towns.get(FOREST);
        return a!=null&&b!=null&&!a.external&&!b.external&&"bree".equals(a.ruler)&&"elven".equals(b.ruler)
                &&r.relations(a.ruler,b.ruler)>-50;
    }
    static int time(Good g){return g==FISH?6:g==WINE?14:22;}
    static int amount(Good g){return g==FISH?16:4;}
    static String source(Good g){return g==FISH?LAKE:FOREST;}
    static String target(Good g){return g==FISH?FOREST:LAKE;}
    static String hold(Realm r,Good g){
        if(!open(r))return "Путь закрыт";
        var a=r.towns.get(source(g));var b=r.towns.get(target(g));
        int n=amount(g);
        if(a.get(g)<n)return "Не хватает груза";
        if(b.treasury<n*g.base)return "Мало серебра";
        int incoming=0;
        for(var j:r.trips)if(j.to.equals(b.id)&&j.good==g)incoming+=j.load;
        return b.get(g)+incoming+n>64?"Нет места на складе":"";
    }
    private static void consume(Town t,Good g,int n){t.add(g,-Math.min(n,t.get(g)));}
    static void tick(Realm r){
        var a=r.towns.get(LAKE);var b=r.towns.get(FOREST);
        if(a==null||b==null||a.external||b.external)return;
        a.riverside=b.riverside=true;
        int h=r.hour%24;
        if(h==5||h==17){
            if((a.pierDisabled&1)==0&&a.get(FISH)<=86){
                int n=(a.pierDisabled&2)==0?12:6;
                a.add(FISH,n);a.fishCaught+=n;
            }
        }
        if((b.pierDisabled&1)==0){
            if(b.cellarBatch>0&&r.hour>=b.cellarReady){
                b.add(WINE,b.cellarBatch);b.wineBottled+=b.cellarBatch;b.cellarBatch=0;
            }
            // Local grape harvest goes into a single sealed batch until the next day.
            if(h==10&&b.cellarBatch==0&&b.get(WINE)<=58){
                b.cellarBatch=6;b.cellarReady=r.hour+24;
            }
        }
        if(h==18){
            if((b.pierDisabled&2)==0&&b.get(FLOUR)>=3&&b.get(LEMBAS)<=58){
                b.add(FLOUR,-3);b.add(LEMBAS,6);b.lembasBaked+=6;
            }
            consume(a,FISH,4);consume(a,WINE,4);consume(a,LEMBAS,4);
            consume(b,FISH,16);consume(b,WINE,2);consume(b,LEMBAS,2);
        }
        var dale=r.towns.get(NorthTrade.DALE);
        if(h==20&&dale!=null&&!dale.external&&a.ruler.equals(dale.ruler)&&a.get(FISH)>=20
                &&dale.get(FISH)<=20&&dale.treasury>=4*FISH.base
                &&r.trips.stream().noneMatch(j->j.from.equals(LAKE)&&j.to.equals(dale.id)&&j.good==FISH)){
            var j=WorldEconomy.dispatch(r,a,dale,FISH,4,Passage.ROAD,"",null,FISH.base);
            j.leg=1;j.driver="Рыбный обоз Эсгарота";j.fishRoad=true;
        }
        for(Good g:GOODS){
            if(h!=time(g)||!hold(r,g).isEmpty())continue;
            var from=r.towns.get(source(g));var to=r.towns.get(target(g));
            if(r.trips.stream().anyMatch(j->j.riverTrade&&j.good==g&&j.start==r.hour))continue;
            var j=WorldEconomy.dispatch(r,from,to,g,amount(g),Passage.RIVER,"",null,g.base);
            j.leg=1;j.riverTrade=true;
            j.driver=g==FISH?"Рыбаки Эсгарота":g==WINE?"Лесные погреба":"Пекари Лесного королевства";
            if(from.floodUntil>r.hour||to.floodUntil>r.hour)j.end+=6;
        }
    }
}
