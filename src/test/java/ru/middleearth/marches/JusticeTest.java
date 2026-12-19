package ru.middleearth.marches;

import com.google.gson.Gson;
import java.util.*;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Justice.*;
import static ru.middleearth.marches.EconomyTest.check;

final class JusticeTest {
    static void refused(Runnable r){
        try{r.run();throw new AssertionError("unexpected permission");}
        catch(IllegalArgumentException expected){}
    }
    static void run(){
        var json=new Gson();
        var r=json.fromJson("{\"schema\":1,\"citizens\":{\"old\":{\"coins\":100}}}",Realm.class);
        check(r.justice.rooms.isEmpty()&&r.citizen("old").law.total()==0,"old ledger defaults");
        var c=r.citizen("old");var t=json.fromJson("{}",Town.class);t.id="bree";t.ruler="gondor";t.name="Бри";
        var room=new Room();room.owner="landlord";room.tier=2;room.door=120;room.town=t.id;
        r.justice.attach(room,120,121);r.justice.attach(room,182,183);
        check(r.justice.at(121)==room&&r.justice.at(183)==room,"linked parts");
        refused(()->r.justice.attach(new Room(),250,120));
        check(r.justice.at(250)==null,"atomic registration");
        var lot=new Plot();
        for(var role:Domain.Role.values()){
            lot.grants.put("old",role);
            for(var use:Domain.Use.values())check(room.allowed("old",use,lot,false,0)==Domain.permits(lot,"old",use),"role "+role);
        }
        lot.grants.clear();
        check(!room.allowed("old",Domain.Use.DOOR,lot,false,0)&&room.allowed("old",Domain.Use.DOOR,lot,true,0),"revocation and key");
        check(!room.allowed("old",Domain.Use.STORAGE,lot,true,0),"key cannot open private vault");
        refused(()->room.turn(c,"old",0,0,20,0));
        var token=room.token;room.rotate();check(!token.equals(room.token),"old key revoked");
        r.justice.release(room);check(r.justice.at(121)==null&&r.justice.at(183)==null,"unregistered pair");
        var replacement=new Room();replacement.town=t.id;replacement.door=120;replacement.tier=1;
        r.justice.attach(replacement,120,121);
        check(replacement.id!=room.id&&!replacement.token.equals(token)&&r.justice.at(120)==replacement,"replacement has fresh identity");
        var inn=new Room();inn.tier=3;inn.town=t.id;inn.door=12;r.justice.attach(inn,12,13);
        inn.lease(c,"old",t,100);
        check(inn.allowed("old",Domain.Use.BED,null,false,24099)&&!inn.allowed("old",Domain.Use.DOOR,null,false,24100),"lease expiry");
        var rival=new Citizen();
        int balance=t.treasury;
        refused(()->inn.lease(rival,"other",t,100));
        check(rival.coins==100&&balance==t.treasury,"same tick booking never charges second guest");
        var gson=new Gson();
        var overnight=gson.fromJson(gson.toJson(inn),Room.class);
        overnight.lease(rival,"other",t,24100);
        check(rival.coins==84&&!overnight.rent.containsKey("old")&&overnight.rent.size()==1,"offline expiry after reload");
        t.treasury=balance;
        check(c.law.total()==0&&c.coins==84,"rent is legal");
        buyKit(c,t);var first=inn.turn(c,"old",200,inn.target(),1,0);
        check(!first.result().passed()&&c.law.picks==7&&first.bonus()==6,"natural 1, precision");
        refused(()->inn.turn(c,"old",201,0,20,1));
        var other=new Citizen();other.law.picks=2;
        refused(()->inn.turn(other,"other",201,0,20,0));
        check(other.law.picks==2,"stale turn no wear");
        var second=inn.turn(other,"other",202,(inn.target()+6)%12,20,1);
        check(second.access(801)&&!second.access(802)&&other.law.picks==0,"critical and expiry");
        var restored=json.fromJson(json.toJson(r),Realm.class);
        check(restored.justice.at(13).attempts.get("old").equals(first)&&restored.justice.at(12).attempts.get("other").equals(second),"independent paid turns");
        check(restored.citizen("old").law.picks==7,"saved wear");
        var refreshed=restored.justice.at(13);
        long stale=refreshed.sequence;
        refreshed.rotate();
        refused(()->refreshed.turn(restored.citizen("old"),"old",900,0,20,stale));
        check(refreshed.attempts.isEmpty()&&restored.citizen("old").law.picks==7,"new lock invalidates old turns");
        var broke=new Citizen();broke.coins=0;broke.law.fines.put(t.id,44);
        refused(()->pay(broke,t));refused(()->buyKit(broke,t));
        check(broke.law.debt(t.id)==44&&broke.law.picks==0,"no funds");
        refused(()->inn.turn(broke,"broke",999,0,20,inn.sequence));
        check(!inn.attempts.containsKey("broke"),"no free attempts");
        Justice.record(c,t,Offence.THEFT,"test",List.of(),0);
        check(c.law.total()==0&&c.standing.isEmpty(),"no witness");
        Justice.record(c,t,Offence.THEFT,"test",List.of("a","b"),1);
        check(c.law.debt(t.id)==18&&c.standing.get("gondor")==-3&&c.trust.get(t.id)==-3,"one charge per offence");
        c.law.fines.put("dale",32);
        int treasury=t.treasury;pay(c,t);
        check(c.coins==60&&t.treasury==treasury+18&&c.law.total()==32,"local fine, no double debit");
        refused(()->pay(c,t));
        Justice.record(c,t,Offence.POCKET,"test",List.of("b"),2);
        surrender(c,t,1,2,3);check(c.law.seconds==28,"sentence duration");
        for(int i=0;i<27;i++)check(!serve(c.law),"early release");
        var backed=json.fromJson(json.toJson(c),Citizen.class);
        check(serve(backed.law)&&!serve(backed.law)&&backed.law.total()==32,"offline time and release");
        for(int i=0;i<50;i++)Justice.record(c,t,Offence.ENTRY,"test",List.of(),i);
        check(c.law.events.size()==32,"bounded journal");
        System.out.println("PASS justice, room ACL, lease, opposed turns, stale clicks, evidence, fines, custody and reload");
    }
}
