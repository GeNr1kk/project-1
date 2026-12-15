import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.regex.*;
import javax.imageio.ImageIO;
import static java.lang.Math.*;

/** java tools/SkillEngravings.java [optional folder for the 360 separate plates]
 * Art is drawn on a 100-unit square. Each seal is a list of motif@x,y,size,rotation.
 * The order of the keys is checked against the catalog before emitting the atlas.
 */
class SkillEngravings {
    static final int SIZE=100, COLS=20, ROWS=18, SS=3;
    static final Path OUTPUT=Path.of("src/main/resources/assets/marches/textures/gui/destiny");
    static final Map<String,String> drawings=new HashMap<>();
    static final Color INK=new Color(0x0e0d0d), HIGHLIGHT=new Color(0xfff5da);
    static final Pattern TOKEN=Pattern.compile("[A-Z]|-?[0-9]+");
    static int number(Matcher m){
        if(!m.find())throw new IllegalArgumentException("missing coordinate");
        return Integer.parseInt(m.group());
    }
    static Shape trace(String path){
        var m=TOKEN.matcher(path);
        var p=new Path2D.Double(Path2D.WIND_EVEN_ODD);
        char cmd='M';
        while(m.find()){
            String token=m.group();
            boolean control=Character.isLetter(token.charAt(0));
            if(control)cmd=token.charAt(0);
            if(cmd=='Z'){p.closePath();cmd='M';continue;}
            int x=control?number(m):Integer.parseInt(token),y=number(m);
            switch(cmd){
                case 'M' -> {p.moveTo(x,y);cmd='L';}
                case 'L' -> p.lineTo(x,y);
                case 'Q' -> p.quadTo(x,y,number(m),number(m));
                case 'C' -> p.curveTo(x,y,number(m),number(m),number(m),number(m));
                case 'O' -> {int r=number(m);p.append(new Ellipse2D.Double(x-r,y-r,2*r,2*r),false);}
                case 'E' -> {int r=number(m),s=number(m);p.append(new Ellipse2D.Double(x-r,y-s,2*r,2*s),false);}
                default -> throw new IllegalArgumentException(path);
            }
        }
        return p;
    }
    static void stroke(Graphics2D g,Shape p,float width,Color c){
        g.setColor(c);g.setStroke(new BasicStroke(width,1,1));g.draw(p);
    }
    static void engrave(Graphics2D g,String part){
        char style=part.charAt(0);
        var p=trace(part.substring(1));
        var b=p.getBounds2D();
        switch(style){
            case 'i' -> stroke(g,p,3.2f,INK);
            case 'h' -> stroke(g,p,1.65f,new Color(0x95301d11,true));
            case 'w' -> stroke(g,p,2.5f,HIGHLIGHT);
            case 'l' -> {stroke(g,p,10,INK);stroke(g,p,5.4f,new Color(0xeadaba));}
            case 's','g','d' -> {
                boolean dark=style=='d',gold=style=='g';
                int[] shades=dark?new int[]{0x7c7164,0x191817,0x49413c,0x161619}:
                    gold?new int[]{0xffefa3,0xd0914c,0x714325,0xf1c87d}:
                    new int[]{0xffffff,0xe9dfcb,0x807a72,0xd5c7af};
                var a=new Point2D.Double(b.getMinX(),b.getMinY());
                var z=new Point2D.Double(b.getMaxX(),b.getMaxY());
                stroke(g,p,6.4f,INK);
                g.setPaint(new LinearGradientPaint(a,z,new float[]{0,.38f,.68f,1},
                    Arrays.stream(shades).mapToObj(Color::new).toArray(Color[]::new)));
                g.fill(p);
                Shape clip=g.getClip();g.clip(p);
                g.setColor(new Color(0x450b0804,true));g.setStroke(new BasicStroke(.85f));
                for(int x=-100;x<210;x+=4)g.drawLine(x,0,x-54,110);
                g.setClip(clip);
                stroke(g,p,1.25f,dark?new Color(0xb6a586):gold?new Color(0xffdd99):HIGHLIGHT);
            }
            default -> throw new IllegalArgumentException(part);
        }
    }
    static void place(Graphics2D g,String spec){
        String[] split=spec.split("@");
        String name=split[0];
        String data=Objects.requireNonNull(drawings.get(name),name);
        String[] v=split.length==1?new String[0]:split[1].split(",");
        double x=v.length<2?50:Double.parseDouble(v[0]);
        double y=v.length<2?50:Double.parseDouble(v[1]);
        double size=v.length<3?100:Double.parseDouble(v[2]);
        double angle=v.length<4?0:Double.parseDouble(v[3]);
        AffineTransform prev=g.getTransform();
        g.translate(x,y);g.rotate(toRadians(angle));g.scale(size/100,abs(size)/100);g.translate(-50,-50);
        for(String part:data.split(";"))engrave(g,part);
        g.setTransform(prev);
    }
    static BufferedImage plate(String recipe){
        int s=SIZE*SS;
        var img=new BufferedImage(s,s,BufferedImage.TYPE_INT_RGB);
        var g=img.createGraphics();
        g.scale(SS,SS);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setPaint(new RadialGradientPaint(45,38,53,new float[]{0,.64f,1},
            new Color[]{new Color(0x40352d),new Color(0x241e1b),new Color(0x08090b)}));
        g.fillRect(0,0,100,100);
        for(int i=0;i<40;i++){
            g.rotate(PI/20,50,50);
            stroke(g,new Line2D.Double(50,13,50,i%2==0?5:10),.8f,new Color(0x61827461,true));
        }
        stroke(g,new Ellipse2D.Double(5,5,90,90),.65f,new Color(0x77634b));
        g.setComposite(AlphaComposite.SrcOver);
        var art=new BufferedImage(s,s,BufferedImage.TYPE_INT_ARGB);
        var brush=art.createGraphics();
        brush.scale(SS,SS);
        brush.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        for(String item:recipe.split(" "))place(brush,item);
        brush.dispose();
        // Keep even the tips of projecting reliefs inside the circular UV cut.
        double reach=1;
        for(int y=0;y<s;y++)for(int x=0;x<s;x++)
            if((art.getRGB(x,y)>>>24)>96)reach=max(reach,hypot(x-s/2.,y-s/2.));
        double k=min(.355,45.0/reach);
        g.translate(50,50);g.scale(k,k);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(art,-s/2,-s/2,null);
        g.dispose();
        Random noise=new Random(817933);
        var out=new BufferedImage(SIZE,SIZE,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<SIZE;y++)for(int x=0;x<SIZE;x++){
            int r=0,v=0,b=0;
            for(int i=0;i<SS;i++)for(int j=0;j<SS;j++){
                int rgb=img.getRGB(SS*x+i,SS*y+j);
                r+=rgb>>16&255;v+=rgb>>8&255;b+=rgb&255;
            }
            int n=noise.nextInt(15)-7,div=SS*SS;
            out.setRGB(x,y,clamp(r/div+n,0,255)<<16|clamp(v/div+n,0,255)<<8|clamp(b/div+n,0,255));
        }
        return out;
    }
    static BufferedImage small(BufferedImage icon){
        var tiny=new BufferedImage(20,20,BufferedImage.TYPE_INT_RGB);
        for(int y=0;y<20;y++)for(int x=0;x<20;x++){
            int sum=0;
            for(int j=0;j<5;j++)for(int i=0;i<5;i++){
                int pixel=icon.getRGB(5*x+i,5*y+j);
                sum+=((pixel>>16)&255)*2+((pixel>>8)&255)*3+(pixel&255);
            }
            int v=clamp((sum/150-84)*3/2+100,10,255);
            tiny.setRGB(x,y,v*0x010101);
        }
        return tiny;
    }
    static void readArt(Path file)throws Exception{
        for(String s:Files.readAllLines(file)){
            if(s.isBlank()||s.startsWith("#"))continue;
            String[] a=s.split(" ",2);
            if(drawings.put(a[0],a[1])!=null)throw new IllegalArgumentException(a[0]);
        }
    }
    public static void main(String[] args)throws Exception{
        Path source=Path.of("tools/engravings");
        readArt(source.resolve("motifs.txt"));
        boolean magic=args.length>0&&args[0].equals("--magic");
        int dest=magic?1:0;
        String file=magic?"magic":"skills";
        var recipes=Files.readAllLines(source.resolve(magic?"magic.tsv":"plates.tsv"));
        var catalog=Files.readAllLines(Path.of(magic?"docs/magic-0112.tsv":"docs/paths-0112.tsv"));
        if(recipes.size()!=COLS*ROWS||recipes.size()!=catalog.size()-1)throw new IllegalStateException("Catalog size");
        if(args.length>dest)Files.createDirectories(Path.of(args[dest]));
        var atlas=new BufferedImage(COLS*SIZE,ROWS*SIZE,BufferedImage.TYPE_INT_RGB);
        var g=atlas.createGraphics();
        var mini=new BufferedImage(COLS*20,ROWS*20,BufferedImage.TYPE_INT_RGB);
        var m=mini.createGraphics();
        var ids=new ArrayList<String>();
        var unique=new HashSet<String>();
        for(int i=0;i<recipes.size();i++){
            String[] row=recipes.get(i).split("\t");
            if(!row[0].equals(catalog.get(i+1).split("\t")[3])||!unique.add(row[1]))
                throw new IllegalArgumentException("Check "+row[0]);
            BufferedImage icon;
            try{icon=plate(row[1]);}catch(Exception e){throw new IllegalArgumentException(row[0]+" "+row[1],e);}
            ids.add(row[0]);
            m.drawImage(small(icon),i%COLS*20,i/COLS*20,null);
            g.drawImage(icon,i%COLS*SIZE,i/COLS*SIZE,null);
            if(args.length>dest)ImageIO.write(icon,"png",Path.of(args[dest],row[0].replace(':','_')+".png").toFile());
        }
        g.dispose();
        m.dispose();
        Files.writeString(Path.of("src/main/resources/marches/"+(magic?"magic":"skill")+"-icons.txt"),String.join("\n",ids)+"\n");
        ImageIO.write(mini,"png",OUTPUT.resolve(file+"_small.png").toFile());
        Files.writeString(OUTPUT.resolve(file+"_small.png.mcmeta"),"{\"texture\":{\"blur\":true,\"clamp\":true}}\n");
        ImageIO.write(atlas,"png",OUTPUT.resolve(file+".png").toFile());
        Files.writeString(OUTPUT.resolve(file+".png.mcmeta"),"{\"texture\":{\"blur\":true,\"clamp\":true}}\n");
    }
}
