package ru.middleearth.marches;

import java.util.HashSet;

final class GondorTest {
    static void run(){
        var layouts=new HashSet<String>();
        for(long seed=-128;seed<128;seed++){
            var plan=new GondorPlan(seed);
            var copy=new GondorPlan(seed);
            if(!plan.homes.equals(copy.homes)||plan.homes.size()!=GondorPlan.ADDRESSES)
                throw new AssertionError("unstable plan "+seed);
            layouts.add(plan.north+":"+plan.south);
            var lots=new HashSet<Long>();
            for(var h:plan.homes){
                for(int u=-h.w()-1;u<=h.w()+1;u++)for(int v=-h.d()-1;v<=h.d()+1;v++){
                    int x=h.X(u,v),z=h.Z(u,v);
                    if(!lots.add((long)x<<32|(z&0xffffffffL))||plan.height(x,z)!=72
                        ||plan.road(x,z)||plan.field(x,z)||h.across(x,z)!=u||h.along(x,z)!=v)
                        throw new AssertionError("bad lot "+seed+" "+h);
                }
                boolean connected=false;
                for(int v=h.d()+1;v<=13;v++){
                    int x=h.X(0,v),z=h.Z(0,v);
                    if(plan.height(x,z)!=72)throw new AssertionError("slope "+seed);
                    if(plan.road(x,z)){connected=true;break;}
                }
                if(!connected)throw new AssertionError("no street "+seed);
            }
            for(int x=-186;x<=131;x++)for(int z=-3;z<=3;z++)
                if(!plan.bridge(x,z)&&plan.height(x,z)!=72)throw new AssertionError("broken road");
            for(int z=plan.north-24;z<=plan.south+24;z++)
                if(!plan.road(128,z)||plan.height(128,z)!=72)throw new AssertionError("village path");
        }
        if(layouts.size()<100)throw new AssertionError("low variety");
        System.out.println("PASS Gondor 256 seeds, "+layouts.size()+" village layouts, 5376 homes");
    }
}
