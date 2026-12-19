package ru.middleearth.marches;

/** Sample the drainage network in map space. The search follows the seeded meanders. */
final class ReliefTest {
    static void run(){
        int sections=0,joins=0;
        for(long seed:new long[]{817933L,0L,-561187L}){
            var plan=new GondorPlan(seed);
            for(int[] p:new int[][]{{700,-11900,160},{2330,-600,120},{-5700,-10200,118},{-3100,-1700,115}}){
                int y=new ArdaRelief(plan,p[0],p[1]).height(p[0],p[1]);
                if(y<p[2])throw new AssertionError("summit "+p[0]+" "+y);
            }
            for(int[] p:new int[][]{{-21000,-3000},{8400,-5700},{4560,1150},{900,-11000},{-10600,-11200},{-14400,-15500}}){
                if(new ArdaRelief(plan,p[0],p[1]).height(p[0],p[1])>=68)throw new AssertionError("dry lake");
            }
            for(var l:ArdaRelief.network()){
                if(l.power()>=0)continue;
                int steps=(int)Math.ceil(Math.sqrt(l.len2())/155);
                for(int i=0;i<=steps;i++){
                    int x=(int)(l.x()+l.dx()*i/steps),z=(int)(l.z()+l.dz()*i/steps);
                    var area=new ArdaRelief(plan,x,z);
                    boolean found=false;
                    for(int off=-155;off<=155&&!found;off+=5)
                        found=area.height(x+off,z)<68||area.height(x,z+off)<68;
                    // At bends and springs the channel can miss both central transects.
                    if(!found)for(int a=-144;a<=144&&!found;a+=8)
                        for(int b=-144;b<=144;b+=8)if(area.height(x+a,z+b)<68){found=true;break;}
                    boolean wideWet=false;
                    for(int off=-155;off<=155&&!wideWet;off+=5)
                        wideWet=area.height(x+off,z,true)<68||area.height(x,z+off,true)<68;
                    if(!wideWet)for(int a=-144;a<=144&&!wideWet;a+=8)
                        for(int b=-144;b<=144;b+=8)if(area.height(x+a,z+b,true)<68){wideWet=true;break;}
                    if(!found||!wideWet)throw new AssertionError("dry course "+seed+" "+x+" "+z);
                    sections++;
                }
            }
            for(int x=-19200;x<14800;x+=128){
                int z=plan.noise(x,39,30000)-18000;
                var a=new ArdaRelief(plan,x-16,z&~15);
                var b=new ArdaRelief(plan,x,z&~15);
                if(a.height(x,z)!=b.height(x,z)||a.height(x,z,true)!=b.height(x,z,true))throw new AssertionError("chunk seam "+x);
                joins++;
            }
        }
        System.out.println("PASS Arda water sections="+sections+" seams="+joins+" seeds=3");
    }
    public static void main(String[] args){run();}
}
