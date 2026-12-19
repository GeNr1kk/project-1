package ru.middleearth.marches;

import java.util.*;
import static java.lang.Math.*;

/** A sector per foundation, with each alliance occupying the seam between its two sectors. */
final class DestinyMap {
    record Point(float x,float y,float r) {}
    record Edge(int from,int to) {}
    static final int[] ORDER={0,5,4,2,1,3};
    static final Point[] NODES=new Point[Paths.NODES.size()];
    static final Point[] LABELS=new Point[6];
    static final List<Edge> EDGES=new ArrayList<>();
    static final float STRETCH=2.04f;
    private static Point at(int deg,int radius,float size){
        double a=toRadians(deg);
        return new Point((float)(cos(a)*radius)*STRETCH,(float)(sin(a)*radius),size);
    }
    private static void advanced(int start,int angle,int[] radii,int[] offsets){
        EDGES.add(new Edge(Paths.trail(start).parent(),start));
        for(int i=0;i<radii.length;i++){
            int n=start+i;
            NODES[n]=at(angle+offsets[i],radii[i],i==0?11:i==radii.length-1?13:9);
            for(int parent:Paths.parents(n))EDGES.add(new Edge(start+parent,n));
        }
    }
    private static void branch(int start,int angle,int[] radii,int[] offsets,boolean base){
        for(int i=0;i<9;i++){
            float r=i==0?(base?14:11):i==8?(base?14:12):9;
            NODES[start+i]=at(angle+offsets[i],radii[i],r);
            for(int p:Lore.PARENTS[i])EDGES.add(new Edge(start+p,start+i));
        }
    }
    static {
        for(int i=0;i<6;i++){
            int a=60*i,school=ORDER[i],base=school*9;
            LABELS[school]=at(a,i%3==0?384:367,0);
            branch(base,a,new int[]{62,86,86,110,110,134,134,149,177},
                new int[]{0,-15,15,-16,16,-12,12,0,0},true);
            for(int side=0;side<2;side++){
                int id=Paths.root(school,side);
                branch(id,a+(side==0?-18:18),new int[]{153,176,176,198,198,220,220,239,265},
                    new int[]{0,-4,4,-4,4,-4,4,0,0},false);
                EDGES.add(new Edge(base+3+side,id));
                advanced(Paths.MASTERY+6*(school*2+side),a+(side==0?-18:18),
                    new int[]{292,316,316,340,340,366},new int[]{0,-4,4,-4,4,0});
            }
            advanced(Paths.CROWN+school*9,a,new int[]{205,228,228,252,252,276,276,299,325},
                new int[]{0,-7,7,-7,7,-7,7,0,0});
            int first=Paths.HYBRID+i*3;
            for(int t=0;t<3;t++)NODES[first+t]=at(a+30,96+29*t,t==2?11:9);
            var link=Paths.link(first);
            EDGES.add(new Edge(link.a()*9,first));EDGES.add(new Edge(link.b()*9,first));
            EDGES.add(new Edge(first,first+1));EDGES.add(new Edge(first+1,first+2));
            advanced(Paths.CONCORD+9*i,a+30,new int[]{182,209,209,243,243,273,273,300,332},
                new int[]{0,-3,3,-3,3,-4,4,0,0});
        }
    }
    static final Point[] ROLES=new Point[Careers.roles.size()],SPECS=new Point[Careers.specs.size()];
    static final int[] ANCHORS=new int[ROLES.length],PARENT=new int[SPECS.length];
    static {
        for(int i=0;i<6;i++)for(int k=0;k<3;k++){
            int school=ORDER[i],angle=i*60+(k-1)*18;
            String key=Careers.roots[school][k];
            var r=Careers.roles.stream().filter(v->v.key().equals(key)).findFirst().orElseThrow();
            int id=Careers.roles.indexOf(r);
            ROLES[id]=at(angle,462,24);
            ANCHORS[id]=k==1?Paths.CROWN+school*9+8:Paths.MASTERY+6*(school*2+k/2)+5;
            var options=Careers.specs.stream().filter(s->s.role()==r).toList();
            for(int b=0;b<options.size();b++){
                int n=Careers.specs.indexOf(options.get(b));
                SPECS[n]=at(angle+4*b-2*(options.size()-1),530,13);
                PARENT[n]=id;
            }
        }
    }
    static String title(int n){
        if(n>=Paths.CROWN)return Paths.trail(n).title();
        if(n>=Paths.HYBRID)return Paths.link(n).title();
        if(n<Paths.SPECIAL)return Paths.ALL.get(n/9).title();
        return Paths.SPECIALTIES.get((n-Paths.SPECIAL)/9).title();
    }
}
