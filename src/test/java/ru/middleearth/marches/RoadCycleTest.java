package ru.middleearth.marches;
import static ru.middleearth.marches.RoadCycle.*;
import java.util.*;
final class RoadCycleTest {
    static void run(){
        assert area(-1,0)!=area(0,0);
        assert area(511,0)==area(0,0);
        var skies=new HashSet<Sky>();
        for(int i=0;i<10;i++){
            long time=6000L*i;
            skies.add(sky("forodwaith",60,time));
            skies.add(sky("bree",70,time));
            skies.add(sky("harad",72,time));
            assert sky("shire",70,time)!=Sky.BLIZZARD;
        }
        assert skies.size()==5;
        var s=new Stop(1,Kind.CART,6000,24000,false);
        assert s.open(5999)&&!s.open(6000);
        assert !s.finish(4).open(4)&&s.finish(4).next()==24000;
        var g=new com.google.gson.Gson();
        Realm realm=new Realm();
        realm.encounters.put(-1L,s.finish(8));
        assert g.fromJson(g.toJson(realm),Realm.class).encounters.get(-1L).equals(s.finish(8));
        System.out.println("PASS regional skies, event districts, expiry and shared completion on reload");
    }
}
