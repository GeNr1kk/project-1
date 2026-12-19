import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import javax.imageio.ImageIO;

/** Local Minecraft 1.21.1 resource pack compiler. No game files in source control. */
public class Soft32 {
    private static final String ROOT = "assets/lotr/textures/";
    private static final String META = """
        {"pack":{"pack_format":34,"description":"LOTR+ 0.18 · Средиземье 32×32"}}
        """;

    private static int channel(int color, int shift) {
        return color >>> shift & 255;
    }

    private static int distance(int a, int b) {
        int d = 0;
        for (int s = 0; s < 24; s += 8)
            d = Math.max(d, Math.abs(channel(a,s) - channel(b,s)));
        return d;
    }

    // Never interpolate across cutouts. Wrap the stencil on solid building materials only.
    private static int sample(BufferedImage src, int x, int y, int base, boolean wrap) {
        if (!wrap && (x < 0 || x >= 16 || y < 0 || y >= 16)) return base;
        int p = src.getRGB(x & 15, y & 15);
        return p >>> 24 == base >>> 24 ? p : base;
    }

    private static int shade(int p, int h, int v, int diag) {
        if ((p >>> 24) == 0) return p;
        int dh = distance(h,p), dv = distance(v,p);
        // A diagonal transition is safe only when both neighbours agree on its colour.
        boolean corner = Math.min(dh,dv) > 12 && distance(h,v) * 3 < Math.min(dh,dv)
                && distance(diag,p) < Math.min(dh,dv);
        int out = p & 0xff000000;
        for (int s = 0; s < 24; s += 8) {
            int c = channel(p,s), a = channel(h,s), b = channel(v,s);
            double offset = corner ? .23 * (a+b-2*c) :
                    (dh <= 36 ? .19*(a-c) : 0) + (dv <= 36 ? .19*(b-c) : 0);
            out |= (int)Math.round(c+offset) << s;
        }
        return out;
    }

    static BufferedImage expand(BufferedImage src, boolean block) {
        BufferedImage dst = new BufferedImage(32,32,BufferedImage.TYPE_INT_ARGB);
        boolean wrap = block;
        for (int y=0; y<16; y++) for (int x=0; x<16; x++)
            if ((src.getRGB(x,y) >>> 24) != 255) wrap=false;
        for (int y=0; y<32; y++) for (int x=0; x<32; x++) {
            int u=x/2, v=y/2, i=u+2*(x%2)-1, j=v+2*(y%2)-1;
            int p=src.getRGB(u,v);
            dst.setRGB(x,y,shade(p,sample(src,i,v,p,wrap),sample(src,u,j,p,wrap),sample(src,i,j,p,wrap)));
        }
        return dst;
    }

    private static final Set<String> OBJECTS=Set.of("shield","vessel","banner","cape","rug","kebab",
            "boss_trophy","projectiles","unsmeltery","armor_stand.png","beacon.png","portal.png",
            "portal_writing.png","troll_totem.png");

    private static boolean creature(String n) {
        return n.startsWith(ROOT+"entity/") && !OBJECTS.contains(n.split("/")[4]);
    }

    // Subtle colour grading in place for UV sheets. No resampling across unrelated faces.
    private static int grade(int pixel, boolean skin, boolean weather) {
        int alpha=pixel>>>24;
        if(alpha==0)return pixel;
        int r=channel(pixel,16),g=channel(pixel,8),b=channel(pixel,0);
        double light=(r*3+g*6+b)/10.0;
        if(light<9 || light>246)return pixel;
        double weight=4*light*(255-light)/(255*255);
        double balance=(light-128)/128;
        double chroma=weather?.10:skin?.055:.09;
        double glow=weather?-4:skin?balance*6:-3+balance*3;
        int color=pixel&0xff000000;
        for(int s=0;s<24;s+=8){
            int c=channel(pixel,s);
            double tone=s==16?balance*5:s==0?-balance*6+1:0;
            int v=(int)Math.round(c+weight*(glow+tone+(light-c)*chroma));
            color|=Math.clamp(v,0,255)<<s;
        }
        return color;
    }

