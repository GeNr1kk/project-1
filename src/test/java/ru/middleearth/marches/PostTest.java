package ru.middleearth.marches;

import com.google.gson.Gson;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.EconomyTest.check;
import static ru.middleearth.marches.Post.*;

final class PostTest {
    static void reject(Runnable action){
        try{action.run();}catch(IllegalArgumentException ok){return;}
        throw new AssertionError("Expected a refused operation");
    }
    static void run(){
        Gson gson=new Gson();
        var r=EconomyTest.fresh();
        var a=r.citizen("a");var b=r.citizen("b");
        a.coins=200;b.coins=0;
        a.post.address="Alma";b.post.address="Brand";
        check(gson.fromJson("{}",Citizen.class).post.inbox.isEmpty(),"old hero");
        check(lookup(r,"BRAND").equals("b"),"case-insensitive address");
        var transfer=new Draft("b","Brand",Kind.SILVER,"50","",50);
        var parcel=new Draft("b","Brand",Kind.PARCEL,"Вещи","data",0);
        var note=send(r,"a",new Draft("b","Brand",Kind.LETTER,"До встречи в Бри!","",0),()->{});
        reject(()->receive(r,"a",note,()->{}));
        reject(()->send(r,"a",parcel,()->{throw new IllegalArgumentException();}));
        int[] items={1};
        send(r,"a",parcel,()->items[0]--);send(r,"a",transfer,()->{});
        check(a.coins==150&&items[0]==0&&b.post.inbox.size()==3,"reservations");
        var copy=gson.fromJson(gson.toJson(r),Realm.class);
        var receiver=copy.citizen("b");var inbox=receiver.post.inbox;
        var box=inbox.get(1);
        reject(()->receive(copy,"b",box,()->{throw new IllegalArgumentException();}));
        check(inbox.size()==3,"inventory full");
        receive(copy,"b",box,()->items[0]++);
        reject(()->receive(copy,"b",box,()->items[0]++));
        var cash=inbox.getLast();receive(copy,"b",cash,()->{});
        reject(()->receive(copy,"b",cash,()->{}));
        receive(copy,"b",inbox.getFirst(),()->{});
        check(receiver.post.letters.getFirst().endsWith("До встречи в Бри!")&&inbox.isEmpty(),"letter");
        check(receiver.coins==50&&items[0]==1&&copy.citizen("a").post.receipts.size()==6,"receipts");
        var from=r.towns.get("ford");var to=r.towns.get("shire");
        to.meeting=new Place(to.x,70,to.z);
        check(quote(a,from,to)==null,"unknown route");
        for(int i=0;i<15;i++){
            var c=r.citizen("group"+i);c.coins=200;c.discovered.add(from.id);c.discovered.add(to.id);
            var offer=quote(c,from,to);
            depart(c,from,to,offer,500);
            reject(()->depart(c,from,to,offer,500));
            var ticket=c.post.ride;
            finish(c,ticket,i%2==0);
            reject(()->finish(c,ticket,false));
            check(c.coins==200-(i%2==0?offer.price():0),"individual fares");
        }
        System.out.println("PASS post migration, offline receipt, item and silver exactly once, route discovery and 15 independent fares");
    }
}
