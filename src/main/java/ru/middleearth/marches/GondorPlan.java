package ru.middleearth.marches;

import java.util.*;

/** The river and capital are geographic anchors. Rural sites move with the seed. */
final class GondorPlan {
    static final int Y=72,ADDRESSES=21;
    record Home(int x,int z,int dx,int dz,int w,int d,String job,int district){
        int across(int X,int Z){return (X-x)*dz-(Z-z)*dx;}
        int along(int X,int Z){return (X-x)*dx+(Z-z)*dz;}
        int X(int u,int v){return x+u*dz+v*dx;}
        int Z(int u,int v){return z-u*dx+v*dz;}
        boolean near(int X,int Z){return Math.abs(across(X,Z))<=w+1&&Math.abs(along(X,Z))<=d+1;}
    }
    final long seed;
    final List<Home> homes=new ArrayList<>();
    final int north,south;
    GondorPlan(long seed){
        this.seed=seed;
        north=-104-noise(17,4,36);south=100+noise(24,2,40);
        for(int side:new int[]{-1,1}){
            for(int x=-169;x<=-121;x+=16)
                homes.add(new Home(x,side*14,0,-side,5,6,
                    x==-169?"mason":x==-153?"blacksmith":x==-137?"baker":"soldier",0));
            int center=side<0?north:south;
            for(int row=-1;row<=1;row++)for(int bank:new int[]{-1,1})
                homes.add(new Home(128+bank*13,center+row*17,-bank,0,4+noise(row,side,2),5,
                    row==0?"baker":row==bank?"lumberman":"farmer",side<0?1:2));
        }
        homes.add(new Home(-24,-16,0,1,9,8,"bartender",3));
    }
    int noise(int x,int z,int n){
        long a=seed+341873128712L*x+132897987541L*z;
        a=(a^(a>>>30))*0xbf58476d1ce4e5b9L;
        a=(a^(a>>>27))*0x94d049bb133111ebL;
        return Math.floorMod(a^(a>>>31),n);
    }
    int river(int z){return 45+(int)Math.round(10*Math.sin(z*.037)+6*Math.sin(z*.013));}
    boolean bridge(int x,int z){return Math.abs(x-45)<=18&&Math.abs(z)<=4;}
    boolean road(int x,int z){
        return Math.abs(z)<=3&&x>=-186&&x<=131||Math.abs(x-128)<=3&&z>=north-24&&z<=south+24;
    }
    boolean field(int x,int z){
        return x>=154&&x<=170&&(Math.abs(z-north)<=11||Math.abs(z-south)<=11);
    }
    int height(int x,int z){
        int dist=Math.abs(x-river(z));
        if(dist<=9)return 64+dist/3;
        int clear=Math.min(Math.max(Math.abs(z)-6,Math.max(-190-x,x-134)),
                Math.max(Math.abs(x-128)-6,Math.max(north-27-z,z-south-27)));
        clear=Math.min(clear,Math.max(Math.abs(x+145)-48,Math.abs(z)-43));
        clear=Math.min(clear,Math.max(Math.abs(x+24)-17,Math.abs(z+16)-15));
        clear=Math.min(clear,Math.max(Math.max(105-x,x-174),Math.min(Math.abs(z-north),Math.abs(z-south))-28));
        double hills=5*Math.sin((x+noise(0,0,80))*.046)+4*Math.cos(z*.063)+3*Math.sin((x+z)*.092);
        double ridge=Math.max(0,1-Math.abs(x+260+17*Math.sin(z*.025))/72.0);
        int land=Y+(int)Math.round((hills+ridge*(58+12*Math.sin(z*.056)))*Math.clamp(clear/18.0,0,1));
        return dist<16?Math.min(land,67+dist-9):land;
    }
}