    private static void atmosphere(BufferedImage img,String name){
        boolean skin=creature(name),weather=name.startsWith(ROOT+"weather/");
        if(!skin&&!weather&&!name.contains("/block/"))return;
        if(name.contains("glow")||name.contains("eyes")||name.contains("emissive"))return;
        for(int y=0;y<img.getHeight();y++)for(int x=0;x<img.getWidth();x++)
            img.setRGB(x,y,grade(img.getRGB(x,y),skin,weather));
    }

    // Indexed embroidery. Local coordinates follow the LOTR humanoid UV layout.
    static class Atelier {
        final BufferedImage img;
        final String name;
        final int seed,accent,cloth;
        static int mix(int p,int q,int pct){
            int v=p&0xff000000;
            for(int shift=0;shift<24;shift+=8)
                v|=((channel(p,shift)*(100-pct)+channel(q,shift)*pct+50)/100)<<shift;
            return v;
        }
        Atelier(String n, BufferedImage image){
            img=image;name=n.substring((ROOT+"entity/").length());
            seed=name.hashCode()&0x7fffffff;
            int[] colors=palette();
            accent=colors[0];cloth=colors[1];
        }
        boolean is(String... tags){
            for(String t:tags)if(name.contains(t))return true;
            return false;
        }
        int[] palette(){
            if(is("orc","uruk","angmar","gundabad","mordor","dol_guldur","isengard","wicked","half_troll"))return new int[]{0xcc8742,0x552f2b};
            if(is("blue_mountain"))return new int[]{0xc3c8c5,0x344863};
            if(is("dwarf","durins"))return new int[]{0xce853b,0x633b27};
            if(is("gondor","swan_knight"))return new int[]{0xe1dcbe,0x344058};
            if(is("rohan"))return new int[]{0xd7ae58,0x344729};
            if(is("high_elf","rivendell"))return new int[]{0xf5dd8b,0x294d65};
            if(is("dorwinion"))return new int[]{0xd2ae61,0x683d59};
            if(is("elf","lothlorien","ranger"))return new int[]{0xbcc78a,0x25402c};
            if(is("hobbit"))return new int[]{0xe4bd72,0x705233};
            if(is("dale"))return new int[]{0xe4b677,0x783930};
            if(is("rhun","harad","hillman"))return new int[]{0xdba74b,0x7a3026};
            if(is("tauredain","moredain"))return new int[]{0xe6be87,0x325451};
            if(is("nurn","slave","dunland"))return new int[]{0xa59577,0x42352e};
            return new int[]{0xcba372,0x654139};
        }
        void dot(int x,int y,int color,int weight){
            if(x<0||y<0||x>=img.getWidth()||y>=img.getHeight())return;
            int p=img.getRGB(x,y);
            if((p>>>24)!=0)img.setRGB(x,y,mix(p,color,weight));
        }
        void stamp(int x,int y,String... rows){
            for(String row:rows){
                int i=x;
                for(char c:row.toCharArray()){
                    switch(c){
                        case '+'->dot(i,y,accent,83);
                        case '*'->dot(i,y,0xffe5ae,82);
                        case '='->dot(i,y,cloth,77);
                        case '#'->dot(i,y,0x271919,68);
                        case '.'->dot(i,y,accent,38);
                        case '/'->dot(i,y,0x873c2a,73);
                    }
                    i++;
                }
                y++;
            }
        }
        void portrait(){
            boolean elite=is("lord","commander","knight","captain","high_elf","warlord","uruk","shaman","chieftain","shieldmaiden");
            boolean orc=is("orc","uruk","gundabad","mordor","angmar","isengard","half_troll");
            boolean dwarf=is("dwarf","durins","blue_mountain");
            boolean leaf=is("elf","ranger","lothlorien");
            boolean overlay=is("outfit","cloak","cape","apron","hat","hood","headwear");
            if(!overlay){
                // Leave eyes untouched. Brow, cheek, hairline and beard work.
                stamp(8,8,"##    ##","#      #"," .    . ");
                for(int x=0;x<32;x++)if(x<8||x>15){
                    int len=1+Math.floorMod(seed+x*7,4);
                    for(int y=8;y<8+len;y++)dot(x,y,orc?0x473f31:0x482f20,orc?28:53);
                }
                for(int x=9;x<15;x++)dot(x,8,leaf?0xd9ab60:0x362419,orc?14:59);
                if(orc){
                    int x=seed%2==0?9:13;
                    stamp(x,8," /","/ ","/ ");
                    stamp(x,13,"/ "," /");
                    if(elite)stamp(10,8,"+  +"," ++ "," .. ");
                }else if(dwarf){
                    stamp(8,13,"#.    .#"," #.  .# ","  #..#  ");
                    stamp(21,20,"#....#"," #..# "," +##+ "," .##. ");
                }else if(leaf){
                    stamp(8,9,elite?"+..**..+":"=......=");
                    for(int y=13;y<=15;y++){dot(8,y,accent,42);dot(15,y,accent,42);}
                }else{
                    dot(9,13,0xa25134,22);dot(14,13,0xa25134,22);
                    if(seed%3==1)dot(10,13,0x673d30,42);
                }
            }
            if(is("cape","cloak")){
                for(int x=1;x<=10;x++){dot(x,15,accent,78);dot(x,14,cloth,63);}
                stamp(3,5,".    ."," +  + ","  **  "," +  + ",".    .");
                return;
            }
            if(is("hood","headwear","hat")){stamp(8,10,".+.==.+.");return;}
            int start=seed%3;
            for(int x=16;x<40;x++){
                dot(x,30,cloth,49);dot(x,31,0x271a13,27);
                if((x+start)%3==0)dot(x,30,accent,elite?86:48);
            }
            for(int offset:new int[]{44,36}){
                int y=offset==44?20:52;
                stamp(offset,y,elite?"+==+":"=..=",".  .");
                stamp(offset,y+7,"====",elite?"+**+":"....");
            }
            stamp(20,26,"########","===**===","   ##   ");
            if(is("smith","miner","mason","builder")){
                stamp(20,21," #    # "," +    + ","        "," .+++.  "," #..##  "," #==##  ");
                stamp(24,28,"+##","##.","#  ");
            }else if(is("baker","brewer","bartender","butcher","meadhost","innkeeper")){
                stamp(20,22,".+    +."," ...... "," .    . "," .   *. "," .    . ","        ","..****..");
            }else if(is("florist","greengrocer","orcharder","vintner")){
                stamp(21,22," + +  ","  *  .","  =.+ "," ===  ","  =   ");
            }else if(orc){
                stamp(20,20,"#      +"," #    = ","  #  =  ","   +*   ","  =  #  "," =    # ");
            }else if(leaf){
                stamp(20,20,".      ."," +    + ","  .  .  ",".  ++  ."," +.==.+ ","   ..   ");
                stamp(20,29,".+.  .+.","+  ..  +");
            }else if(dwarf){
                stamp(20,24,"+..  ..+","=++==++=");stamp(20,29,"=+====+=","+ +..+ +");
            }else if(is("soldier","knight","warrior","shieldmaiden","warlord","shaman")){
                stamp(20,20,"=      ="," + .. + ","  +**+  "," . ++ . ","   ..   ","   ..   ");
            }else{
                stamp(20,20,"==    =="," .+  +. ","   ==   ","   .    ","   .    ");
                if(seed%2==0)stamp(25,24,"..#","###");
            }
        }
        void creatureArt(){
            if(is("_eyes","glow","emissive")){
                for(int y=0;y<img.getHeight();y++)for(int x=0;x<img.getWidth();x++)
                    dot(x,y,x%3==0?0xffb649:0xb92e15,26);
                return;
            }
            boolean beast=is("warg","bear","deer","elk","boar","lion","camel","aurochs","rabbit","oryx","gemsbok","kine_araw","dikdik","zebra","giraffe");
            boolean bird=is("bird/","swan","flamingo");
            boolean stone=is("troll/","rhino","mount_armor");
            boolean bark=is("ent/","huorn/");
            boolean shell=is("spider/","scorpion","termite","midge","butterfly","fish/","crocodile");
            int light=is("ice","snow","grey","ghost","wraith")?0xc9dbe1:
                is("fire","balrog","mordor","obsidian")?0xe68838:bark?0x9eae56:stone?0xc1ab80:0xe0c098;
            int dark=bird?0x182533:bark?0x382516:0x1c1515;
            var random=new Random(seed);
            int w=img.getWidth(),h=img.getHeight();
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                int p=img.getRGB(x,y);
                if((p>>>24)==0)continue;
                int lum=(channel(p,0)+channel(p,8)+channel(p,16))/3;
                if(lum>200||lum<6)continue;
                int curve=(int)(2*Math.sin((y+seed%19)*.39));
                if(beast){
                    // Broken guard hairs, darker roots, pale tips.
                    if(random.nextInt(17)==0){
                        dot(x,y,dark,30);dot(x,y+1,light,17);dot(x+1,y+2,light,10);
                    }
                    if(is("warg")&&(x+curve)%12==0)dot(x,y,dark,22);
                    if(is("deer","elk")&&random.nextInt(48)==0)dot(x,y,light,38);
                }else if(bird){
                    int v=(y+Math.abs(x%6-3)/2+seed%4)%5;
                    if(v==0||v==1)dot(x,y,v==0?dark:light,17);
                }else if(bark){
                    int v=(x+curve+seed%5)%7;
                    if(v<2)dot(x,y,v==0?dark:light,24);
                    if(random.nextInt(31)==0)dot(x,y,0x92a849,38);
                }else if(stone){
                    if(random.nextInt(27)==0){
                        dot(x,y,dark,39);dot(x+1,y,dark,22);dot(x,y+1,light,26);
                    }
                }else if(shell){
                    int v=(y+Math.abs(x%8-4)+seed%4)%8;
                    if(v<2)dot(x,y,v==0?light:dark,21);
                }else{
                    if((x+curve+y/3)%7==0)dot(x,y,light,19);
                    if(random.nextInt(16)==0)dot(x,y,dark,26);
                }
            }
            if(is("spider/"))stamp(8,8,"/  ++  /"," /    / ","  /  /  ","   ++   ");
            if(is("troll/"))stamp(10,10,"/ "," /"," /","  /","   /");
            if(is("warg/")){
                for(int x=96;x<124;x++)for(int y=9;y<18;y++){
                    if(y>12+Math.abs(x-108)/4)dot(x,y,light,15);
                }
            }
        }
        void markings(){
            if(is("warg/")){
                stamp(98,9," #..    ..# ","..#      #..","    #  #    ","    .  .    ","# . .  . . #"," #..    ..# ","  .+    +.  ","   .    .   ");
                stamp(110,24,". #  # ."," .    . ","  .  .  ");
            }else if(is("bear/")){
                stamp(7,7,"##.    .##","...#  #...","    ..    ","   .  .   ");
                stamp(7,11," .#    #. ","  ..  ..  "," .  ..  . ");
                stamp(64,30,"..            ..","  +.        .+  ","  ..+.    .+..  ","    ..+..+..    ","      ....      ");
            }else if(is("wild_boar/")){
                stamp(8,9,"#..   ..#"," .#   #. ","  #   #  ");
                stamp(8,13,".  # #  .","..  .  .."," .#   #. ");
            }else if(is("deer/")){
                stamp(8,29,"#.      .#"," .#    #. ","  .    .  ");
                stamp(10,32," .  . ","  ..  ","  ..  ");
                stamp(25,15,"  .   +   .    . "," +        .  +   ","    +  .        +","  .       +  .   ");
            }else if(is("troll/troll/")){
                stamp(12,11,"#     ##  "," #   #  # ","  #  .    ","  /       ","   /  .   ");
                stamp(15,35,"+.    .+","  +..+  ","   ++   ","  +##+  ","   ..   ");
            }
        }
        void paint(){
            if(is("huorn/face","carpet_base","cloak","cape","hat","outfit/")){
                for(int y=0;y<img.getHeight();y++)for(int x=0;x<img.getWidth();x++){
                    if((img.getRGB(x,y)>>>24)==0)continue;
                    boolean edge=y==img.getHeight()-1||(img.getRGB(x,y+1)>>>24)==0;
                    if(is("huorn/face"))dot(x,y,(x+y+seed)%3==0?0xc79437:0x6a4317,36);
                    else if(edge||((x+y+seed)&7)==0)dot(x,y,edge?accent:cloth,edge?46:15);
                }
            }
            if(is("npc/","hobbit/","char/")&&img.getWidth()==64)portrait();
            else {creatureArt();markings();}
        }
    }

    private static void write(ZipOutputStream out, String name, byte[] bytes) throws IOException {
        var entry = new ZipEntry(name);
        entry.setTimeLocal(java.time.LocalDateTime.of(2000,1,1,0,0));
        out.putNextEntry(entry);
        out.write(bytes);
        out.closeEntry();
    }

    private static BufferedImage read(ZipFile f, ZipEntry e) throws IOException {
        try (var in = f.getInputStream(e)) {
            var img=ImageIO.read(in);
            if (img==null) throw new IOException(e.getName());
            return img;
        }
    }

    public static void main(String[] args) throws IOException {
        if(args.length!=2) throw new IllegalArgumentException("Soft32.java lotr-Release.jar output.zip");
        var target=Path.of(args[1]).toAbsolutePath();
        if(!target.toString().endsWith(".zip")) throw new IllegalArgumentException("Expected output.zip");
        Files.createDirectories(target.getParent());
        ImageIO.setUseCache(false);
        var tmp=Files.createTempFile(target.getParent(),"lotr32-", ".tmp");
        var counts=new TreeMap<String,Integer>();
        var paths=new TreeSet<String>();
        try(var jar=new ZipFile(args[0])) {
            try(var out=new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(tmp)))) {
                write(out,"pack.mcmeta",META.getBytes(StandardCharsets.UTF_8));
                for(var e:Collections.list(jar.entries())){
                    var n=e.getName();
                    if(!n.startsWith(ROOT)||!n.endsWith(".png")) continue;
                    try(var in=new DataInputStream(jar.getInputStream(e))){
                        in.skipNBytes(16);
                        int w=in.readInt(), h=in.readInt();
                        if((w!=16||h!=16)&&!creature(n)&&!n.startsWith(ROOT+"weather/"))continue;
                    }
                    if(jar.getEntry(n+".mcmeta")!=null) throw new IOException("Review metadata for "+n);
                    var src=read(jar,e);
                    BufferedImage dst;
                    if(src.getWidth()==16&&src.getHeight()==16)dst=expand(src,n.contains("/block/"));
                    else{
                        dst=new BufferedImage(src.getWidth(),src.getHeight(),BufferedImage.TYPE_INT_ARGB);
                        dst.setRGB(0,0,src.getWidth(),src.getHeight(),
                                src.getRGB(0,0,src.getWidth(),src.getHeight(),null,0,src.getWidth()),0,src.getWidth());
                    }
                    atmosphere(dst,n);
                    if(creature(n))new Atelier(n,dst).paint();
                    var bytes=new ByteArrayOutputStream();
                    ImageIO.write(dst,"png",bytes);
                    write(out,n,bytes.toByteArray());
                    paths.add(n);
                    counts.merge(n.substring(ROOT.length()).split("/")[0],1,Integer::sum);
                }
            }
            if(paths.isEmpty()) throw new IOException("No LOTR assets");
            int refined=0;
            try(var result=new ZipFile(tmp.toFile())){
                if(result.size()!=paths.size()+1) throw new IOException("Unexpected files");
                for(String n:paths){
                    var src=read(jar,jar.getEntry(n));
                    var dst=read(result,result.getEntry(n));
                    int scale=src.getWidth()==16&&src.getHeight()==16?2:1;
                    if(dst.getWidth()!=src.getWidth()*scale||dst.getHeight()!=src.getHeight()*scale) throw new IOException(n);
                    boolean changed=false;
                    for(int y=0;y<dst.getHeight();y++) for(int x=0;x<dst.getWidth();x++){
                        int p=src.getRGB(x/scale,y/scale), q=dst.getRGB(x,y);
                        if((p>>>24)!=(q>>>24)) throw new IOException("Alpha: "+n);
                        changed|=p!=q;
                    }
                    if(changed)refined++;
                }
            }
            System.out.println(counts+" total="+paths.size()+" shaded="+refined+" alpha=PASS");
            Files.move(tmp,target,StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(tmp); }
    }
}
