package ru.middleearth.marches;

import static ru.middleearth.marches.Rings.*;

final class RingsTest {
    static void reject(Runnable action){
        try{action.run();throw new AssertionError("Repeated action accepted");}
        catch(IllegalArgumentException expected){}
    }
    static void run(){
        var gson=new com.google.gson.Gson();
        var r=gson.fromJson("{}",Realm.class);
        r.found(true,64,64);
        int[] spent={0};
        for(var k:Legend.values()){
            var t=r.towns.get(k.town);
            for(String id:new String[]{"first","late"}){
                var c=r.citizen(id);
                var p=c.rings.page(k);
                reject(()->near(k,p,t,t.x+300,t.z,0));
                for(int i=0;i<3;i++){
                    near(k,p,t,k.x(t,i),k.z(t,i),i);
                    search(c,k,i);
                    reject(()->search(c,k,0));
                }
                study(c,k);
                assert !rune(c,k,(k.order.charAt(0)-'0'+1)%3,0);
                for(int i=0;i<3;i++)rune(c,k,k.order.charAt(i)-'0',i);
                assert p.key;
                reject(()->study(c,k));
            }
            reject(()->r.rings.restore(r,"first",k,true,()->{throw new IllegalArgumentException();}));
            assert !r.rings.collection.containsKey(k);
            r.rings.restore(r,"first",k,true,()->spent[0]++);
            reject(()->r.rings.restore(r,"first",k,true,()->spent[0]++));
            reject(()->r.rings.restore(r,"late",k,true,()->spent[0]++));
            r.rings.restore(r,"late",k,false,()->spent[0]++);
            r.rings.oath(r,"first",k,Path.LIGHT);
            r.rings.oath(r,"late",k,Path.DARK);
            assert r.rings.collection.get(k).fate==Path.LIGHT;
        }
        var loaded=gson.fromJson(gson.toJson(r),Realm.class);
        var a=loaded.citizen("first");var b=loaded.citizen("late");
        assert spent[0]==3&&loaded.rings.collection.size()==3;
        assert a.rings.corruption==0&&b.rings.corruption==69;
        assert b.rings.page(Legend.ROAD).key;
        invoke(b,Legend.ROAD,100);
        reject(()->invoke(b,Legend.DEEP,101));
        finish(a);finish(b);
        assert !a.rings.verdict.equals(b.rings.verdict);
        reject(()->finish(b));
        b.coins=19;
        reject(()->loaded.rings.oath(loaded,"late",Legend.ROAD,Path.CLEAN));
        b.coins=20;
        loaded.rings.oath(loaded,"late",Legend.ROAD,Path.CLEAN);
        assert b.coins==0&&b.rings.corruption==39;
        assert loaded.rings.collection.get(Legend.ROAD).fate==Path.LIGHT;
        System.out.println("PASS rings, maps, runes, competing explorers, restoration, oaths, cleansing, endings and reload");
    }
}
