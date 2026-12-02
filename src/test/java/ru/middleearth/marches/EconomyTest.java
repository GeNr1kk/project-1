package ru.middleearth.marches;

import com.google.gson.Gson;
import static ru.middleearth.marches.Realm.*;

public final class EconomyTest {
    private static final Gson JSON=new Gson();
    static Realm fresh() { Realm r=new Realm(); r.found(false,0,0); return r; }
    static void check(boolean ok,String what) { if(!ok) throw new AssertionError(what); }

    public static void main(String[] args) {
        commerce(); contracts(); soldiers(); growth(); longRun();
        System.out.println("PASS cargo, treasury, price, contracts, wages, reinforcement, capture, persistence, 365-day simulation");
    }
    static void commerce() {
        Realm r=fresh(); Town a=r.towns.get("shire"),b=r.towns.get("bree");
        int stock=a.get(Good.GRAIN),budget=b.treasury;
        Trip j=WorldEconomy.dispatch(r,a,b,Good.GRAIN,4,Passage.ROAD,"",null);
        check(a.get(Good.GRAIN)==stock-4 && j.load==4 && b.treasury==budget-j.paid,"dispatch conservation");
        int before=b.get(Good.GRAIN); int cash=a.treasury;
        j.leg=1; j.end=7; // Isolate delivery from the next market shift and return purchase.
        r=JSON.fromJson(JSON.toJson(r),Realm.class); j=r.trips.getFirst(); r.hour=j.end-1;
        r.towns.get("bree").residents.clear();
        WorldEconomy.advance(r); b=r.towns.get("bree"); a=r.towns.get("shire");
        check(b.get(Good.GRAIN)==before+4 && a.treasury>=cash+j.paid,"delivery after reload");
        int high=b.quote(Good.WOOL,0,false,r.hour); b.add(Good.WOOL,64);
        check(b.quote(Good.WOOL,0,false,r.hour)<high,"demand curve");
        int after=a.get(Good.GRAIN); b.treasury=0;
        try { WorldEconomy.dispatch(r,a,b,Good.GRAIN,3,Passage.ROAD,"",null); throw new AssertionError("unfunded dispatch"); }
        catch(IllegalArgumentException expected) { check(a.get(Good.GRAIN)==after,"failed dispatch changed stock"); }
    }
    static void contracts() {
        Realm r=fresh(); Town t=r.towns.get("bree"); Citizen c=r.citizen("miller");
        Plot p=new Plot(); p.town=t.id; p.trade=Trade.MILL; p.watermill=true; c.plots.add(p); p.add(Good.GRAIN,2);
        check(WorldEconomy.produce(c,p,t)&&p.get(Good.GRAIN)==0&&p.get(Good.FLOUR)==3&&c.coins==99,"watermill shift");
        Contract k=new Contract(); k.id=1; k.town=t.id; k.quantity=3; k.good=Good.FLOUR; k.price=6;
        k.terms=Terms.SUPPLY; k.period=6; k.next=6; k.ends=24; c.contracts.add(k);
        int store=t.get(Good.FLOUR);
        WorldEconomy.settle(r,"miller",c,k);
        check(t.get(Good.FLOUR)==store+3&&p.get(Good.FLOUR)==0&&c.coins==117&&k.delivered==1&&k.next==12,"contract settlement");
        for(int i=0;i<3;i++) WorldEconomy.settle(r,"miller",c,k);
        check(c.contracts.isEmpty() && k.missed==3 && c.trust.get("bree")==-4,"missed contract");
        int money=c.coins;
        check(!WorldEconomy.produce(c,p,t)&&c.coins==money,"empty mill charged wages");
    }
    static void soldiers() {
        Realm r=fresh(); Town ford=r.towns.get("ford"),watch=r.towns.get("watch"),ash=r.towns.get("ash");
        int guards=ford.guards+watch.guards+r.towns.get("quay").guards;
        WorldEconomy.signal(r,watch); Trip relief=r.trips.getFirst(); Town origin=r.towns.get(relief.from);
        check(ford.guards+watch.guards+r.towns.get("quay").guards+relief.guards==guards && origin.guards<8,"relief duplication");
        try { WorldEconomy.signal(r,watch); throw new AssertionError("beacon spam"); } catch(IllegalArgumentException expected) {}
        r.hour=relief.end-1; WorldEconomy.advance(r); check(watch.guards>8,"relief missing");
        Citizen c=r.citizen("owner"); Plot p=new Plot(); p.town=watch.id; c.plots.add(p); watch.guards=1;
        WorldEconomy.muster(r,ash,watch,false);
        Trip army=r.trips.stream().filter(t->t.kind==Passage.ARMY).findFirst().orElseThrow(); r.hour=army.end-1;
        WorldEconomy.advance(r);
        check(watch.ruler.equals("mordor")&&watch.culture.equals("gondor") && c.plots.contains(p)&&watch.truceUntil>r.hour,"capture erased property or culture");
    }
    static void growth() {
        Realm r=new Realm(); r.found(true,64,64);
        for(int i=0;i<48;i++) WorldEconomy.advance(r);
        check(r.towns.get("bree").projects==0 && r.towns.get("shire").projects>0,"capital/village growth");
        var legacy=JSON.toJsonTree(r.towns.get("shire")).getAsJsonObject();
        legacy.remove("warehouseY");
        check(JSON.fromJson(legacy,Town.class).warehouseY==Integer.MIN_VALUE,"legacy warehouse");
    }
    static void longRun() {
        Realm r=fresh();
        for(int i=0;i<365*24;i++) {
            WorldEconomy.advance(r);
            for(Town t:r.towns.values()) check(t.treasury>=0 && t.guards>=0 && t.goods.values().stream().noneMatch(n->n<0),"negative economy");
            if(i%257==0) r=JSON.fromJson(JSON.toJson(r),Realm.class);
        }
        check(r.towns.get("shire").projects>0 && r.news.size()<=24 && r.trips.size()<100,"unbounded or stalled simulation");
    }
}
