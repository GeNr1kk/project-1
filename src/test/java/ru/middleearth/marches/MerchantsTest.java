package ru.middleearth.marches;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Realm.Good.*;

final class MerchantsTest {
    private static void deny(Runnable r){
        try{r.run();throw new AssertionError();}catch(IllegalArgumentException expected){}
    }
    static void run(){
        var r=EconomyTest.fresh();var t=r.towns.get("shire");
        var c=r.citizen("trader");var g=c.guild;
        int retail=t.retail(TOOLS,c,0);
        g.apply(c,t);
        deny(()->g.enter(c,r.towns.get("ford"),()->{throw new AssertionError();}));
        deny(()->g.enter(c,t,()->{throw new IllegalArgumentException();}));
        assert !g.member;
        g.enter(c,t,()->{});
        assert g.rank()==1&&t.retail(TOOLS,c,0)<retail;
        t.harvest=-3;t.goods.put(GRAIN,8);
        var offer=g.offer(c,t,7);
        int money=c.coins;
        deny(()->g.deliver(c,t,7,offer,()->{throw new IllegalArgumentException();}));
        assert money==c.coins&&t.get(GRAIN)==8;
        g.deliver(c,t,7,offer,()->{});
        deny(()->g.deliver(c,t,7,offer,()->{throw new AssertionError();}));
        var q=g.offer(c,t,7);
        assert q!=null;
        g.deliver(c,t,7,q,()->{});
        assert g.rank()==2&&t.get(GRAIN)==24&&g.offer(c,t,7)==null;
        t.goods.put(GRAIN,0);assert g.offer(c,t,7)==null&&g.offer(c,t,24)!=null;
        c.trust.put(t.id,-1);assert g.offer(c,t,24)==null&&t.retail(TOOLS,c,0)==retail;
        c.trust.put(t.id,6);
        g.deliver(c,t,24,g.offer(c,t,24),()->{});
        assert g.rank()==3;
        g.leave(c);assert t.retail(TOOLS,c,0)==retail&&g.offer(c,t,24)==null;
        System.out.println("PASS merchant trial, ranks, trust, stock, stale requests, cap, price and resignation");
    }
}
