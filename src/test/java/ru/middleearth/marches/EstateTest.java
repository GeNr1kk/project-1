package ru.middleearth.marches;

import com.google.gson.Gson;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Stewardship.Project.*;
import static ru.middleearth.marches.EconomyTest.*;

final class EstateTest {
    static final Gson JSON=new Gson();
    static Realm village(){
        Realm r=fresh();
        var t=new Town("estate","Границы","gondor",680,450,false);
        t.external=true;t.goods.clear();t.guards=2;
        r.towns.put(t.id,t);
        var c=r.citizen("founder");c.founded=t.id;c.coins=300;
        for(int i=0;i<8;i++){
            var a=new Resident("local"+i,"Житель "+i,"local",i);
            a.councilAdult=true;t.visitors.add(a);
        }
        for(var trade:new Trade[]{Trade.FORGE,Trade.SHOP}){
            Plot lot=new Plot();lot.town=t.id;lot.trade=trade;lot.blueprint=trade;
            lot.add(trade.input,48);
            c.plots.add(lot);
        }
        return r;
    }
    static void siteProgress(){
        var r=village();var c=r.citizen("founder");var t=Domain.seat(r,c);var e=t.estate;
        e.appoint(r,c,"local0");e.start(r,c,FIELDS);
        var s=new Stewardship.Site(710,60,450,3);
        e.sites.put(FIELDS,s);e.attended=true;
        check(e.reserved(715,455,0)&&!e.reserved(721,460,0),"site protection");
        r.hour=24;Domain.levy(r);
        check(e.remaining==3,"no builder, no progress");
        s.phase=1;
        for(int i=2;i<=3;i++){r.hour=i*24;Domain.levy(r);}
        check(e.remaining==2,"never credit a stage twice");
        s.phase=2;r.hour=96;Domain.levy(r);
        s.phase=3;r.hour=120;Domain.levy(r);
        check(e.built.contains(FIELDS)&&e.history.getFirst().harvest()==0,"no visit no crop");
        s.worked=6;s.lastYield=3;e.inspected=6;e.inspector="local0";
        r.hour=144;Domain.levy(r);
        var result=e.history.getFirst();
        check(result.harvest()==3&&result.wages()==1&&result.bread()==2,"inspection and field delivery");
        s.worked=7;r.hour=168;Domain.levy(r);
        check(e.history.getFirst().harvest()==0,"stale inspection");
        e.inspected=8;r.hour=192;Domain.levy(r);
        check(e.history.getFirst().wages()==0,"stale harvest");
        var restored=JSON.fromJson(JSON.toJson(e),Stewardship.class);
        check(restored.sites.get(FIELDS).phase==3&&!restored.attended,"site persistence");
        System.out.println("PASS estate stages, attendance, wages and persistence");
    }
    static void provisions(){
        var r=village();var c=r.citizen("founder");var t=Domain.seat(r,c);var e=t.estate;
        e.built.add(FIELDS);e.built.add(GRANARY);e.built.add(WATCH);
        e.mouths=8;t.councilPolicy=3;t.publicGrain=6;t.treasury=163;t.civicGuard=2;
        Domain.budget(t);
        check(t.treasury==163&&t.civicGuard==2,"hold supplies and payroll before third guard");
        t.treasury=164;t.publicGrain=3;Domain.budget(t);
        check(t.treasury==164&&t.civicGuard==2,"food buffer for one day of grain");
        t.publicGrain=6;Domain.budget(t);
        check(t.treasury==104&&t.civicGuard==3,"can afford a third guard");
        t.councilPolicy=0;t.tax=0;
        e.attended=true;
        var store=new Stewardship.Site(695,65,452,0);store.phase=2;
        e.sites.put(GRANARY,store);
        r.hour=24;Domain.levy(r);
        check(t.publicGrain==6&&e.history.getFirst().bread()==0,"no baker, no replenishment");
        store.worked=2;r.hour=48;Domain.levy(r);
        check(t.publicGrain==0&&e.history.getFirst().bread()==4&&t.get(Good.BREAD)==2,"second batch uses grain");
        e.mouths=6;r.hour=72;Domain.levy(r);
        check(t.get(Good.BREAD)==1&&e.history.getFirst().served()==1,"one portion for six residents");
        e.mouths=0;r.hour=96;Domain.levy(r);
        check(t.get(Good.BREAD)==1&&e.history.getFirst().need()==0,"vacant town does not consume");
        t.councilPolicy=3;t.treasury=240;
        e.mouths=6;Domain.budget(t);
        check(t.treasury==240&&t.lastCouncilSpend==0,"defer third or later guard while bakery is idle");
        e.mouths=0;t.treasury=80;t.add(Good.BREAD,-1);
        t.publicGrain=9;r.hour=120;Domain.levy(r);
        check(t.treasury==80&&t.get(Good.BREAD)==0,"no provisioning for an empty village");
        e.mouths=8;r.hour=144;Domain.levy(r);Domain.levy(r);
        var ration=e.history.getFirst();
        check(ration.purchases()==20&&ration.bread()==0&&ration.served()==2&&t.treasury==60
            &&t.publicGrain==9&&t.get(Good.BREAD)==0,"buy cooked food once when no baker");
        r.hour=168;Domain.levy(r);
        check(t.treasury==60&&e.history.getFirst().served()==0,"no free meals under reserve");
        System.out.println("PASS garrison reserve, real consumption and bakery recovery");
    }
    // Exercise the daily ledger with missed deliveries and an occasional closed bakery.
    static void interruptedSupply(int initialGuard){
        var r=village();var c=r.citizen("founder");var t=Domain.seat(r,c);var e=t.estate;
        t.treasury=240;t.civicGuard=initialGuard;t.guards=initialGuard;t.councilPolicy=3;
        t.tax=1;c.coins=150;t.publicGrain=9;t.add(Good.BREAD,4);e.mouths=8;
        e.appoint(r,c,"local0");e.shifts=true;e.attended=true;
        for(var job:Stewardship.Project.values()){
            var s=new Stewardship.Site(700+job.ordinal()*12,65,450,0);s.phase=job.days;
            e.sites.put(job,s);e.built.add(job);
        }
        int wheat=9,loaves=4,hungry=0,floor=t.treasury,startMoney=t.treasury+c.coins;
        for(int day=1;day<=84;day++){
            r.hour=day*24;e.inspector=e.steward;e.inspected=day;
            for(var job:Stewardship.Project.values()){
                if(job==FIELDS&&day%7==0||job==GRANARY&&day%11==0)continue;
                var site=e.sites.get(job);site.worked=day;site.lastYield=4;
            }
            Domain.levy(r);
            var bill=e.history.getFirst();
            int grainPurchase=bill.purchases()==30?6:0;
            wheat+=grainPurchase+bill.harvest()-3*(bill.bread()/2);
            loaves+=bill.bread()+(bill.purchases()==20?2:0)-bill.served();
            startMoney-=bill.purchases()+bill.wages()+bill.shifts();
            check(wheat==t.publicGrain&&loaves==t.get(Good.BREAD),"accounted provisions");
            check(startMoney==t.treasury+c.coins&&c.coins>=10,"conservation of silver");
            check(day%7!=0||bill.harvest()==0,"no phantom harvest");
            check(day%11!=0||bill.bread()==0,"no work in closed bakery");
            floor=Math.min(t.treasury,floor);
            if(bill.served()<bill.need())hungry++;
        }
        check(hungry==0&&floor>=Domain.RESERVE&&t.civicGuard<=6,"buffer against closures");
        System.out.println("PASS interrupted supply 84d, guards="+initialGuard+" to "+t.civicGuard+
            " hungry="+hungry+" minimum="+floor+" end="+t.treasury+" stock="+wheat+"/"+loaves);
    }
    static void run(){
        siteProgress();provisions();interruptedSupply(1);interruptedSupply(4);
        var r=village();var c=r.citizen("founder");var t=Domain.seat(r,c);var e=t.estate;
        check(JSON.fromJson("{}",Town.class).estate.history.isEmpty(),"old towns");
        denied(()->e.appoint(r,r.citizen("visitor"),"local0"));
        t.visitors.get(1).job="child";t.visitors.get(2).employer="other";t.visitors.get(3).councilAdult=false;
        for(String key:new String[]{"local1","local2","local3","gone"})denied(()->e.appoint(r,c,key));
        e.appoint(r,c,"local0");
        denied(()->e.start(r,c,GRANARY));denied(()->e.start(r,c,HALL));
        e.start(r,c,FIELDS);denied(()->e.start(r,c,WATCH));
        r.hour=24;Domain.levy(r);Domain.levy(r);
        check(e.remaining==2&&t.treasury==512,"project charged once");
        var saved=JSON.fromJson(JSON.toJson(r),Realm.class);
        var b=saved.towns.get(t.id).estate;
        check(b.remaining==2&&b.project==FIELDS&&b.steward.equals("local0"),"project and office reload");
        r.hour=48;Domain.levy(r);r.hour=72;Domain.levy(r);
        check(e.built.contains(FIELDS)&&e.history.getFirst().harvest()==3&&e.history.getFirst().wages()==1,"first harvest");
        denied(()->e.start(r,c,FIELDS));
        e.built.add(HALL);e.shifts=true;e.sell=true;t.tax=0;
        t.treasury=60;
        r.hour+=24;Domain.levy(r);
        check(t.treasury==60&&e.history.getFirst().shifts()==0,"reserve blocks paid work");
        t.treasury=600;
        int coins=c.coins+t.treasury;
        r.hour+=24;Domain.levy(r);
        var day=e.history.getFirst();
        check(day.shifts()==2&&day.sales()>0&&day.wages()==1&&c.coins+t.treasury==coins-3,"two workshops and pay");
        check(t.get(Good.TOOLS)==2&&c.plots.getFirst().get(Good.ORE)==46,"sold fresh goods only");
        int cash=c.coins;
        c.coins=10;check(e.work(t,c)==0&&c.coins==10,"automatic shift protects wallet");c.coins=cash;
        for(var lot:c.plots){lot.add(lot.trade.output,4);t.add(lot.trade.output,16);}
        check(e.work(t,c)==0&&c.coins==cash,"unsold batches stop production");
        for(var lot:c.plots)lot.add(lot.trade.output,-4);
        c.plots.getFirst().worker="smith";c.plots.getLast().manager=true;
        r.hour+=24;Domain.levy(r);check(e.history.getFirst().shifts()==0,"no duplicate shifts");
        t.visitors.removeFirst();r.hour+=24;Domain.levy(r);
        check(e.steward.isEmpty()&&!e.shifts&&!e.sell&&e.history.getFirst().wages()==0,"vacancy");
        e.appoint(r,c,"local4");e.shifts=true;e.sell=true;e.appoint(r,c,"local5");
        check(!e.shifts&&!e.sell,"no inherited mandates");
        t.fixedCity=true;denied(()->e.appoint(r,c,"local4"));
        t.fixedCity=false;t.publicGrain=57;denied(()->Domain.govern(r,c,"grain",0));
        t.publicGrain=0;
        System.out.println("PASS estate access, project, service, succession, reserves, accounts");
        for(int mode=0;mode<6;mode++)cycle(mode);
    }
    static void cycle(int mode){
        var r=village();var t=r.towns.get("estate");var c=r.citizen("founder");
        var e=t.estate;
        if(mode!=0){
            e.appoint(r,c,"local0");e.shifts=e.sell=true;
            e.start(r,c,FIELDS);
        }
        if(mode==2||mode==5){t.treasury=60;c.coins=0;}
        if(mode==3||mode==4){t.publicGrain=6;t.estate.importFood=true;}
        int floor=t.treasury,daysHungry=0,totalShifts=0,totalWages=0;
        for(int day=1;day<=84;day++){
            if(mode==1){
                if(day==4)e.start(r,c,GRANARY);
                if(day==6)e.start(r,c,WATCH);
                if(day==10)e.start(r,c,HALL);
            }
            if(mode==5&&day==7){
                c.coins=100;
                Domain.govern(r,c,"fund",0);
                check(t.treasury==70&&c.coins==90,"voluntary relief");
            }
            if(day==15)t.councilPolicy=mode==0?0:3;
            if((mode==3||mode==4)&&day==21)t.visitors.removeFirst();
            if(mode==4&&day==22)e.appoint(r,c,"local1");
            for(int i=0;i<24;i++)WorldEconomy.advance(r);
            var log=e.history.getFirst();
            if(log.served()<log.need())daysHungry++;
            totalShifts+=log.shifts();totalWages+=log.wages();
            floor=Math.min(floor,t.treasury);
            check(c.coins>=0&&floor>=60&&t.publicGrain>=0&&t.publicGrain<=e.capacity(),"solvency day "+day);
            check(t.civicGuard<=e.guardLimit()&&e.history.size()==Math.min(day,28),"caps day "+day);
            if(day==28||day==56){
                r=JSON.fromJson(JSON.toJson(r),Realm.class);
                c=r.citizen("founder");t=Domain.seat(r,c);e=t.estate;
                int before=t.treasury;Domain.levy(r);
                check(before==t.treasury&&e.history.getFirst().date()==day,"idempotent government");
            }
        }
        if(mode==1)check(e.built.size()==4&&totalShifts>0&&daysHungry<4,"developed settlement");
        if(mode==5)check(daysHungry==4&&totalWages==78&&c.coins>=10,"recovery with 10 silver");
        if(mode==4)check(daysHungry==0&&e.steward.equals("local1")&&!e.shifts&&!e.sell,"replacement protects food");
        if(mode==3)check(totalWages<=20&&e.steward.isEmpty(),"lost officer");
        System.out.println("PASS 84d mode="+mode+" treasury="+t.treasury+" min="+floor+" wallet="+c.coins+
            " wages="+totalWages+" shifts="+totalShifts+" hungry="+daysHungry+" grain="+t.publicGrain+" guard="+t.civicGuard);
    }
}
