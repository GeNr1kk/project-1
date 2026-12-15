package ru.middleearth.marches;
import java.nio.file.Path;
import javax.imageio.ImageIO;

class VerifyOverview {
    public static void main(String[] args)throws Exception{
        boolean magic=args.length>1&&args[1].equals("--magic");
        String sheet=magic?"magic_small.png":"skills_small.png";
        var atlas=ImageIO.read(Path.of("src/main/resources/assets/marches/textures/gui/destiny/"+sheet).toFile());
        var frame=ImageIO.read(Path.of(args[0]).toFile());
        var icons=SkillIcons.load(magic);
        int passed=0;double worst=0;
        for(int n=0;n<DestinyMap.NODES.length;n++){
            var p=DestinyMap.NODES[n];
            double cx=640+.72*p.x(),cy=360+.72*p.y(),r=.72*.79*p.r();
            int tile=icons.tile(n);
            double best=Double.POSITIVE_INFINITY;
            for(int tint:new int[]{246,242,217,143}){
                double err=0;int count=0;
                for(int x=(int)(cx-r);x<cx+r;x++)for(int y=(int)(cy-r);y<cy+r;y++){
                    double dx=(x+.5-cx)/r,dy=(y+.5-cy)/r;
                    if(Math.hypot(dx,dy)>.90)continue;
                    double u=tile%20*20+9.5+dx*9.5,v=tile/20*20+9.5+dy*9.5;
                    int i=(int)u,j=(int)v;
                    double f=u-i,g=v-j;
                    double top=(atlas.getRGB(i,j)&255)*(1-f)+(atlas.getRGB(i+1,j)&255)*f;
                    double bottom=(atlas.getRGB(i,j+1)&255)*(1-f)+(atlas.getRGB(i+1,j+1)&255)*f;
                    double expected=((1-g)*top+g*bottom)*tint/255.;
                    err+=Math.abs((frame.getRGB(x,y)>>16&255)-expected);count++;
                }
                best=Math.min(best,err/count);
            }
            worst=Math.max(best,worst);
            if(best<=3)passed++;else System.out.println("mismatch "+n+" "+best);
        }
        System.out.println("Overview passed "+passed+" worst "+worst);
        if(passed!=360)throw new AssertionError();
    }
}
