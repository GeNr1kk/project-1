package ru.middleearth.marches;

import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Realm.Good.*;

final class CampaignTest {
    static void run(){
        Realm r=new Realm();r.found(false,0,0);
        var a=r.towns.get("ford");var b=r.towns.get("bree");
        var c=r.citizen("owner");c.coins=200;c.account.balance=73;c.guild.member=true;
        var plot=new Plot();plot.town=b.id;plot.grants.put("tenant",Domain.Role.TENANT);c.plots.add(plot);
        var pack=new Plot();pack.add(GRAIN,5);
        int budget=b.treasury;
        var j=WorldEconomy.dispatch(r,a,b,GRAIN,5,Passage.ROAD,"owner",pack,3);
        assert c.coins==200-j.toll&&b.treasury==budget-15;
        Campaign.accept(r,c,b,b.reign);
        var tenancy=new Justice.Room();
        tenancy.id=13;tenancy.town=b.id;tenancy.rent.put("tenant",40000L);
        r.justice.rooms.put(13L,tenancy);
        r.campaign.capture(r,b,"mordor");
        assert r.justice.rooms.get(13L).rent.get("tenant")==40000L;
        assert c.writ==null&&c.guild.offer(c,b,r.hour)==null;
        assert c.account.balance==73&&plot.grants.get("tenant")==Domain.Role.TENANT;
        assert r.campaign.recall(r,j)&&!r.campaign.recall(r,j);
        assert c.account.receipts.size()==1&&c.account.receipts.getFirst().count()==5&&b.treasury==budget;
        b.goods.put(GRAIN,0);
        assert c.guild.offer(c,b,r.hour)==null;
        assert c.guild.offer(c,b,r.hour+24)!=null;
        r.campaign.embassy(r,c,a,b,true);
        assert r.campaign.remaining(r,a.ruler,b.ruler)==72;
        r.hour+=72;r.campaign.tick(r);
        assert r.campaign.remaining(r,a.ruler,b.ruler)==0;
        r.diplomacy.put(r.key(a.ruler,b.ruler),55);
        r.campaign.embassy(r,c,a,b,false);
        assert Campaign.toll(r,a,b,Passage.ROAD)==b.tax;
        Campaign.accept(r,c,a,a.reign);var w=c.writ;
        Campaign.supply(r,c,a,w,()->{});
        try{Campaign.supply(r,c,a,w,()->{});throw new AssertionError();}catch(IllegalArgumentException expected){}
        plot.add(GRAIN,7);
        var trip=WorldEconomy.dispatch(r,b,a,GRAIN,7,Passage.ROAD,"owner",plot,1);
        var gson=new com.google.gson.Gson();
        Realm restored=gson.fromJson(gson.toJson(r),Realm.class);
        restored.campaign.capture(restored,restored.towns.get("ford"),"shire");
        WorldEconomy.advance(restored);WorldEconomy.advance(restored);
        assert restored.citizen("owner").plots.getFirst().get(GRAIN)==7&&restored.trips.isEmpty();
        var world=new Realm();world.found(false,0,0);
        var watch=world.towns.get("watch");var ash=world.towns.get("ash");
        ash.add(BREAD,20);ash.guards=12;
        int before=ash.get(BREAD);
        WorldEconomy.muster(world,ash,watch,false);
        world.campaign.embassy(world,world.citizen("envoy"),watch,ash,true);
        WorldEconomy.advance(world);
        assert ash.guards==12&&ash.get(BREAD)==before&&world.trips.stream().noneMatch(x->x.kind==Passage.ARMY);
        var legacy=new com.google.gson.Gson().fromJson("{}",Realm.class);
        assert legacy.campaign!=null&&legacy.campaign.history.isEmpty();
        System.out.println("PASS council, conquest, alliances, ceasefire, tenant, vault, orders, recalls and plot cargo reload");
    }
}
