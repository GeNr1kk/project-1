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
        ink(0xff874c29);stroke(1.2);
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
        ink(0x76813424);g.fillOval(901,155,50,50);
        stroke(.6);
        for(int k=0;k<50;k++){
            double a=k*Math.PI/25;
            line(926+29*Math.sin(a),180+29*Math.cos(a),926+48*Math.sin(a),180+48*Math.cos(a));
        }
        for(int layer=0;layer<3;layer++){
            int color=new int[]{0x80574028,0xc062492d,0xef503622}[layer];
            double noise=0;
            for(int x=700;x<=1150;x++){
                noise=noise*.95+rand.nextGaussian()*1.35;
                int y=(int)(181+layer*18+Math.sin(x*.042+layer)*11+Math.sin(x*.087)*5+noise+13*Math.cos((x-920)*.015));
                ink(0xffe0bd86);line(x,y,x,239);
                ink(color);line(x,y,x+2,y+1);
                for(int a=y+2;a<238;a+=rand.nextInt(5)+2)line(x,a,x-3,a+3);
                if(layer==2&&rand.nextInt(5)==0){
                    int h=rand.nextInt(21)+6;
                    for(int a=0;a<h;a+=2)line(x-a*.17,y-h+a+2,x+a*.17,y-h+a);
                }
            }
        }
        ink(0xff48321f);stroke(1);
        for(int i=0;i<5;i++){
            int x=978+i*13,y=new int[]{186,177,163,182,191}[i];
            g.fillRect(x,y,11,222-y);
            g.fillPolygon(new int[]{x-3,x+5,x+14},new int[]{y,y-16,y},3);
            line(x+5,y-14,x+5,y-22);line(x+5,y-22,x+14,y-20);
            ink(0xffe0bd86);line(x+2,y,x+2,207);line(x+6,y+6,x+6,y+10);
            ink(0xff48321f);
        }
        for(int i=0;i<8;i++){
            int x=800+rand.nextInt(88),y=155+rand.nextInt(21);
            line(x-4,y,x,y+2);line(x,y+2,x+3,y-1);
        }
        g.setClip(clip);
    }
    public static void main(String[] args)throws Exception{
        g.scale(2,2);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new RadialGradientPaint(640,310,740,new float[]{0,.83f,1},new Color[]{new Color(0x593120),new Color(0x251312),new Color(0x100c0d)}));
        g.fillRect(0,0,1280,720);
        for(int x=-800;x<1300;x+=26){
            ink(0x18634846);line(x,0,x+720,720);line(x,720,x+720,0);
        }
        for(int i=28;i>=0;i--){ink(0x15000000);g.fillRoundRect(43-i,50-i/3,1194+2*i,630+i,30,30);}
        for(int side=0;side<2;side++){
            var transform=g.getTransform();
            if(side==1){g.translate(1280,0);g.scale(-1,1);}
            g.setPaint(new GradientPaint(45,38,new Color(0x922e29),620,695,new Color(0x400e16)));
            g.fillRoundRect(42,45,602,631,30,30);
            for(int n:new int[]{2,6,15,19}){
                ink(n==6?0xff39141a:0xffc49153);stroke(n==6?4:1);
                g.drawRoundRect(42+n,45+n,601-2*n,631-2*n,25,25);
            }
            ink(0xffd9a855);
            for(int y=91;y<644;y+=32){star(52,y,7);}
            for(int n=15;n>=0;n--){
                ink(n==0?0xffffeac1:rand.nextBoolean()?0xff896238:0xffc59f65);
                var page=new Path2D.Double();
                page.moveTo(640,90+n);page.curveTo(510,47+n,230,80+n,89-n,70+n);
                page.lineTo(89-n,637+n);page.curveTo(340,656+n,460,613+n,640,658+n);
                page.closePath();
                if(n==0){
                    g.setPaint(new LinearGradientPaint(85,0,642,0,new float[]{0,.08f,.44f,.82f,.95f,1},
                        new Color[]{new Color(0xc38b51),new Color(0xe1be85),new Color(0xf1d7a1),new Color(0xe7c992),new Color(0xcda36e),new Color(0x6b432a)}));
                }
                g.fill(page);
            }
            for(int n=0;n<1700;n++){
                int x=95+rand.nextInt(526),y=84+rand.nextInt(545),a=rand.nextInt(17);
                ink(rand.nextBoolean()?0x0378361a:0x06ffffcd);g.fillOval(x-a,y-a,2*a,2*a);
            }
            ink(0x915a2d1a);stroke(.9);
            for(int n:new int[]{0,4})g.drawRect(109+n,92+n,493-2*n,532-2*n);
            ornament(109,92);g.translate(0,716);g.scale(1,-1);ornament(109,92);
            g.setTransform(transform);
        }
        landscape();
        ink(0xff67151d);
        g.fillPolygon(new int[]{616,631,631,623,615},new int[]{89,90,695,681,695},5);
        ink(0xffcb9a4d);stroke(.8);line(619,95,619,681);line(628,96,628,681);
        for(int i=108;i<668;i+=27)star(623,i,5);
        for(int i=0;i<sheet.getWidth();i++)for(int k=0;k<sheet.getHeight();k++){
            int rgb=sheet.getRGB(i,k);
            int n=(int)(rand.nextGaussian()*3.4);
            sheet.setRGB(i,k,new Color(Math.clamp((rgb>>16&255)+n,0,255),Math.clamp((rgb>>8&255)+n,0,255),Math.clamp((rgb&255)+n,0,255)).getRGB());
        }
        ImageIO.write(sheet,"png",new File("src/main/resources/assets/marches/textures/gui/red_book.png"));
    }
}
