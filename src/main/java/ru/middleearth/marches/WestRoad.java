package ru.middleearth.marches;

import java.util.List;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Realm.Good.*;

/** Markets on the Great East Road. All times are ledger hours, independent of loaded chunks. */
final class WestRoad {
    static final String HOBBITON="hobbiton", BREE="bree";
    static final List<String> TOWNS=List.of(HOBBITON,BREE);
    static boolean town(String id){return TOWNS.contains(id);}
    static boolean open(Realm r){
        var h=r.towns.get(HOBBITON);var b=r.towns.get(BREE);
        return h!=null&&b!=null&&!h.external&&!b.external&&"shire".equals(h.ruler)
            &&"bree".equals(b.ruler)&&r.relations(h.ruler,b.ruler)>-50;
    }
    static void settle(Town t){
        if(t.westSettled)return;
        boolean hob=HOBBITON.equals(t.id);
        int home=t.residents.size();
        t.residents.add(new Resident("west_"+t.id+"_host",hob?"Руди":"Уилл","innkeeper",home));
        t.residents.add(new Resident("west_"+t.id+"_craft",hob?"Мэлла":"Джаспер",hob?"grower":"brewer",home+1));
        t.housing=Math.max(t.housing,t.residents.size());
        t.westSettled=true;t.linked=false;
        Society.seed(t);
    }
    static void tick(Realm r){
        var h=r.towns.get(HOBBITON);var b=r.towns.get(BREE);
        if(h==null||b==null||h.external||b.external)return;
        settle(h);settle(b);
        int hour=r.hour%24;
        if(hour==8){
            if((h.westDisabled&1)==0&&NorthTrade.staffed(h,"farmer")&&h.get(GRAIN)<=228){
                h.add(GRAIN,12);h.sheaves+=12;
            }
            if((h.westDisabled&2)==0&&NorthTrade.staffed(h,"grower")&&h.get(LEAF)<=64){
                h.add(LEAF,10);h.leaves+=10;
            }
        }
        if((b.westDisabled&1)==0&&NorthTrade.staffed(b,"brewer")){
            if(b.brewBatch>0&&r.hour>=b.brewDue){
                b.add(ALE,b.brewBatch);b.brewed+=b.brewBatch;b.brewBatch=0;
            }
            if(hour==9&&b.brewBatch==0&&b.get(GRAIN)>=18&&b.get(ALE)<=64){
                b.add(GRAIN,-10);b.brewBatch=10;b.brewDue=r.hour+18;
            }
        }
        if(hour==18){
            for(var t:List.of(h,b)){
                boolean hob=t==h;
                if((t.westDisabled&4)!=0||!NorthTrade.staffed(t,"innkeeper"))continue;
                t.add(ALE,-Math.min(hob?8:2,Math.max(0,t.get(ALE)-2)));
                t.add(LEAF,-Math.min(hob?2:8,Math.max(0,t.get(LEAF)-2)));
            }
        }
        if(hour==0&&r.hour/24%7==3){
            h.fairUntil=r.hour+24;h.fairStock=8;
            r.report("Ярмарка в Хоббитоне. Сегодня на рынке действуют скидки.");
        }
        if(!open(r))return;
        if(hour==10)send(r,h,b,LEAF,8);
        if(hour==12)send(r,h,b,GRAIN,6);
        if(hour==16)send(r,b,h,ALE,8);
    }
    private static void send(Realm r,Town a,Town b,Good g,int n){
        if(a.get(g)<n+(g==GRAIN?24:0)||b.treasury<n*g.base)return;
        int inbound=0;
        for(var j:r.trips)if(j.to.equals(b.id)&&j.good==g){
            if(j.westTrade&&j.start==r.hour)return;
            inbound+=j.load;
        }
        if(b.get(g)+inbound+n>(g==GRAIN?220:72))return;
        Trip j=WorldEconomy.dispatch(r,a,b,g,n,Passage.ROAD,"",null,g.base);
        j.driver=g==ALE?"Пивовары Бри":g==LEAF?"Плантаторы Шира":"Хлеборобы Шира";
        j.westTrade=true;j.leg=1;
    }
}
