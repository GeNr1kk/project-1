import java.awt.image.BufferedImage;
import java.nio.file.*;
import javax.imageio.ImageIO;

class AshArt {
    static final Path root=Path.of("src/main/resources/assets/marches/textures/entity");
    static void save(String name,BufferedImage image)throws Exception{
        var path=root.resolve(name+".png");
        Files.createDirectories(path.getParent());
        ImageIO.write(image,"png",path.toFile());
    }
    static void draw(BufferedImage image,int x,int y,int[] colors,String... rows){
        for(String row:rows){
            for(int i=0;i<row.length();i++){
                int v=row.charAt(i)-'0';
                if(v>=0)image.setRGB(x+i,y,0xff000000|colors[v]);
            }
            y++;
        }
    }
    static void badge(String name,int base,int trim,int light,String... pattern)throws Exception{
        var image=new BufferedImage(64,64,2);
        int[] palette={base,trim,light};
        draw(image,20,20,palette,pattern);
        save("insignia/"+name,image);
    }
    // Each five-pixel motif is hand charted in lining, thread and metal.
    static void trades()throws Exception{
        for(String line:Files.readAllLines(Path.of("tools/trades.txt"))){
            String[] parts=line.split(" ");
            int[] dye={Integer.parseInt(parts[1],16),Integer.parseInt(parts[2],16),Integer.parseInt(parts[3],16)};
            String[] crest=parts[4].split("/");
            var coat=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);
            draw(coat,21,21,dye,crest);
            draw(coat,20,27,dye,"10022001","0......0",".1....1.","..1001..");
            draw(coat,32,21,dye,"1......1",".0....0.","..1001..","...22...");
            for(int arm=0;arm<2;arm++){
                int x=44-arm*8,y=20+32*arm;
                draw(coat,x,y,dye,"1001","0110");
                draw(coat,x,y+6,dye,"0000","2112");
                draw(coat,x-4,y+6,dye,"0000","1111");
            }
            save("trades/"+parts[0],coat);
        }
    }
    static void host(String name,int[] palette,String[] face,String[] mail,String[] sleeves,String[] boots)throws Exception{
        var b=new BufferedImage(64,64,2);
        // Pair of ears, back, collar, side panels, folded sleeves and leg wraps.
        for(int y=0;y<64;y++)for(int x=0;x<64;x++){
            int v=0;
            if(y<16)v=x>=32?0:(x/2+y)%5==0?2:1;
            else if(y<32)v=(y%4==0?1:((x+y/2)%3==0?4:3));
            b.setRGB(x,y,v==0?0:0xff000000|palette[v]);
        }
        draw(b,8,8,palette,face);
        draw(b,20,20,palette,mail);
        draw(b,32,20,palette,mail);
        for(int arm:new int[]{44,36}){
            int y=arm==44?20:52;
            for(int x=arm-4;x<arm+12;x+=4)draw(b,x,y,palette,sleeves);
            if(y==52)for(int x=16;x<32;x+=4)draw(b,x,y,palette,boots);
        }
        for(int y=48;y<64;y++)for(int x=16;x<48;x++)
            if(b.getRGB(x,y)==0)b.setRGB(x,y,0xff000000|palette[3]);
        for(int x=0;x<16;x+=4)draw(b,x,20,palette,boots);
        save(name,b);
    }
    static void companies()throws Exception{
        host("olog_breaker",new int[]{0x100f12,0x383733,0x626553,0x26232a,0x4b4948,0x958673,0xcebea1,0x943b25,0xffaf37},
            rows("34455443 45544554 55244255 10844801 12211221 26122162 16000061 32122123"),
            rows("54122145 45411454 34555543 43533534 15377351 35788753 43577534 54455445 33344333 55366355 34155143 13433431"),
            rows("5555 4343 3434 5555 2221 1222 2211 5355 4343 5535 2122 1011"),
            rows("4444 1313 5455 4443 4344 3545 2221 3333 4534 5355 3434 1101"));
        host("morgul_stalker",new int[]{0x080d0f,0x212829,0x626755,0x182628,0x364344,0x74877e,0xb6c9a8,0x648871,0xc3dd8a},
            rows("13344331 34455443 34011043 40811804 11211211 31622613 43011034 13311331"),
            rows("45111154 34511543 13455431 43166134 34377343 13477431 31433413 43134134 55466455 13344331 34133143 41311314"),
            rows("4554 3413 1343 4143 3313 5454 1343 3434 5575 1331 1211 1010"),
            rows("1334 3143 4313 3313 1111 3443 4554 3113 4343 1311 1113 0000"));
        host("white_hand_rider",new int[]{0x150f0b,0x372923,0x706249,0x443329,0x754932,0xaf9161,0xe1dacc,0x975026,0xeabd59},
            rows("34355343 45555554 11055011 18022081 21211212 06122160 21600612 31122113"),
            rows("43111145 34411554 13345131 43666413 33666143 45466434 35433413 54341334 11155111 55511555 31433413 43133134"),
            rows("5445 4334 3433 5554 4344 2212 1112 5545 1433 3431 1221 1011"),
            rows("4343 3434 3331 4111 3133 5435 3343 1431 5554 1113 3111 0001"));
        host("white_hand_vanguard",new int[]{0x101015,0x302d28,0x564c3e,0x1e2025,0x41464b,0x858379,0xf0ebd6,0x79422c,0xffb451},
            rows("34466443 44366344 55455455 08044080 12455421 26411462 16000061 41122114"),
            rows("54111145 45411454 34646463 43666664 34666663 46666664 34666643 43466434 55544555 11155111 34155143 43133134"),
            rows("4554 3443 5445 4343 3434 1551 3443 4334 3553 4444 1111 0101"),
            rows("3434 4334 1311 5555 4334 3443 5355 3434 4334 3553 3113 0000"));
        host("rhun_axeman",new int[]{0x160f0e,0x492c23,0xb5774f,0x4a1d1d,0x832e24,0xbb823f,0xf0c677,0x403738,0xf1d6ae},
            rows("77566577 75566557 56655665 52022025 52222225 71122117 47111174 34711743"),
            rows("65111156 46577564 34566543 44355344 37566573 75644657 37566573 43755734 55566555 17155171 45344354 35433453"),
            rows("5665 5445 4554 3453 4344 5355 7777 7557 5665 7557 1221 1111"),
            rows("4543 3454 4345 5535 4344 1771 5555 7777 1717 7777 1511 0000"));
        var b=new BufferedImage(128,64,2);
        int[] fur={0x0b0b0d,0x211e20,0x393335,0x534647,0x726057,0x9e754a,0xcac1a0,0xc4722d,0xffcb55};
        for(int y=0;y<64;y++)for(int x=0;x<128;x++){
            int i=(x*73+y*23+(y/3)*11)%17;
            int c=i<4?1:i<13?2:i<16?3:4;
            if(y>=32&&y<45&&x>=46&&x<88)c=y%5==0?5:1;
            b.setRGB(x,y,0xff000000|fur[c]);
        }
        draw(b,75,9,fur,rows("2233223322 3322332233 4433223344 1003223001 1780220871 2101221012 3243333423 2361111632 1160000611 2211111122"));
        draw(b,72,26,fur,rows("210012 100001 211112 160061 216612"));
        draw(b,8,41,fur,rows("11222111 15666511 15222511 15555511 11222111"));
        save("isengard_warg",b);
    }
    static String[] rows(String s){return s.split(" ");}
    static void hosts()throws Exception{
        host("morgai_tracker",new int[]{0x120f0e,0x322724,0x59443b,0x513520,0x804f2f,0xb38859,0xd4b890,0xb06d31,0xefbd54},
          new String[]{"34344433","43000043","10122101","18022081","12211221","21022012","16000621","31211213"},
          new String[]{"43111135","33411354","44343543","34335434","43354313","33543133","35434143","54134334","00055000","55506555","34134331","31033103"},
          new String[]{"4443","3434","4333","1341","2212","1211","4544","3334","1141","1221","1121","1011"},
          new String[]{"3133","3341","1433","3311","1113","3433","1111","4334","3313","1101","1211","0000"});
        host("mordor_uruk",new int[]{0x100f11,0x332e29,0x625744,0x24232a,0x434148,0x92836e,0xd1bb90,0xa52f20,0xff9920},
          new String[]{"34355343","55544555","40011004","08122180","12022021","26211262","16000061","31222213"},
          new String[]{"54111145","45533554","34355343","03477430","34700743","07088070","34700743","03477430","55144155","11166111","43155134","34133143"},
          new String[]{"5455","4334","3433","5554","3434","0343","4354","1551","4343","3334","1111","0101"},
          new String[]{"3434","4343","3434","0110","3113","5554","4334","3433","4313","1311","1111","0000"});
        host("gorgoroth_troll",new int[]{0x181818,0x454039,0x806e56,0x4e483f,0x71604a,0xa99271,0xe3cca0,0xac673b,0xe8bb5b},
          new String[]{"12444211","24522542","11011011","08022080","25211252","12222221","60000006","12522521"},
          new String[]{"43222234","54522545","34355343","05433450","43544534","35433453","54355345","43544534","35433453","01055010","11366311","34355343"},
          new String[]{"3543","5435","4354","3543","5435","4354","3543","1221","4524","2252","1212","0101"},
          new String[]{"3435","4354","3543","5435","4354","3543","5435","4354","2112","1241","2222","0606"});
    }
    public static void main(String[] args)throws Exception{
        companies();
        if(args.length>0 && args[0].equals("companies"))return;
        trades();
        hosts();
        badge("regent",0x692328,0xba8742,0xffdc83,"10....01","012..210",".011110.","..1221..","...11...","...21...");
        badge("forge",0x532f1e,0x94603f,0xddac61,".0....0.",".0....0.",".2....2.","........","........","........",".0000...",".1210...",".0000...");
        badge("scout",0x422d1e,0x7e5438,0xc89a63,"......10",".....10.","....10..","...20...","..10....",".10.....","10......");
        badge("guild",0x615039,0xb6a37c,0xecd7aa,"0......0",".1....1.","..1..1..","...21...");
        badge("coin",0x39281f,0xaf733a,0xfadc72,".0....0.",".1....1.","..1..1..","...11...","..1221..","...11...");
        int[] colors={0x16151a,0x2f2930,0x433738,0x594341,0x882f20,0xd65320,0xffac32,0xffea88};
        for(int n=0;n<3;n++){
            int w=64;
            var img=new BufferedImage(w,32,2);
            for(int y=0;y<32;y++)for(int x=0;x<w;x++){
                int v=switch(n){
                    case 0-> (x+2*y)%11==0?4:(x/3+y/2)%3;
                    case 1->(x+2*y)%6==0?5:(x+y/3)%4;
                    default-> (x+Math.abs(y%8-4))%9==0?5:(y%4==0?0:1+(x/4+y/2)%2);
                };
                img.setRGB(x,y,0xff000000|colors[v]);
            }
            if(n==0){
                draw(img,8,8,colors,"20144102","15022051","06411460","10444401","01055010","44011044","23000032","02011020");
                draw(img,38,18,colors,"4200000024","2450000542","0245005420","1024554201","1202442021","2001551002","0015665100","0156776510","0056776500","0105665010","1204554021","2044004402");
            }else if(n==1){
                draw(img,2,2,colors,"1331","7007","1441");
            }else{
                draw(img,8,8,colors,"21155112","02100120","00000000","67700776","04455440","10266201","25011052","12044021");
                draw(img,32,18,colors,"45000054");
                draw(img,32,27,colors,"67700776");
                draw(img,4,20,colors,"5665","6776","6776","5665");
            }
            save(new String[]{"ash_weaver","slag_mite","cinder_heart"}[n],img);
        }
    }
}
