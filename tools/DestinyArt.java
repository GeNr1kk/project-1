import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** Run with java tools/DestinyArt.java from the project root. Original procedural UI textures. */
class DestinyArt {
    static final Random rnd=new Random(817933);
    static final double[] field=rnd.doubles(65536).toArray();
    static final Path dir=Path.of("src/main/resources/assets/marches/textures/gui/destiny");
    static BufferedImage img;
    static Graphics2D g;
    static void canvas(int w,int h){
        img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        g=img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
    }
    static void save(String name)throws Exception{
        g.dispose();
        ImageIO.write(img,"png",dir.resolve(name+".png").toFile());
        Files.writeString(dir.resolve(name+".png.mcmeta"),"{\"texture\":{\"blur\":true,\"clamp\":true}}\n");
    }
    static double noise(double x,double y){
        int a=(int)floor(x),b=(int)floor(y);
        x-=a;y-=b;x=x*x*(3-2*x);y=y*y*(3-2*y);
        int n=a+256*b;
        return (1-y)*((1-x)*field[n&65535]+x*field[n+1&65535])
            +y*((1-x)*field[n+256&65535]+x*field[n+257&65535]);
    }
    static double fbm(double u,double v){
        double f=0;
        for(double a=.5;a>.002;a*=.54){
            f+=a*noise(u,v);
            double x=u;u=1.64*u-1.28*v;v=1.28*x+1.64*v;
        }
        return f;
    }
    static void glow(float x,float y,float r,int color){
        g.setPaint(new RadialGradientPaint(x,y,r,new float[]{0,.42f,1},new Color[]{
            new Color(color,true),new Color((color&0xffffff)|((color>>>26)<<24),true),new Color(color&0xffffff,true)}));
        g.fill(new Ellipse2D.Float(x-r,y-r,r*2,r*2));
    }
    static void star(double x,double y,double r,int color){
        g.setColor(new Color(color,true));
        Path2D p=new Path2D.Double();p.moveTo(x,y-r);
        for(int i=1;i<8;i++){
            double d=(i%2==0?1:.21)*r;
            p.lineTo(x+sin(i*PI/4)*d*.8,y-cos(i*PI/4)*d);
        }
        p.closePath();g.fill(p);
    }
    static void sky()throws Exception{
        int w=1920,h=1080;
        canvas(w,h);
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            double u=x/300.,v=y/300.,a=noise(u,v),b=noise(v+13,u+5);
            double cloud=fbm(u+a,v+b);

            double f=1-.75*pow(abs(y/540.-1),3),grain=rnd.nextDouble()*3;
            double fog=pow(max(0,cloud-.30),1.7)*f;
            double edge=pow(abs(x/960.-1),2);
            double light=5+grain+fog*(117+184*edge)+42*edge*exp(-pow((v-2.55)*1.9,2));
            int r=(int)(light*.90+1),green=(int)(light*.98+1),blue=(int)(light*1.06+2);
            img.setRGB(x,y,0xff000000|r<<16|green<<8|blue);
        }
        for(int i=0;i<1300;i++){
            int x=rnd.nextInt(w),y=rnd.nextInt(h);
            double k=pow(rnd.nextDouble(),9);
            if(k>.68)glow(x,y,6+(float)k*6,0x40848079);
            g.setColor(new Color(196,189,182,(int)(35+110*k)));
            g.fill(new Ellipse2D.Double(x,y,.7+2*k,.7+2*k));
            if(k>.95)star(x+1,y+1,5+4*rnd.nextDouble(),0x9dd8cbb5);
        }
        // Receding mountain ridges, with a higher silhouette on either side.
        for(int i=0;i<4;i++)for(int x=0;x<w;x++){
            double edge=pow(abs(x/960.-1),3);
            int y=(int)(992+60*i-(125+280*edge)*fbm(x/148.,6.7*i+1)-292*edge);
            g.setColor(new Color(4+6*(3-i),5+7*(3-i),6+8*(3-i),181+24*i));
            g.drawLine(x,y,x,h);
            if(i>=2&&rnd.nextDouble()<.24){
                int n=(int)((7+70*edge)*(.3+rnd.nextDouble()));
                for(int j=0;j<n;j++){
                    int d=(int)(j*.19*(.6+rnd.nextDouble()));
                    g.drawLine(x-d,y-n+j,x+d,y-n+j);
                }
            }
        }
        save("firmament");
    }
    static void ring(int r,float width,int color){
        g.setStroke(new BasicStroke(width));g.setColor(new Color(color,true));g.drawOval(-r,-r,2*r,2*r);
    }
    static void shoot(double x,double y,double angle,double size,int depth){
        double ex=x+size*cos(angle),ey=y+size*sin(angle);
        g.setStroke(new BasicStroke((float)(size*.105),1,1));
        g.setColor(new Color(0xd0c7b4));g.draw(new QuadCurve2D.Double(x,y,x+.49*size*cos(angle+.25),y+.49*size*sin(angle+.25),ex,ey));
        if(depth==0){star(ex,ey,4.8,0xffe3dcd0);return;}
        shoot(ex,ey,angle-.49,size*.71,depth-1);
        shoot(ex,ey,angle+.51,size*.72,depth-1);
    }
    static void heart()throws Exception{
        canvas(640,640);g.translate(320,320);
        glow(0,0,320,0xdd7d6647);
        g.setColor(new Color(0x0b0909));g.fillOval(-201,-201,402,402);
        glow(0,0,199,0xec3e342c);
        ring(199,5,0xff96724d);ring(192,2,0xffdac3a2);ring(172,2,0xff927553);
        for(int i=0;i<120;i++){
            g.rotate(PI/60);g.setColor(new Color(0xbda37a));g.drawLine(0,179,0,i%5==0?190:183);
            if(i%20==0)star(0,199,35,0xffe5ccb0);
        }
        for(int i=-3;i<=3;i++)star(145*sin(i*.38),-145*cos(i*.38),i==0?17:10,0xffe6d7c1);
        for(int i=-1;i<=1;i++)shoot(0,31,-PI/2+i*.87,51,4);
        for(int i=-3;i<=3;i++){
            g.setStroke(new BasicStroke(6,1,1));
            g.draw(new CubicCurve2D.Double(0,23,3*i,102,i*17,80,i*31,132-abs(i)*7));
        }
        save("tree");
    }
    public static void main(String[] args)throws Exception{
        Files.createDirectories(dir);sky();heart();
    }
}
