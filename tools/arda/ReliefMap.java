package ru.middleearth.marches;
import java.awt.*;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.io.File;

/** Sample only the production height function, without starting Minecraft. */
public class ReliefMap {
    static final int X=-20000,Z=-20000,S=25,W=1600,H=1600;
    static final GondorPlan plan=new GondorPlan(817933);
    static final BufferedImage map=new BufferedImage(W,H,BufferedImage.TYPE_INT_RGB);
    static final Graphics2D g=map.createGraphics();
    static void label(String name,int x,int z,int size){
        x=(x-X)/S;z=(z-Z)/S;
        g.setFont(new Font("Serif",Font.BOLD,size));
        x-=g.getFontMetrics().stringWidth(name)/2;
        g.setColor(new Color(0x1e2525));
        for(int a=-2;a<=2;a++)for(int b=-2;b<=2;b++)g.drawString(name,x+a,z+b);
        g.setColor(new Color(0xfff2cf));g.drawString(name,x,z);
    }
    static int shade(int c,double k){
        return (int)Math.min(255,(c>>16)*k)<<16|(int)Math.min(255,((c>>8)&255)*k)<<8|(int)Math.min(255,(c&255)*k);
    }
    public static void main(String[] args)throws Exception{
        int[] prev=new int[W];int last=0;
        for(int j=0;j<H;j++){
            int z=Z+j*S;
            for(int i=0;i<W;i++){
                int x=X+i*S;
                var region=new ArdaRelief(plan,x,z);
                int y=region.height(x,z,true),h=y;
                if(y>=68&&y<79)h=Math.min(y,Math.min(region.height(x+9,z+9,true),region.height(x-9,z-9,true)));
                int color=h<68?(ArdaRelief.ice(x,z)?0xa4c7ca:h<53?0x13344e:h<62?0x175574:0x419ab2):
                    ArdaRelief.ash(x,z)?0x532e25:y>166?0xf6f2de:y>132?0xb4a699:y>111?0x987a5e:
                    y>101?0x867750:ArdaRelief.ice(x,z)?0xcbd8da:ArdaRelief.desert(x,z)?0xc8a464:
                    y<=70?0xd2bb85:y<84?0x779159:0x647c4e;
                map.setRGB(i,j,shade(color,i==0||j==0?1:Math.clamp(1+(2*y-prev[i]-last)*.018,.48,1.32)));
                last=prev[i]=y;
            }
        }
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        label("АРДА   /   0.20.1", -16000,-18600,26);
        label("Форохель",-14900,-15400,18);label("Линдон",-14950,-10300,18);
        label("Шир",-11100,-9000,22);label("Эриадор",-8920,-10910,25);
        label("Туманные горы",-5580,-9550,18);label("Серые горы",-1610,-14700,19);
        label("Эребор",700,-11900,19);label("Лихолесье",-1200,-10100,20);
        label("Железные холмы",5560,-13120,17);
        label("Андуин",-2900,-5810,17);label("Рохан",-2600,-2900,23);
        label("Рун",8660,-5600,19);label("Гондор",-2050,430,24);
        label("Мордор",3250,-650,22);label("Нурнен",4500,1300,16);
        label("Белые горы",-4410,-1550,16);label("Белегаэр",-12200,2000,30);
        label("Харад",4310,7770,30);
        label("40 000 × 40 000 блоков     ·     25 блоков на пиксель     ·     сид 817933", -9100,19000,17);
        g.dispose();ImageIO.write(map,"png",new File(args[0]));
    }
}