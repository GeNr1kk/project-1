package ru.middleearth.marches;

import com.google.gson.Gson;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Realm.Good.*;
import static ru.middleearth.marches.RedBook.*;
import static ru.middleearth.marches.RedBook.Stage.*;

final class RedBookTest {
    static final Gson JSON=new Gson();
    static Realm reload(Realm r){return JSON.fromJson(JSON.toJson(r),Realm.class);}
    static void deny(Runnable fn){
        try{fn.run();throw new AssertionError("Unexpected success");}
        catch(IllegalArgumentException expected){}
    }
    static void run(){
        var legacy=JSON.fromJson("{\"citizens\":{\"old\":{\"firstTown\":\"ford\",\"firstPaid\":true}}}",Realm.class);
        assert legacy.book!=null&&legacy.citizen("old").pages!=null&&legacy.citizen("old").firstPaid;
        var r=EconomyTest.fresh();
        var b=r.book;
        var t=r.towns.get("ford");
        var x=r.citizen("a");var y=r.citizen("b");
        var j=b.begin(r,"a","A",t,100,new Site(10,80,12),new Site(32,80,12));
        deny(()->b.join(r,"b","B",t,j.id,101));
        b.invite(x,"a",y);
        deny(()->b.join(r,"b","B",r.towns.get("shire"),j.id,102));
        b.join(r,"b","B",t,j.id,103);
        b.invite(x,"a",r.citizen("observer"));b.join(r,"observer","C",t,j.id,104);
        var helper=r.citizen("helper");
        b.invite(x,"a",helper);b.join(r,"helper","D",t,j.id,105);
        deny(()->b.assist(r,j,"helper",106,10,12,12));
        b.assist(r,j,"helper",106,10,80,12);
        deny(()->b.assist(r,j,"helper",106,10,80,12));
        assert j.stage==TRAIL&&j.helped.contains("helper");
        deny(()->b.inspect(r,j,"a",TRAIL,106,0,0,0,false));
        b.inspect(r,j,"a",TRAIL,110,10,80,12,false);
        deny(()->b.inspect(r,j,"a",TRAIL,111,10,80,12,false));
        for(boolean mercy:new boolean[]{false,true})finish(reload(r),mercy);
        var late=reload(r);
        assert !late.book.expire(late,100+DAY-1);
        assert late.book.expire(late,100+DAY);
        int trust=late.citizen("a").trust.get(t.id);
        assert trust<0&&!late.book.expire(late,100+DAY+1);
        assert late.book.of(late.citizen("b")).stage==FAILED;
        late.book.begin(late,"a","A",late.towns.get("ford"),100+DAY+1,j.trail,j.wreck);
        assert late.book.of(late.citizen("a")).stage==TRAIL;
        assert late.book.of(late.citizen("b")).stage==FAILED;
        for(var g:SUPPLIES){
            t.goods.put(g,9);
            var o=b.offer(t,g,115);
            assert o.count()==3;
            b.accept(x,t,o,115);
            int before=x.coins;
            deny(()->b.supply(x,t,o,116,()->{throw new IllegalArgumentException();}));
            assert x.coins==before&&x.pages.order!=null;
            t.add(g,3);assert b.offer(t,g,117)==null;
            deny(()->b.supply(x,t,o,118,()->{throw new AssertionError();}));
            t.add(g,-3);b.supply(x,t,o,119,()->{});
            assert x.coins==before+o.pay()&&t.get(g)==RESERVE;
            t.add(g,-3);
            assert b.offer(t,g,119+DAY-1)==null;
            assert reload(r).book.offer(t,g,119+DAY).equals(o);
        }
        int guards=t.guards;
        b.contribute(r,t,"a",0,2,()->{});
        deny(()->b.contribute(r,t,"a",0,11,()->{throw new AssertionError();}));
        b.contribute(r,t,"b",0,10,()->{});
        b.contribute(r,t,"b",1,16,()->{});
        b.contribute(r,t,"b",2,8,()->{});
        assert t.guards==guards+2;
        b.settle(x,t,"a");deny(()->b.settle(x,t,"a"));deny(()->b.settle(y,t,"observer"));
        for(Task task:Task.values()){
            var p=x.pages;
            assert !p.event(x,task);
            p.start(x,task);deny(()->p.collect(x,task));
            deny(()->p.start(x,task));
            for(Task other:Task.values())if(task!=other)assert !p.event(x,other);
            assert p.tasks.get(task)==0;
            for(int n=0;n<task.goal;n++)assert p.event(x,task);
            assert !p.event(x,task);
            p.collect(x,task);deny(()->p.collect(x,task));
        }
        System.out.println("PASS Red Book migration, offline leader, both endings, expiry, 8 supplies, public works, 4 events and replay");
    }
    static void finish(Realm r,boolean mercy){
        var b=r.book;
        var x=r.citizen("a");var y=r.citizen("b");
        var t=r.towns.get("ford");
        int bread=t.get(BREAD),guards=t.guards;
        var j=b.of(y);
        assert j==b.of(x)&&j.stage==WRECK;
        deny(()->b.inspect(r,j,"b",WRECK,115,32,80,12,true));
        if(mercy){
            y.history.dates.put(Chronicle.Deed.TRAIL,1);y.history.dates.put(Chronicle.Deed.ATLAS,1);
            y.history.equip(Chronicle.Title.EXPLORER);
        }
        b.inspect(r,j,"b",WRECK,116,32,80,12,mercy);
        b.inspect(r,j,"b",CHOICE,117,32,80,12,mercy);
        deny(()->b.conclude(r,j,"b",r.towns.get("shire"),118));
        b.conclude(r,j,"b",t,119);deny(()->b.conclude(r,j,"b",t,120));
        assert mercy?t.guards==guards+1:t.get(BREAD)==bread+16;
        int before=y.coins;
        b.claim(y,"b",t);deny(()->b.claim(y,"b",t));
        assert y.coins==before+(mercy?70:95);
        var saved=reload(r);
        var a=saved.citizen("a");
        saved.book.claim(a,"a",saved.towns.get("ford"));
        deny(()->saved.book.claim(a,"a",t));
        deny(()->saved.book.claim(saved.citizen("observer"),"observer",t));
        saved.book.claim(saved.citizen("helper"),"helper",saved.towns.get("ford"));
        assert saved.citizen("helper").coins==a.coins;
        assert a.coins==y.coins&&!saved.book.expire(saved,DAY*2);
    }
}
