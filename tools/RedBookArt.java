import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Random;
import javax.imageio.ImageIO;

/** Original 1280 x 720 spread, rendered at 2x for high DPI. java tools/RedBookArt.java */
public class RedBookArt {
    static final Random rand=new Random(1200);
    static final BufferedImage sheet=new BufferedImage(2560,1440,BufferedImage.TYPE_INT_RGB);
    static final Graphics2D g=sheet.createGraphics();
    static void ink(int color){g.setColor(new Color(color,true));}
    static void stroke(double w){g.setStroke(new BasicStroke((float)w,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));}
    static void line(double x,double y,double a,double b){g.draw(new Line2D.Double(x,y,a,b));}
    static void diamond(int x,int y,int r){
        g.fillPolygon(new int[]{x-r,x,x+r,x},new int[]{y,y-2*r,y,y+2*r},4);
    }
    static void star(int x,int y,int r){
        var m=g.getTransform();g.translate(x,y);
        for(int i=0;i<8;i++){
            g.fillPolygon(new int[]{-2,0,2},new int[]{0,i%2==0?r:r*2/3,0},3);
            g.rotate(Math.PI/4);
        }
        g.setTransform(m);
    }
    static void ornament(int x,int y){
        var m=g.getTransform();g.translate(x,y);
        ink(0xff966e49);stroke(1.2);
        g.drawArc(-10,-10,56,56,0,-270);g.drawArc(2,2,18,18,0,310);
        for(int i=0;i<2;i++){
            g.draw(new CubicCurve2D.Float(0,36,36,80,-20,87,0,125));
            g.draw(new CubicCurve2D.Float(0,49,15,59,6,68,3,69));
            for(int k=0;k<8;k++){
                int a=86+k*11;
                g.fillPolygon(new int[]{0,3,7,5},new int[]{a,a-9,a-13,a-5},4);
            }
            diamond(0,185,3);g.transform(new AffineTransform(0,1,1,0,0,0));
        }
        star(25,25,15);g.setTransform(m);
    }
    static void landscape(){
        var clip=g.getClip();
        g.clip(new RoundRectangle2D.Double(709,148,438,90,80,80));
        var rng=new Random(42);
        g.setPaint(new RadialGradientPaint(918,194,212,new float[]{0,.32f,.78f,1},
            new Color[]{new Color(0xa55c46),new Color(0x4f3035),new Color(0x24212b),new Color(0x1c1d22)}));
        g.fillRect(700,140,460,100);
        ink(0xb4f8d29b);
        for(int i=0;i<88;i++)star(720+rng.nextInt(420),150+rng.nextInt(65),rng.nextInt(2)+1);
        ink(0xffffd292);g.fillOval(884,157,66,66);
        ink(0xff391e24);g.fillOval(885,155,61,61);
        stroke(.65);ink(0xb9dda469);
        for(int k=0;k<96;k++){
            double a=k*Math.PI/48,r=35+rng.nextInt(11);
            line(917+34*Math.sin(a),190+34*Math.cos(a),917+r*Math.sin(a),190+r*Math.cos(a));
        }
        for(int k=0;k<3;k++){
            double drift=0;
            for(int x=700;x<=1150;x++){
                drift=drift*.91+rng.nextGaussian()*1.4;
                int y=(int)(201+11*k+drift+9*Math.sin(x*.046+k)-.00042*(x-918)*(x-918));
                ink(new int[]{0xff422f39,0xff231d28,0xff100f17}[k]);line(x,y,x,240);
                if(k==2&&rng.nextInt(4)==0){
                    int h=6+rng.nextInt(30);
                    for(int a=0;a<h;a++)line(x-a*.15,y-h+a+2,x+a*.15,y-h+a);
                }
            }
        }
        ink(0xff100f17);stroke(1);
        for(int i=0;i<7;i++){
            int x=955+i*11,y=new int[]{199,183,190,168,183,178,198}[i];
            g.fillRect(x,y,10,231-y);
            g.fillPolygon(new int[]{x-2,x+5,x+12},new int[]{y,y-16,y},3);
            line(x+5,y-14,x+5,y-24);
            ink(0xffd59260);line(x,y,x,y+24);
            for(int n=0;n<3;n++)if(rng.nextBoolean())line(x+5,y+4+n*7,x+5,y+6+n*7);
            ink(0xff100f17);
        }
        for(int i=0;i<9;i++){
            int x=840+rng.nextInt(92),y=162+rng.nextInt(33);
            g.drawArc(x-7,y,7,6,0,150);g.drawArc(x,y,7,6,30,150);
        }
        g.setClip(clip);
    }
    public static void main(String[] args)throws Exception{
        g.scale(2,2);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new RadialGradientPaint(640,310,740,new float[]{0,.83f,1},new Color[]{new Color(0x27242a),new Color(0x0f1015),new Color(0x050609)}));
        g.fillRect(0,0,1280,720);
        for(int x=-800;x<1300;x+=26){
            ink(0x0d634846);line(x,0,x+720,720);line(x,720,x+720,0);
        }
        for(int i=28;i>=0;i--){ink(0x15000000);g.fillRoundRect(43-i,50-i/3,1194+2*i,630+i,30,30);}
        for(int side=0;side<2;side++){
            var transform=g.getTransform();
            if(side==1){g.translate(1280,0);g.scale(-1,1);}
            g.setPaint(new GradientPaint(45,38,new Color(0x481722),620,695,new Color(0x150b10)));
            g.fillRoundRect(42,45,602,631,30,30);
            for(int n:new int[]{2,6,15,19}){
                ink(n==6?0xff160f15:0xff846043);stroke(n==6?4:1);
                g.drawRoundRect(42+n,45+n,601-2*n,631-2*n,25,25);
            }
            ink(0xffb29062);
            for(int y=91;y<644;y+=32){star(52,y,7);}
            for(int n=15;n>=0;n--){
                ink(n==0?0xffffeac1:rand.nextBoolean()?0xff332727:0xff614b39);
                var page=new Path2D.Double();
                page.moveTo(640,90+n);page.curveTo(510,47+n,230,80+n,89-n,70+n);
                page.lineTo(89-n,637+n);page.curveTo(340,656+n,460,613+n,640,658+n);
                page.closePath();
                if(n==0){
                    g.setPaint(new LinearGradientPaint(85,0,642,0,new float[]{0,.08f,.44f,.82f,.95f,1},
                        new Color[]{new Color(0x120f12),new Color(0x202027),new Color(0x27282e),new Color(0x212126),new Color(0x16151b),new Color(0x070709)}));
                }
                g.fill(page);
            }
            for(int n=0;n<1700;n++){
                int x=95+rand.nextInt(526),y=84+rand.nextInt(545),a=rand.nextInt(17);
                ink(rand.nextBoolean()?0x0378361a:0x02ffffcd);g.fillOval(x-a,y-a,2*a,2*a);
            }
            ink(0x99927452);stroke(.9);
            for(int n:new int[]{0,4})g.drawRect(109+n,92+n,493-2*n,532-2*n);
            ornament(109,92);g.translate(0,716);g.scale(1,-1);ornament(109,92);
            g.setTransform(transform);
        }
        landscape();
        ink(0xff500d18);
        g.fillPolygon(new int[]{616,631,631,623,615},new int[]{89,90,695,681,695},5);
        ink(0xffa17850);stroke(.8);line(619,95,619,681);line(628,96,628,681);
        for(int i=108;i<668;i+=27)star(623,i,5);
        for(int i=0;i<sheet.getWidth();i++)for(int k=0;k<sheet.getHeight();k++){
            int rgb=sheet.getRGB(i,k);
            int n=(int)(rand.nextGaussian()*3.4);
            sheet.setRGB(i,k,new Color(Math.clamp((rgb>>16&255)+n,0,255),Math.clamp((rgb>>8&255)+n,0,255),Math.clamp((rgb&255)+n,0,255)).getRGB());
        }
        ImageIO.write(sheet,"png",new File("src/main/resources/assets/marches/textures/gui/red_book.png"));
    }
}
