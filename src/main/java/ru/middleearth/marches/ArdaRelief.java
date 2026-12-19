package ru.middleearth.marches;

import java.util.*;

/** Local projection of the Westlands. Map coordinates are hundreds of blocks, south is +Z.
 * The hand-set drainage network and ridges are independent of world seed. */
final class ArdaRelief {
    static final int SEA=68,BASE=33;
    static final int[] COAST={
        -310,-235,-177,-210,-161,-193,-166,-176,-154,-157,-147,-149,-155,-141,-132,-135,
        -142,-126,-170,-130,-181,-118,-168,-99,-158,-101,-153,-90,-132,-86,
        -148,-83,-155,-72,-146,-57,-131,-47,-121,-50,-114,-44,-95,-42,
        -86,-34,-91,-22,-82,-13,-64,-3,-67,5,-52,10,-44,6,-40,17,-32,13,
        -30,22,-22,25,-22,16,-15,14,-14,24,-5,27,-6,19,2,17,10,27,
        8,40,2,48,5,57,16,60,6,64,-1,80,-6,108,-21,132,-23,180,-40,260,
        310,260,310,-250,-310,-250};
    record Line(double x,double z,double dx,double dz,double len2,double width,double power){
        double distance(double a,double b){
            double t=Math.clamp(((a-x)*dx+(b-z)*dz)/len2,0,1);
            return Math.hypot(a-x-t*dx,b-z-t*dz);
        }
    }
    private static final List<Line> lines=new ArrayList<>();
    private static void line(int width,int power,int... coords){
        for(int i=2;i<coords.length;i+=2){
            double dx=100*(coords[i]-coords[i-2]),dz=100*(coords[i+1]-coords[i-1]);
            lines.add(new Line(coords[i-2]*100,coords[i-1]*100,dx,dz,dx*dx+dz*dz,width,power));
        }
    }
    private static void river(int width,int... coords){line(width,-1,coords);}
    static {
        // Blue Mountains, Mountains of Angmar, Misty Mountains, Grey Mountains, Iron Hills.
        line(470,104,-136,-131,-142,-113,-136,-94,-130,-86);
        line(420,91,-130,-83,-134,-68,-126,-58);
        line(510,125,-94,-156,-73,-145,-65,-136,-58,-130);
        line(620,165,-58,-143,-61,-119,-57,-102,-55,-89,-49,-72,-47,-59,-49,-42,-45,-33);
        line(440,97,-46,-57,-37,-53,-33,-56);
        line(550,132,-56,-142,-35,-149,-18,-146,5,-152,23,-143,39,-145);
        line(350,74,41,-128,53,-132,66,-126);
        // White Mountains with the gap of Rohan to the northwest, and the spur of Mindolluin.
        line(650,146,-66,-6,-56,-16,-43,-20,-31,-17,-19,-11,-10,-9,-5,-4,-3,0);
        line(360,87,-52,-13,-39,-7,-38,0,-29,6);
        // Mordor: northern and western walls, southern turn and spurs.
        line(420,124,11,-21,25,-23,48,-24,64,-19,81,-22);
        line(440,138,10,-19,8,-11,10,1,15,13,25,24,54,24,64,18);
        line(280,82,14,-15,19,-11,32,-10);
        line(270,70,17,4,27,1,41,4);
        line(390,82,76,-75,93,-68,115,-68);
        line(580,88,18,56,38,49,72,54,104,68);
        // Anduin: springs, the Carrock, Lórien, Emyn Muil and delta.
        river(16,-52,-129,-41,-119,-36,-108,-34,-96,-38,-84,-31,-69,-27,-54,-17,-40,-5,-32,-4,-21,2,-10,0,-4,0,4,-5,12,-7,24,-9,32);
        river(9,-30,-144,-32,-130,-41,-119);
        river(9,-52,-111,-36,-108);
        river(10,-48,-76,-38,-84);
        river(9,-49,-69,-31,-69);
        river(10,-46,-49,-27,-54);
        river(11,-44,-34,-32,-25,-18,-26,-5,-32);
        river(8,-34,-17,-32,-25);
        river(7,0,7,-2,14,-1,22);river(7,-5,12,-12,22,-14,29);
        // Eriador: Lhûn, Baranduin, Gwathló, Bruinen, Mitheithel, Glanduin, Isen.
        river(13,-139,-118,-131,-104,-132,-86,-150,-84);
        river(12,-106,-112,-102,-94,-106,-82,-108,-70,-118,-55,-126,-43);
        river(14,-72,-75,-84,-63,-91,-51,-108,-42,-117,-34);
        river(10,-60,-98,-67,-89,-72,-75);
        river(9,-65,-123,-75,-107,-78,-89,-72,-75);
        river(8,-50,-67,-65,-62,-84,-63);
        river(11,-46,-35,-48,-26,-62,-24,-75,-29,-86,-29,-99,-25);
        // Gondor and Harad: Morthond, Ringló, Gilrain, Poros and Harnen.
        river(10,-35,-12,-33,-4,-30,6,-24,10,-22,21);
        river(8,-27,-11,-24,-2,-24,10);
        river(8,-15,-7,-17,4,-16,19);
        river(9,17,15,8,12,-5,12);
        river(11,26,25,15,31,6,36,0,37);
        // Running River, Forest River, Carnen and Celduin flowing to Rhûn.
        river(12,8,-115,9,-110,14,-96,28,-83,47,-76,61,-63,83,-57);
        river(9,-17,-125,-11,-115,9,-110);
        river(10,54,-130,45,-112,40,-94,28,-83);
        river(7,30,-7,33,1,45,11);river(8,60,22,50,17,45,11);
    }
    static List<Line> network(){return List.copyOf(lines);}
    static boolean inside(double x,double z){
        boolean land=false;
        for(int i=0,j=COAST.length-2;i<COAST.length;j=i,i+=2){
            double a=100*COAST[i+1],b=100*COAST[j+1];
            if((a>z)!=(b>z)&&x<100*COAST[i]+100*(COAST[j]-COAST[i])*(z-a)/(b-a))land=!land;
        }
        return land;
    }
    private static double smooth(double t){t=Math.clamp(t,0,1);return t*t*(3-2*t);}
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
    private static double lake(double x,double z,int cx,int cz,int w,int h){
        return (Math.hypot((x-cx)/w,(z-cz)/h)-1)*Math.min(w,h);
    }
    private static final int[][] LAKES={
        {8400,-5700,1190,805},{4560,1150,960,473},{900,-11000,121,354},
        {-10600,-11200,342,215},{-440,-3100,122,273},{-2570,-5180,290,124},
        {-14800,-15500,1400,1480},{-15900,-16100,960,910}
    };
    final GondorPlan plan;
    final List<Line> nearby=new ArrayList<>();
    final List<int[]> lakes=new ArrayList<>();
    final List<Line> edges=new ArrayList<>();
    final boolean coast;
    final boolean inland;
    ArdaRelief(GondorPlan plan,int x,int z){
        this.plan=plan;
        for(var l:lines)if(l.distance(x,z)<l.width+650)nearby.add(l);
        for(var a:LAKES)if(lake(x,z,a[0],a[1],a[2],a[3])<480)lakes.add(a);
        boolean edge=false;
        for(int i=0,j=COAST.length-2;i<COAST.length;j=i,i+=2){
            double x0=100*COAST[i],z0=100*COAST[i+1],dx=100*COAST[j]-x0,dz=100*COAST[j+1]-z0;
            var side=new Line(x0,z0,dx,dz,dx*dx+dz*dz,0,0);
            if(side.distance(x,z)<670){edges.add(side);edge=true;}
        }
        coast=edge;inland=inside(x,z);
    }
    private double noise(double x,double z,int span){
        int a=(int)Math.floor(x/span),b=(int)Math.floor(z/span);
        double u=smooth(x/span-a),v=smooth(z/span-b);
        return mix(mix(plan.noise(a,b,2001),plan.noise(a+1,b,2001),u),
            mix(plan.noise(a,b+1,2001),plan.noise(a+1,b+1,2001),u),v)/1000-1;
    }
    int height(int x,int z){return height(x,z,false);}
    int height(int x,int z,boolean detailed){
        int local=Math.max(Math.abs(x),Math.abs(z));
        if(local<190)return plan.height(x,z);
        double relief=noise(x,z,222),detail=noise(x+333,z,39),grain=noise(x,z,11);
        double warp=smooth((local-360)/540.0);
        double a=x+relief*28+detail*4+warp*noise(x+1050,z,730)*97;
        double b=z+noise(x-1143,z,187)*27+noise(x,z+321,44)*4+warp*noise(x,z-254,670)*94;
        double coastalX=a+77*noise(x,z,337)+grain*6,coastalZ=b+92*noise(x+150,z,412)+detail*10;
        double shore=inland?600:-600;
        if(coast){
            double distance=600;
            for(var l:edges)distance=Math.min(distance,l.distance(coastalX,coastalZ));
            shore=inside(coastalX,coastalZ)?distance:-distance;
        }
        for(var l:lakes)shore=Math.min(shore,lake(a,b,l[0],l[1],l[2],l[3]));
        double river=999,peak=0;
        for(var l:nearby){
            if(l.power<0){
                double fade=smooth((local-190)/175.0);
                double rx=mix(x-plan.river(z),a,fade);
                river=Math.min(river,l.distance(rx,b)-mix(10,l.width,fade));
            }else{
                double d=l.distance(a+detail*27+relief*68,b+relief*64);
                if(detailed){
                    double flank=smooth(1-d/(l.width+295));
                    double spur=1-Math.abs(noise(x+relief*66,z,119));
                    double ravine=Math.abs(noise(x,z+detail*19,63));
                    peak=Math.max(peak,l.power*flank*(.34+.53*spur+.24*ravine+.18*noise(x,z,244)));
                }else peak=Math.max(peak,l.power*Math.pow(Math.max(0,1-d/l.width),1.55));
            }
        }
        // Lonely Mountain, Mount Doom and the separate peaks above the volcanic plain.
        double cone=Math.hypot(x-700+detail*17,z+11900+relief*12);
        peak=Math.max(peak,184*Math.pow(Math.max(0,1-cone/680),1.32));
        double fire=Math.hypot(x-2250,z+600);
        double volcano=Math.max(0,157*(1-fire/490)-Math.max(0,74-fire*1.8));
        peak=Math.max(peak,volcano);
        // Outlying foothills roughen the edges without closing the passes.
        if(peak>0)peak*=1+.19*noise(x-800,z,164);
        // High Pass, Redhorn, Gap of Rohan and the approach to the Black Gate.
        for(int[] pass:PASSES){
            double d=Math.hypot((x-pass[0])*.45,z-pass[1]);
            peak*=.18+.82*smooth(d/pass[2]);
        }
        double ground=83+13*noise(x-2100,z,790)+7*relief+detail*2+grain;
        double crags=.91+.18*noise(x,z,95)+.13*detail+.05*grain;
        double h=Math.max(73,ground)+peak*crags;
        double water=Math.min(shore,river);
        if(water<0)h=SEA-1-Math.max(5*smooth(-river/10),smooth(-shore/350)*(27+5*relief));
        else h=SEA+mix(Math.min(4,water*.5),h-SEA,smooth(water/82));
        if(detailed&&water>5){
            double shoulder=1-Math.abs(noise(x,z,37));
            h+=smooth(water/55)*smooth(peak/100)*(14*shoulder+6*noise(x,z,15)+2*grain);
        }
        if(detailed&&river<0&&shore>0)h-=smooth(-river/8)*(2+2*detail);
        if(local<365)h=mix(plan.height(x,z),h,smooth((local-190)/175.0));
        return Math.clamp((int)Math.round(h),BASE,310);
    }
    private static final int[][] PASSES={{-5500,-8900,110},{-4900,-7200,92},{-4500,-2700,360},{1050,-2000,112}};
    static boolean ash(int x,int z){return Math.hypot(x-2250,z+600)<504;}
    static boolean desert(int x,int z){
        return z>4220+420*Math.sin(x*.002)+350*Math.cos(x*.005+z*.001)
            &&z<10400+870*Math.sin(x*.0016)+260*Math.sin(x*.005)
            &&x>660+720*Math.cos(z*.0011)+140*Math.sin(z*.006);
    }
    static boolean ice(int x,int z){
        return z< -15400+625*Math.cos(x*.00092)+182*Math.sin(x*.004)+68*Math.cos(x*.013);
    }
}
