import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import java.security.*;
import javax.imageio.ImageIO;
/** Run from project root with the directory of unscaled 1280x720 captures (000.png to 359.png).
 * Compare the inside of the medallion with the bilinear sample of the expected icon.
 * The red tint multiplier is 1 in the card, so this channel is suitable for direct comparison.
 */
class VerifySkillCards {
    static double sample(BufferedImage a,double x,double y){
        int i=(int)x,j=(int)y;double u=x-i,v=y-j;
        return ((1-u)*(a.getRGB(i,j)>>16&255)+u*(a.getRGB(i+1,j)>>16&255))*(1-v)+
            ((1-u)*(a.getRGB(i,j+1)>>16&255)+u*(a.getRGB(i+1,j+1)>>16&255))*v;
    }
    // When cycling with Tab from the overview the selected node is centred at (472,360).
    // Match the five possible medallion radii used by DestinyMap, using the selected-node tint.
    static double nodeError(BufferedImage frame,BufferedImage atlas,int tile){
        double best=Double.POSITIVE_INFINITY;
        for(int size:new int[]{9,11,12,13,14}){
            double radius=size*2.25*.79,err=0;
            int count=0;
            for(int x=-24;x<24;x++)for(int y=-24;y<24;y++){
                if(Math.hypot(x+.5,y+.5)>radius-1)continue;
                int red=frame.getRGB(472+x,360+y)>>16&255;
                double u=tile%20*100+49.5+(x+.5)*49.5/radius;
                double v=tile/20*100+49.5+(y+.5)*49.5/radius;
                err+=Math.abs(red-sample(atlas,u,v)*246/255);count++;
            }
            best=Math.min(best,err/count);
        }
        return best;
    }
    public static void main(String[] args)throws Exception{
        boolean magic=args.length>1&&args[1].equals("--magic");
        var dir=Path.of(args[0]);
        String sheet=magic?"magic.png":"skills.png";
        var atlas=ImageIO.read(Path.of("src/main/resources/assets/marches/textures/gui/destiny/"+sheet).toFile());
        var keys=Files.readAllLines(Path.of("src/main/resources/marches/"+(magic?"magic":"skill")+"-icons.txt"));
        var lines=Files.readAllLines(Path.of(magic?"docs/magic-0112.tsv":"docs/paths-0112.tsv")).stream().skip(1)
            .map(row->row.split("\\t")[3]).toList();
        if(!new HashSet<>(lines).equals(new HashSet<>(keys)))throw new AssertionError("atlas index");
        var report=new ArrayList<String>();
        report.add("key\tframe\tsha256\tcard_red_mae\tnode_red_mae");
        double worst=0,nodeWorst=0;int bad=0;
        var seen=new HashSet<String>();
        for(int n=0;n<lines.size();n++){
            String name=String.format(Locale.ROOT,"%03d.png",n);
            int tile=keys.indexOf(lines.get(n));
            var s=ImageIO.read(dir.resolve(name).toFile());
            if(s.getWidth()!=1280||s.getHeight()!=720)throw new AssertionError("dimensions");
            var hash=MessageDigest.getInstance("SHA-256");
            double err=0;int count=0;
            for(int x=-37;x<37;x++)for(int y=-37;y<37;y++){
                if(Math.hypot(x+.5,y+.5)>36)continue;
                int rgb=s.getRGB(1090+x,236+y),red=rgb>>16&255;
                hash.update((byte)red);
                double ax=tile%20*100+49.5+(x+.5)*49.5/38,ay=tile/20*100+49.5+(y+.5)*49.5/38;
                err+=Math.abs(red-sample(atlas,ax,ay));count++;
            }
            err/=count;worst=Math.max(worst,err);
            var sig=HexFormat.of().formatHex(hash.digest());
            double node=nodeError(s,atlas,tile);
            nodeWorst=Math.max(nodeWorst,node);
            if(!seen.add(sig)||err>3||node>3){if(bad<10)System.out.println("Mismatch "+name+" "+err+" "+node);bad++;}
            report.add(lines.get(n)+"\t"+name+"\t"+sig+"\t"+err+"\t"+node);
        }
        Files.write(dir.resolve("report.tsv"),report);
        System.out.println("Frames "+lines.size()+" distinct "+seen.size()+" failed "+bad+" worst error "+worst+" node "+nodeWorst);
        if(bad>0)throw new AssertionError("frame comparison");
    }
}
