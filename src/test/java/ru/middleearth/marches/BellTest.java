package ru.middleearth.marches;

final class BellTest {
    static void run(){
        var shapes=new java.util.HashSet<java.util.BitSet>();
        for(int i=0;i<30;i++){
            var shape=Resonance.Cast.aim(i,0,0,3,6);
            var bits=new java.util.BitSet();
            for(int x=-12;x<=12;x++)for(int z=-12;z<=12;z++)if(shape.hit(x,z))bits.set((x+12)*25+z+12);
            assert bits.cardinality()>0&&bits.cardinality()<625&&shapes.add(bits):i;
        }
        var team=new Realm();
        for(int n=0;n<10;n++){
            assert team.eligible(n,"legacy");
            for(int i=0;i<4;i++){
                assert team.credit(n,"hero"+i);
                assert !team.credit(n,"hero"+i);
            }
            assert !team.eligible(n,"spectator");
            for(int i=0;i<4;i++)assert team.eligible(n,"hero"+i);
        }
        int[] previous={180,195,210,720,300,265,245,215,320,860};
        for(int n=0;n<10;n++){
            var spec=EncounterBalance.of(n);
            assert spec.health()==4*previous[n];
            assert spec.incoming()>0&&spec.incoming()<=1;
            assert spec.late()==(n==3||n==9);
            assert spec.pursuit(3)<spec.pursuit(1)&&spec.windup()>=5;
            assert spec.silver()>0&&spec.experience()>spec.silver();
            if(spec.late()){
                assert spec.health()/spec.incoming()>=4900;
                assert spec.silver()>500&&spec.damage(4,3)>=22;
            }
            for(int a=0;a<3;a++){
                int strength=Resonance.ARTS.get(3*n+a).strength();
                assert spec.damage(strength,3)>spec.damage(strength,1);
            }
        }
        Realm r=new Realm();
        var v=r.bell;
        assert Bell.LEGENDS.size()==10&&Bell.LEGENDS.stream().map(Bell.Legend::name).distinct().count()==10;
        assert Bell.SITES.size()==10&&Bell.SITES.stream().map(Bell.Site::id).distinct().count()==10;
        assert !v.admissible("changed")&&v.admissible(Bell.SITE.hash());
        v.state=Bell.State.SEALED;
        assert !v.admissible(Bell.SITE.hash());
        var a=r.citizen("a");v.clue(a,0);v.clue(a,1);
        RingsTest.reject(()->v.seal(a,1));
        for(int i=0;i<3;i++)v.seal(a,i);
        assert v.state==Bell.State.AWAKE&&v.finish(r)&&!v.finish(r);
        a.bell.witnessed=true;
        assert v.claim(a)==105;
        RingsTest.reject(()->v.claim(a));
        var g=new com.google.gson.Gson();
        var saved=g.fromJson(g.toJson(r),Realm.class);
        assert saved.bell.state==Bell.State.SILENT&&!saved.bell.admissible(Bell.SITE.hash());
        var late=saved.citizen("late");
        saved.bell.clue(late,0);saved.bell.clue(late,1);
        assert saved.bell.claim(late)==25;
        RingsTest.reject(()->saved.bell.claim(late));
        System.out.println("PASS ten vaults, occupied site, awakening, one death, late reader, persistent reward");
    }
}
