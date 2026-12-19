package ru.middleearth.marches;

import java.util.*;

final class ForestPlanTest {
    static void run(){
        int count=0;
        for(long seed:new long[]{817933L,0L,-192837L}){
            var plan=new GondorPlan(seed);
            for(var grove:ForestPlan.Grove.values()){
                var heights=new HashSet<Integer>();
                var offsets=new HashSet<Integer>();
                for(int x=-128;x<128;x++)for(int z=-128;z<128;z++){
                    var t=ForestPlan.at(plan,x,z,grove);
                    if(t==null)continue;
                    count++;
                    heights.add(t.height());offsets.add((x&7)*8+(z&7));
                    if(!t.equals(ForestPlan.at(plan,x,z,grove)))throw new AssertionError("seed");
                    if(t.radius()+3>ForestPlan.REACH)throw new AssertionError("crown reach");
                    for(int a=-4;a<=4;a++)for(int b=-4;b<=4;b++){
                        int d=a*a+b*b;
                        if(d>0&&d<=16&&ForestPlan.at(plan,x+a,z+b,grove)!=null)
                            throw new AssertionError("crowded trunks");
                    }
                }
                if(heights.size()<3||offsets.size()<8)throw new AssertionError("uniform grove "+grove);
            }
        }
        System.out.println("PASS ForestPlan 3 seeds, 6 groves, "+count+" trees");
    }
}
