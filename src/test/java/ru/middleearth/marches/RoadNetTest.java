package ru.middleearth.marches;

import ru.middleearth.marches.routes.RoadNet;

import java.util.*;
import static ru.middleearth.marches.routes.RoadNet.*;

final class RoadNetTest {
    static void run(){
        P a=new P(-100,0), b=new P(100,0), c=new P(0,100), d=new P(1000,100);
        Edge main=new Edge(a,b);
        var net=new RoadNet(List.of(main,new Edge(new P(0,-10),c),new Edge(d,new P(1100,100))),
            Map.of("a",a,"b",b,"c",c,"d",d,"x",new P(80,20)));
        assert net.between("a","c").distance()==200;
        assert net.between("b","x").distance()==40;
        assert net.between("d","a").transfers()==1;
        assert net.between("a","d").distance()==net.between("d","a").distance();
        P p=new P(-70,0);
        var signs=net.directions(p,net.nearest(p));
        assert signs.size()==2;
        assert net.towards(p,net.nearest(p),"c").distance()==170;
        assert net.towards(p,net.nearest(p),"c").next().equals(new P(0,0));
        assert net.towards(p,net.nearest(p),"missing")==null;
        assert signs.getFirst().distance()==30;
        assert signs.getLast().distance()==170;
        assert net.between("a","unknown")==null;
        assert net.position("a","c",0.5).equals(new P(0,0));
        assert net.position("a","c",0.75).equals(new P(0,50));
        assert net.position("a","c",1).equals(c);
        System.out.println("PASS road junctions, market links, gaps, distances and caravan turns");
    }
}
