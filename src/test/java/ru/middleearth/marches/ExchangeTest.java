package ru.middleearth.marches;

import com.google.gson.Gson;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.EconomyTest.check;

final class ExchangeTest {
    private static void denied(Runnable action){
        try{action.run();}catch(IllegalArgumentException expected){return;}
        throw new AssertionError("Transaction should have failed");
    }
    static void run(){
        var gson=new Gson();
        var r=EconomyTest.fresh();
        var t=r.towns.get("ford");t.treasury=1000;
        var c=r.citizen("seller");c.coins=200;
        var other=r.citizen("friend");
        check(gson.fromJson("{}",Citizen.class).account.balance==0,"migration");
        Exchange.deposit(c,80,0);Exchange.withdraw(c,20,0);
        denied(()->Exchange.withdraw(c,61,0));
        denied(()->Exchange.wire(c,c,1,0));
        Exchange.wire(c,other,10,0);
        check(c.coins==140&&c.account.balance==50&&other.account.balance==10,"balanced transfer");
        denied(()->Exchange.borrow(c,t,0,()->{throw new IllegalArgumentException();}));
        check(t.treasury==1000&&c.coins==140&&c.account.loan==null,"collateral missing");
        Exchange.borrow(c,t,0,()->{});
        check(t.treasury==940&&c.coins==200,"principal");
        for(int hour:new int[]{0,72,73}){
            Realm copy=gson.fromJson(gson.toJson(r),Realm.class);copy.hour=hour;
            var hero=copy.citizen("seller");
            var loan=hero.account.loan;
            int quote=hour>72?69:63;
            int[] gems={0};
            if(hour>72)denied(()->Exchange.repay(copy,hero,loan,63,()->gems[0]++));
            denied(()->Exchange.repay(copy,hero,loan,quote,()->{throw new IllegalArgumentException();}));
            check(hero.account.loan!=null&&hero.coins==200,"full inventory");
            Exchange.repay(copy,hero,loan,quote,()->gems[0]++);
            denied(()->Exchange.repay(copy,hero,loan,quote,()->gems[0]++));
            check(gems[0]==1&&hero.coins==200-quote&&copy.towns.get("ford").treasury==940+quote,"loan settlement");
        }
        var goods=new Exchange.Goods(Good.LEATHER,4);
        var lot=r.exchange.post(r,"seller",t,goods,35,()->{});
        denied(()->r.exchange.post(r,"seller",t,goods,35,()->{}));
        denied(()->r.exchange.buy(r,"seller",t,lot));
        Realm offline=gson.fromJson(gson.toJson(r),Realm.class);
        var saved=offline.exchange.lots.get(lot.id());
        int sales=0;
        for(int i=0;i<15;i++){
            String id="buyer"+i;var buyer=offline.citizen(id);buyer.coins=100;
            try{offline.exchange.buy(offline,id,offline.towns.get("ford"),saved);sales++;}
            catch(IllegalArgumentException ex){check(buyer.coins==100&&buyer.account.receipts.isEmpty(),"duplicate charge");}
        }
        check(sales==1&&offline.citizen("seller").account.balance==85,"single offline payout");
        var winner=offline.citizen("buyer0");
        check(winner.coins==65&&winner.account.receipts.equals(java.util.List.of(goods)),"escrow");
        var parcel=winner.account.receipts.getFirst();
        denied(()->Exchange.collect(winner.account,parcel,()->{throw new IllegalArgumentException();}));
        Exchange.collect(winner.account,parcel,()->{});
        denied(()->Exchange.collect(winner.account,parcel,()->{}));
        r.exchange.cancel(r,"seller",lot);
        denied(()->r.exchange.cancel(r,"seller",lot));
        var exp=r.exchange.post(r,"seller",t,goods,35,()->{});
        r.hour=48;denied(()->r.exchange.buy(r,"friend",t,exp));
        r.exchange.expire(r);r.exchange.expire(r);
        check(c.account.receipts.size()==2&&r.exchange.lots.isEmpty(),"cancel and expiry");
        System.out.println("PASS exchange ledger, credit 0/72/73h, escrow reload, 15 attempts, one sale and one payout");
    }
}
