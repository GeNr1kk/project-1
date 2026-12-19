package ru.middleearth.marches;

import java.util.*;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;
import static java.lang.Math.*;
import static ru.middleearth.marches.SpiritMesh.Tile.*;

/** Model units, Y up, +Z forward. Parametric surfaces shared by rendering and ray tests. */
final class SpiritMesh {
    enum Tile {
        IRON,FEATHER,GOLD,BRONZE,BONE,CRYSTAL,BROCADE,STONE,CRIMSON,OAK,MOSS,AMBER,LAVA,SHELL,FUR,CHITIN,
        BELL,RAVEN,LILY,BRIDGE,FURNACE,DIAMOND,HORSE,NAUTILUS,ROOT,
        KEEPER_STAR,KEEPER_BRONZE,KEEPER_MAIL,KEEPER_TRIM,KEEPER_TABARD,KEEPER_GAUNTLET,KEEPER_RIBS,KEEPER_BOOT,
        HERALD_LINEN,HERALD_TREE,HERALD_VELVET,HERALD_STUDS,HERALD_HEM,HERALD_CORD,HERALD_GLOVE,HERALD_STAFF,
        WIDOW_FACE,WIDOW_HAIR,WIDOW_PETALS,WIDOW_SILK,WIDOW_HEM,WIDOW_LILY,WIDOW_WATER,WIDOW_CUFF,
        BRIDGE_BLOCK,BRIDGE_WALL,BRIDGE_ARCH,BRIDGE_MOSS,BRIDGE_GATE,BRIDGE_ALGAE,BRIDGE_SPIRAL,BRIDGE_CRACK,
        FORGE_OXIDE,FORGE_PEAK,FORGE_FIRE,FORGE_JOINT,FORGE_BELT,FORGE_FINGERS,FORGE_BRICK,FORGE_APRON,
        BEAST_SCALE,BEAST_PLATES,BEAST_HORN,BEAST_EYE,BEAST_RUBY,BEAST_EMERALD,BEAST_BELLY,BEAST_SAPPHIRE,
        MARE_COAT,MARE_MANE,MARE_SADDLE,MARE_CLOTH,MARE_BONE,MARE_HOOF,MARE_MEDAL,MARE_BRIDLE,
        MOTH_FUR,MOTH_SCALE,MOTH_PLATE,MOTH_EYE,MOTH_PLUME,MOTH_HAIR,MOTH_MOON,MOTH_LEG,
        REEF_CRAB,REEF_SHELL,REEF_ARMOR,REEF_FIN,REEF_CROWN,REEF_CLOTH,REEF_CLAW,REEF_PEARL,
        TREE_BARK,TREE_EMBER,TREE_CHIMNEY,TREE_FIRE,TREE_ROOT,TREE_LICHEN,TREE_COAL,TREE_LEAF,WING;
        final ResourceLocation id=ResourceLocation.fromNamespaceAndPath("marches",
            "entity/legends/tiles/"+name().toLowerCase(java.util.Locale.ROOT));
        boolean luminous(){
            return switch(this){
                case AMBER,LAVA,CRYSTAL,FORGE_FIRE,BEAST_EYE,MOTH_MOON,MOTH_EYE,TREE_FIRE,WIDOW_WATER->true;
                default->false;
            };
        }
    }

    record Point(Vec3 p,float u,float v){}
    record Face(Point a,Point b,Point c,Point d,Vec3 normal,Tile tile,int bone,net.minecraft.world.phys.AABB bounds){
        Face(Point a,Point b,Point c,Point d,Vec3 normal,Tile tile,int bone){
            this(a,b,c,d,normal,tile,bone,new net.minecraft.world.phys.AABB(a.p,b.p)
                .minmax(new net.minecraft.world.phys.AABB(c.p,d.p)).inflate(.00001));
        }
    }
    final List<Face> faces=new ArrayList<>();
    int bone;
    final float heading;
    private static final Map<Integer,SpiritMesh> cache=new java.util.concurrent.ConcurrentHashMap<>();
    static SpiritMesh of(int kind){return cache.computeIfAbsent(kind,SpiritMesh::new);}
    static final float[] SIZE={.184f,.165f,.17f,.24f,.185f,.226f,.17f,.263f,.192f,.194f};
    static int kind(UUID id){return id.equals(Bell.ID)?0:id.equals(MoonRite.ID)?7:Math.max(Resonance.MARKS.indexOf(id),Sanctum.IDS.indexOf(id));}
    static final Vec3 UP=new Vec3(0,1,0),Z=new Vec3(0,0,1);
    interface Surface{Vec3 at(double u,double v);}
    static Vec3 p(double x,double y,double z){return new Vec3(x,y,z);}
    void grid(Tile t,int m,int n,Surface s){
        var row=new Point[m+1];
        for(int j=0;j<=n;j++){
            Point prev=null;
            for(int i=0;i<=m;i++){
                double u=(double)i/m,v=(double)j/n;
                Point a=row[i],b=new Point(s.at(u,v).yRot(heading),(float)u,(float)v);
                if(j>0&&i>0){
                    var normal=b.p.subtract(prev.p).cross(row[i-1].p.subtract(a.p)).normalize();
                    faces.add(new Face(prev,a,b,row[i-1],normal,t,bone));
                }
                row[i]=b;prev=a;
            }
        }
    }
    // Local boxes use half extents. Stepped corners keep large armour readable at a distance.
    void plate(Tile material,double x,double y,double z,double w,double h,double d,double tilt){
        double c=cos(tilt),s=sin(tilt);
        Vec3[] v=new Vec3[8];
        for(int i=0;i<8;i++){
            double a=(i&1)==0?-w:w,b=(i&2)==0?-h:h;
            v[i]=p(x+c*a-s*b,y+s*a+c*b,z+((i&4)==0?-d:d));
        }
        shell(material,v);
    }
    void panel(Tile t,Vec3 a,Vec3 b,Vec3 c,Vec3 d){
        var aa=a.yRot(heading);var bb=b.yRot(heading);var cc=c.yRot(heading);var dd=d.yRot(heading);
        faces.add(new Face(new Point(aa,0,1),new Point(bb,1,1),new Point(cc,1,0),new Point(dd,0,0),
            bb.subtract(aa).cross(dd.subtract(aa)).normalize(),t,bone));
    }
    void shell(Tile t,Vec3[] v){
        panel(t,v[4],v[5],v[7],v[6]);panel(t,v[1],v[0],v[2],v[3]);
        panel(t,v[5],v[1],v[3],v[7]);panel(t,v[0],v[4],v[6],v[2]);
        panel(t,v[6],v[7],v[3],v[2]);panel(t,v[0],v[1],v[5],v[4]);
    }
    void oval(Tile t,double x,double y,double z,double w,double h,double d){
        if(min(w,min(h,d))<1.4){plate(t,x,y,z,w,h,d,0);return;}
        plate(t,x,y,z,w,h*.76,d,0);
        for(int s:new int[]{-1,1})plate(t,x,y+s*h*.88,z,w*.82,h*.12,d*.82,0);
    }
    void rod(Tile t,double x,double y,double z,double r,double X,double Y,double Z1,double R){
        Vec3 a=p(x,y,z),delta=p(X,Y,Z1).subtract(a);
        var axis=delta.normalize();
        Vec3 e=delta.cross(abs(axis.z)>.92?UP:Z).normalize(),f=axis.cross(e);
        Vec3[] points=new Vec3[8];
        for(int i=0;i<8;i++){
            double size=(i<4?r:R)*.88;
            points[i]=(i<4?a:a.add(delta)).add(e.scale((i&1)==0?-size:size)).add(f.scale((i&2)==0?-size:size));
        }
        shell(t,points);
    }
    void seal(Tile metal,Tile light,double x,double y,double z,double r){
        plate(metal,x,y,z,r,r,.48,PI/4);
        plate(CHITIN,x,y,z+.49,r*.76,r*.76,.21,PI/4);
        plate(light,x,y,z+.74,r*.51,r*.51,.1,PI/4);
        plate(metal,x,y,z+.9,r*.2,r*.2,.07,PI/4);
    }
    void halo(Tile rim,Tile glow,double y,double z,double r,int spokes){
        for(int i=0;i<spokes;i++){
            double a=2*PI*i/spokes;
            plate(rim,r*sin(a),y+r*cos(a),z,r*tan(PI/spokes)+.09,.38,.44,-a);
            if(i%2==0)plate(glow,r*sin(a),y+r*cos(a),z+.5,.34,i%4==0?1.45:.72,.16,-a);
        }
    }
    void helm(Tile metal,Tile edge,Tile eyes,double y,double z,double w){
        plate(CHITIN,0,y,z,w*.86,w*.84,w*.55,0);
        plate(metal,0,y+w*.65,z,w,w*.37,w*.72,0);
        for(int s:new int[]{-1,1}){
            plate(edge,s*w*.48,y+w*.31,z+w*.76,w*.55,w*.12,.36,s*.29);
            plate(eyes,s*w*.46,y+w*.05,z+w*.61,w*.24,w*.071,.2,s*.22);
            plate(metal,s*w*.83,y-w*.38,z+w*.48,w*.22,w*.57,w*.29,s*.18);
        }
        plate(edge,0,y-w*.08,z+w*.8,w*.12,w*.69,.27,0);
    }
    void horn(Tile root,Tile tip,int s,double x,double y,double z,double len){
        plate(root,x*s,y,z,len*.22,len*.26,len*.25,s*.27);
        plate(root,(x+len*.38)*s,y+len*.17,z,len*.34,len*.17,len*.18,s*.36);
        plate(tip,(x+len*.7)*s,y+len*.56,z,len*.13,len*.4,len*.14,-s*.21);
        plate(tip,(x+len*.76)*s,y+len,z,len*.075,len*.18,len*.08,-s*.12);
    }
    void path(Tile t,double... a){
        for(int i=4;i<a.length;i+=4)rod(t,a[i-4],a[i-3],a[i-2],a[i-1],a[i],a[i+1],a[i+2],a[i+3]);
    }
    void arch(Tile t,double x,double y,double z,double r,double w){
        grid(t,8,4,(u,v)->p(x+(r+w*cos(v*2*PI))*cos(u*PI),y+(r+w*cos(v*2*PI))*sin(u*PI),z+w*sin(v*2*PI)));
    }
    void stack(double x,double y,double z,double h){
        rod(TREE_CHIMNEY,x,y,z,1.8,x,y+h,z,1.1);
        rod(IRON,x,y+h-.6,z,1.4,x,y+h,z,1.4);
        oval(LAVA,x,y+h-.2,z,1,.25,1);
    }
    void twig(Tile t,double x,double y,double z,int s,double len){
        path(t,x,y,z,len*.12,x+s*len*.55,y+len*.46,z-.5,len*.09,x+s*len,y+len,z,.03);
        rod(t,x+s*len*.55,y+len*.46,z-.5,len*.07,x+s*len*.42,y+len*.98,z+.4,.02);
    }
    void bloom(double x,double y,double z,double size){
        for(int i=0;i<12;i++){
            double a=i*PI/6;
            grid(WIDOW_LILY,4,5,(u,v)->{
                double b=a+.39*(2*u-1)*sin(PI*v),r=size*(.05+v);
                return p(x+r*sin(b),y+size*(v*v*.7+.12*sin(3*a)*v+.15*abs(u-.5)),z+r*cos(b));
            });
            rod(GOLD,x,y,z,size*.018,x+size*.35*sin(a),y+size*.85,z+size*.35*cos(a),size*.035);
        }
    }
    SpiritMesh(int k){
        heading=(float)toRadians(switch(k){case 3->-16;case 5->-22;case 6->-26;case 8->-12;default->0;});
        switch(k){
            case 0->bell();case 1->herald();case 2->water();case 3->bridge();case 4->forge();
            case 5->newt();case 6->horse();case 7->moth();case 8->crab();case 9->tree();
            default->throw new IllegalArgumentException();
        }
        regalia(k);
    }
    void regalia(int kind){
        bone=0;
        switch(kind){
            case 0->{
                helm(KEEPER_MAIL,KEEPER_TRIM,AMBER,35,4,4.3);
                seal(BRONZE,AMBER,0,26,7.6,2.05);
                for(int s:new int[]{-1,1}){
                    horn(IRON,KEEPER_BRONZE,s,4,37,4,6);
                    bone=s*10;
                    for(int i=0;i<3;i++)plate(i==1?KEEPER_TRIM:KEEPER_GAUNTLET,s*(12+i),29-i*2,1,4.5-i*.36,1.65,4,s*.27);
                    plate(KEEPER_MAIL,s*13,17,4,3.8,6,1.5,-s*.3);
                    seal(KEEPER_TRIM,AMBER,s*13,17,6,1.6);
                }
            }
            case 1->{
                halo(GOLD,AMBER,34,1,10,24);
                helm(HERALD_VELVET,GOLD,AMBER,34,9,3.6);
                for(int s:new int[]{-1,1}){
                    for(int i=0;i<4;i++)plate(i==0?GOLD:HERALD_VELVET,s*(5+i),29-1.6*i,9-i,2.8,1.2,1.6,s*.48);
                    horn(HERALD_STUDS,GOLD,s,3,36,9,4);
                }
                seal(GOLD,AMBER,0,27,12,1.8);
            }
            case 2->{
                halo(WIDOW_PETALS,WIDOW_WATER,32,-2,9,16);
                seal(WIDOW_CUFF,CRYSTAL,0,25,5.7,2.1);
                for(int s:new int[]{-1,1}){
                    plate(WIDOW_CUFF,s*2,34,4,2.15,.36,.38,s*.27);
                    plate(CRYSTAL,s*1.45,32.8,4.15,.62,.21,.2,s*.15);
                    for(int i=0;i<4;i++)plate(i%2==0?WIDOW_LILY:WIDOW_PETALS,s*(3+i*1.45),35+i*.65,1,1,3.8-i*.5,1,-s*(.4+.22*i));
                    bone=s*10;plate(WIDOW_CUFF,7*s,22,2,1.55,1.7,1.4,-s*.6);bone=0;
                }
            }
            case 3->{
                // Jaw, double brow, tusks and four independent armoured bridge piers.
                plate(BRIDGE_WALL,0,21,17,8,3.4,4,0);
                plate(CHITIN,0,15,17,6.6,3.1,2.7,0);
                plate(BRIDGE_BLOCK,0,10,18,7,1.8,3.6,0);
                seal(BRIDGE_SPIRAL,AMBER,0,21,22.3,1.7);
                for(int s:new int[]{-1,1}){
                    horn(BRIDGE_CRACK,BRIDGE_MOSS,s,6,23,16,7);
                    plate(AMBER,s*4.8,20,21.4,1.45,.36,.44,s*.17);
                    plate(BRIDGE_ARCH,s*4.8,21.5,21.7,3.6,.8,.6,s*.28);
                    plate(BONE,s*6,15.6,20.5,.7,2.9,.9,-s*.16);
                    for(int i=0;i<3;i++)plate(BONE,s*(1+i*1.5),17.2,20.1,.48,.9+i*.16,.7,0);
                    for(int t:new int[]{-1,1}){
                        bone=s*(t<0?20:22);
                        plate(BRIDGE_ARCH,10*s,8,t*8,3.5,4,3.7,-s*.16);
                        plate(BRIDGE_CRACK,10*s,3,t*8+1,3.7,2.4,4,0);
                        seal(BRIDGE_SPIRAL,AMBER,10*s,8,t*8+4,1.5);
                    }
                    bone=0;
                }
            }
            case 4->{
                helm(FORGE_OXIDE,IRON,FORGE_FIRE,32,6,4.5);
                for(int s:new int[]{-1,1}){
                    horn(FORGE_BRICK,FORGE_OXIDE,s,4,34,6,5);
                    for(int i=0;i<2;i++){
                        bone=s*(10+i);
                        plate(FORGE_OXIDE,s*(10+9*i),8+11*i,11-12*i,4,2,4,s*.2);
                        seal(IRON,FORGE_FIRE,s*(10+9*i),8+11*i,15-12*i,1.65);
                    }
                    bone=0;
                }
                for(int i=-2;i<=2;i++)plate(IRON,i*1.9,22.5,7.8,.4,4.8,.4,0);
            }
            case 5->{
                plate(BEAST_PLATES,0,14,18,6.5,1.5,5,0);
                seal(BEAST_SAPPHIRE,CRYSTAL,0,14,23.4,1.7);
                for(int s:new int[]{-1,1}){
                    plate(BEAST_EYE,4*s,12.1,23.2,1,.5,.3,s*.2);
                    for(int i=0;i<5;i++){
                        plate(i%2==0?BEAST_RUBY:BEAST_EMERALD,s*(6+i*1.55),13+i,14-i,1.1,3.1,.7,-s*(.38+.22*i));
                        plate(BEAST_HORN,s*(1+i),9,22,.34,.9,.6,0);
                    }
                }
            }
            case 6->{
                plate(MARE_BRIDLE,0,32,17,2.85,3,.83,0);
                seal(MARE_MEDAL,AMBER,0,33,18,1.2);
                for(int s:new int[]{-1,1}){
                    plate(MARE_BONE,3*s,36,10,1,3.25,1.4,-s*.25);
                    plate(AMBER,2.35*s,32,18,.63,.25,.35,s*.4);
                    for(int i=0;i<4;i++)plate(i%2==0?MARE_CLOTH:MARE_BRIDLE,5.1*s,23-i*.35,7-4*i,.65,4+i*.55,1.95,s*.09);
                    plate(MARE_SADDLE,4*s,27,-1,1.4,1.6,5,s*.18);
                }
            }
            case 7->{
                halo(MOTH_PLUME,MOTH_MOON,27,-3,7.7,20);
                seal(MOTH_PLATE,MOTH_MOON,0,22,3,1.35);
                for(int s:new int[]{-1,1}){
                    plate(MOTH_PLATE,s*1.65,28,3.2,1.7,.45,.65,s*.3);
                    plate(MOTH_EYE,s*1.34,27,3.8,.63,.27,.23,s*.3);
                    for(int i=0;i<4;i++)plate(MOTH_FUR,s*(2+i*.44),24-i,2,1.1,1.75,.8,-s*.55);
                }
            }
            case 8->{
                seal(REEF_PEARL,CRYSTAL,0,16,12.6,2.5);
                for(int s:new int[]{-1,1}){
                    plate(REEF_ARMOR,7*s,19,9,3.3,3,2,s*.4);
                    plate(CRYSTAL,3*s,19.2,14.35,.72,.21,.2,0);
                    for(int i=0;i<3;i++)plate(REEF_FIN,s*(9+i),21+i*2,4-i,1.25,3,1.6,-s*.42);
                    bone=10*s;
                    for(int j=0;j<3;j++)plate(REEF_PEARL,8*s,11+j,17,1.9,.33,.5,s*.18);
                    bone=0;
                }
            }
            case 9->{
                helm(TREE_COAL,TREE_BARK,TREE_FIRE,32,5,4.8);
                seal(TREE_COAL,TREE_FIRE,0,22,7,3.3);
                for(int s:new int[]{-1,1}){
                    horn(TREE_ROOT,TREE_COAL,s,4,34,5,8);
                    for(int i=0;i<3;i++)plate(TREE_BARK,s*(5.3+i*.55),26-i*2,4,2.8,.85,2.4,s*.52);
                    bone=s*10;
                    for(int i=0;i<4;i++)plate(i==1?TREE_EMBER:TREE_COAL,s*(8+i*1.4),30-i*1.65,-1,4.2-i*.22,1.55,4.4,s*.4);
                    plate(TREE_BARK,14*s,18,1,2.7,5.7,2.7,-s*.26);
                    seal(TREE_COAL,TREE_FIRE,14*s,18,4.2,1.55);
                }
            }
        }
        bone=0;
    }
    void bell(){
        arch(BRIDGE_WALL,0,27,-1,11,3.3);
        arch(MOSS,0,27,-1,14,.6);
        rod(KEEPER_RIBS,0,33,1,4.6,0,36,1,2.4);
        for(int s:new int[]{-1,1}){
            oval(KEEPER_STAR,11*s,29,2,1.8,2,.75);
            oval(KEEPER_GAUNTLET,12*s,8,5,3.1,1.2,3.1);
            rod(KEEPER_BOOT,13*s,11,3,3,14*s,16,0,3.35);
            grid(KEEPER_TABARD,3,7,(u,v)->p(s*(12+u*3),30-14*v,-5+sin(v*8)));
            rod(OAK,10*s,29,-2,1,5*s,35,-1,.85);
            for(int i=0;i<4;i++)oval(STONE,s*10,30+i*1.3,-1,2.5,1,2.7);
        }
        oval(BELL,0,38,2,1.6,1.8,.65);
        for(int n=-2;n<=2;n++){
            double y=43-n*n*1.35;
            arch(BRIDGE_BLOCK,n*3,y,-1,1.5,.48);
            rod(BRIDGE_WALL,n*3+1.5,y,-1,.58,n*3+1.5,y-6,-1,.68);
        }
        grid(KEEPER_BRONZE,12,8,(u,v)->{
            double a=2*PI*u-PI,r=4.9+3.9*pow(v,4)+.6*cos(8*PI*v)*pow(v,4);
            return p(r*sin(a),34-v*14+1.6*cos(a),1+r*cos(a));
        });
        for(int s:new int[]{-1,1}){
            bone=10*s;
            path(BRIDGE_BLOCK,10*s,30,-1,3.8,14*s,20,-3,3.1,12*s,7,6,2.65);
            oval(KEEPER_MAIL,14*s,20,-3,3.4,3.6,3.4);
            oval(HERALD_STAFF,12*s,6,6,4,3,3);
            for(int i=-2;i<=2;i++){
                double x=12*s+1.5*i;
                path(HERALD_STAFF,x,6,7,.93,x+i*.54,4,10-abs(i),.81,x+i,0,11-abs(i),.56);
                oval(KEEPER_TRIM,x+i*.54,4,10-abs(i),.93,.8,.91);
            }
            for(int i=0;i<5;i++)oval(HERALD_CORD,s*(12.3+i*.12),8+i*.65,5.4-i*.45,3,.5,3);
            for(int i=0;i<8;i++)rod(BRIDGE_MOSS,s*(7+i),31-i*.53,1,.46,s*(7+i),25-i*.54-5*sin(i),1,.04);
            for(int i=0;i<19;i++){
                double x=s*(10.7-2.4*sin(i*.17)),y=7+i*.91;
                oval(BRONZE,x,y,5-i*.26,i%2==0?.45:.19,.63,i%2==0?.19:.45);
            }
        }
        bone=3;
        rod(BRONZE,0,30,1,.44,0,15,1,.52);
        oval(AMBER,0,14,1,2.35,2.35,2.35);
        for(int i=0;i<8;i++)oval(GOLD,0,16+i*.94,1,.77,.39,.75);
    }
    void herald(){
        for(int index=0;index<22;index++){
            int n=index;
            double a=n*2.4;
            bone=(n%2==0?-1:1)*(30+n);
            grid(n%3==0?HERALD_HEM:HERALD_LINEN,4,18,(u,v)->{
                double r=2+v*(6+n%5)+sin(v*9+a),b=a+u*.64+v*2;
                return p(r*sin(b)+sin(8*v)*2,35-v*(25+n%10),r*cos(b));
            });
        }

        bone=0;
        grid(GOLD,36,5,(u,v)->p((5+.19*cos(2*PI*v))*sin(2*PI*u),39+(5+.19*cos(2*PI*v))*cos(2*PI*u),.19*sin(2*PI*v)));
        for(int i=0;i<18;i++)rod(GOLD,5*sin(i*PI/9),39+5*cos(i*PI/9),0,.12,6*sin(i*PI/9),39+6*cos(i*PI/9),0,.02);
        oval(HERALD_GLOVE,-9,26,5,1.1,1.7,1.25);
        oval(HERALD_STUDS,0,34,4,3,.6,2);
        grid(RAVEN,6,6,(u,v)->p(-2+u*6,30-7*v,-8+.5*sin(u*6)));
        rod(HERALD_STAFF,-9,3,5,.36,-9,40,5,.32);
        grid(HERALD_TREE,12,14,(u,v)->p(-9+u*(12-v*3)+v*5,36-v*19-u*4,7+v*5+sin(9*u+v*2)));
        for(int n=0;n<12;n++){
            int i=n;
            grid(HERALD_LINEN,12,3,(u,v)->p(-11+u*(19+i*.45),29-i*1.45+3*sin(u*7+i*.75)-u*7+v*(2-u*2),9-7*u+i%3));
        }
        for(int i=0;i<8;i++){
            int a=i;
            grid(HERALD_LINEN,16,2,(u,v)->p(-8+u*(18+a),37-a*3+sin(9*u+a)-u*6+v*1.2,6+a%3-u*5));
        }
    }
    void water(){
        oval(WIDOW_HAIR,0,32,-1,4,6,4);
        grid(WIDOW_FACE,14,9,(u,v)->p(3.2*sin(PI*(u-.5)),36-v*7,1+3*sin(PI*u)*(.8+.2*sin(v*PI))));
        bloom(0,35,0,8);
        for(int s:new int[]{-1,1}){
            oval(LILY,s*3.6,26,2.3,1.3,1.35,1.4);
            for(int n=0;n<5;n++)rod(BROCADE,s*(3+n*.56),30-n,1,.4,s*(8+n),7,0,.1);
        }
        oval(WIDOW_SILK,0,24,0,5,7,4);
        for(int i=0;i<38;i++){
            double a=i*2.4;
            grid(i%3==0?WIDOW_WATER:WIDOW_LILY,2,16,(u,v)->{
                double r=4+11*v*v+.68*sin(15*v+a),b=a+.11*u+.09*sin(8*v+a);
                return p(r*sin(b),(27+2*sin(a))*(1-v),r*cos(b));
            });
            if(i%4==0)oval(MOSS,sin(a)*10,9+i%6,cos(a)*10,2,.35,2);
        }
        for(int n=0;n<28;n++){
            double a=n*2.4;
            grid(n%3==0?WIDOW_WATER:n%3==1?WIDOW_HEM:WIDOW_HAIR,5,20,(u,v)->{
                double r=3+10*v*v+sin(v*13+a)*v*1.4,b=a+u*.54;
                return p(r*sin(b),27*(1-v),r*cos(b));
            });
            if(n%4==0)bloom(12*sin(a),.6,12*cos(a),2);
        }
        for(int s:new int[]{-1,1}){
            bone=10*s;
            path(WIDOW_PETALS,3*s,27,0,1.8,6*s,22,1,1,9*s,21,4,.7);
            oval(WIDOW_CUFF,s*9,21,4,1,1,1);
            for(int n=0;n<6;n++)rod(WIDOW_WATER,s*9+n*.3,21,4,.16,s*11+n*.3,0,4+n*.32,.1);
        }
    }
    void bridge(){
        for(int s:new int[]{-1,1}){
            for(int t:new int[]{-1,1}){
                bone=s*(t<0?20:22);
                path(BRIDGE_CRACK,s*6,18,t*8,3.7,s*11,10,t*6,2.7,s*9,3,t*9,2.2);
                oval(BRIDGE_SPIRAL,s*11,10,t*6,3,3,3);
                for(int n=-2;n<=2;n++)rod(BRIDGE_BLOCK,s*9+n,4,t*9,1,s*9+n*1.7,0,t*9+3,.74);
            }
            bone=0;
            for(int i=-1;i<=1;i++){
                double z=i*9;
                grid(BRIDGE_WALL,14,6,(u,v)->p(s*(4.5+cos(2*PI*v)),23+(8+sin(2*PI*v))*sin(u*PI),z+(4.5+sin(2*PI*v))*cos(u*PI)));
                rod(BRIDGE_BLOCK,s*4.5,21,z-4.5,1.7,s*4.5,25,z-4.5,1.3);
            }
            rod(BRIDGE_WALL,s*4.5,31,-14,1.1,s*4.5,31,14,1.1);
            for(int i=0;i<10;i++)rod(BRIDGE_BLOCK,s*4.5,31,3*i-13,.6,s*4.5,33,3*i-13,.5);
            for(int i=0;i<20;i++)rod(BRIDGE_MOSS,s*6,22,i-10,.54,s*6,16+4*sin(i),i-10,.06);
            path(BRIDGE_ALGAE,s*4,19,8,3,s*5,11,14,2,s*3,9,20,1);
            for(int n=0;n<11;n++)rod(BONE,s*5,18,10+n,.55,s*5,15+sin(n),10+n,.02);
            oval(AMBER,s*6,21,13,1,.75,1);
        }
        oval(BRIDGE_CRACK,0,19,0,8,5,15);
        arch(BRIDGE_ARCH,0,22,9,4,.85);
        oval(BRIDGE,0,21,-14,4,3,1);
        for(int i=-3;i<=3;i++)rod(BRIDGE_GATE,i*1.3,19,16,.41,i*1.3,15,16,.12);
        oval(BRIDGE_ALGAE,0,20,14,6,3,8);
        oval(BRIDGE_BLOCK,0,9,19,4,1.1,2);
    }
    void forge(){
        oval(TREE_EMBER,0,23,0,10,12,7);
        grid(FORGE_FIRE,10,4,(u,v)->p(9*u-4.5,27-9*v,7.2-3*pow(u-.5,2)));
        for(int s:new int[]{-1,1}){
            bone=0;
            stack(4*s,31,-2,10+s);
            path(TREE_COAL,s*4,17,0,5,s*7,8,4,4,s*8,1,2,3.6);
            oval(TREE_EMBER,s*8,1.6,4,5,2,5);
            for(int i=0;i<2;i++){
                bone=s*(10+i);
                int x=10+i*9,y=5+i*11,z=11-i*12;
                path(TREE_EMBER,s*7,21+i*8,0,4.2,s*(12+i*5),15+i*10,3-i*7,3,s*x,y,z,2.3);
                oval(FORGE_JOINT,s*(12+i*5),15+i*10,3-i*7,3,3,3);
                oval(TREE_COAL,s*x,y,z,3.7,3,3);
                for(int a=-2;a<=2;a++)rod(TREE_EMBER,s*x+a,y,z+1,1,s*x+a*1.8,y-5,z+4,.5);
                for(int n=0;n<8;n++)oval(IRON,s*(x+n*.3),y+3+n*.6,z+2,.54,.78,.55);
            }
        }
        bone=0;
        stack(0,31,-4,12);
        rod(FORGE_BRICK,0,35,-4,2.5,0,41,-4,1.9);
        oval(FORGE_BELT,0,16,0,9,1.4,6.7);
        oval(FURNACE,0,30,5,3.3,3,1);
        grid(FORGE_APRON,6,5,(u,v)->p((u-.5)*6,16-v*8,6.6+.4*sin(u*6)));
        for(int s:new int[]{-1,1}){
            bone=0;
            oval(FORGE_OXIDE,s*8,26,0,4,4,4);
            oval(FORGE_PEAK,s*9,27,3.5,2,2,.6);
            bone=10*s;
            for(int i=-2;i<=2;i++)oval(FORGE_FINGERS,s*10+i,5,12,1,1.6,1.5);
        }
    }
    void newt(){
        grid(BEAST_SCALE,24,48,(u,v)->{
            double a=2*PI*u,r=5.7*pow(1-v,.58);
            return p(10*sin(6*v)+r*cos(a),11+6*sin(v*4)+r*sin(a),15-39*v);
        });
        oval(BEAST_SCALE,0,11,16,6.8,4,7);
        for(int i=0;i<8;i++)rod(i%2==0?DIAMOND:BEAST_SAPPHIRE,10*sin(i*.38),16+6*sin(i*.25),15-2.4*i,1.35,10*sin(i*.38),20+6*sin(i*.25),14-2.4*i,.05);
        oval(BEAST_BELLY,0,9,20,5.5,1.6,4);
        for(int s:new int[]{-1,1}){
            bone=0;
            oval(BEAST_EYE,s*4.8,12,20,1.55,1.55,1.55);
            for(int n=0;n<6;n++){
                double x=s*(10+n),y=12+n*2;
                path(CRIMSON,s*4,12,13,.65,x,y,12,.31,x+s*2,y+3,12,.02);
                for(int i=0;i<8;i++)rod(HERALD_VELVET,s*(5+i*.7),12+i*n*.18,13,.18,s*(6+i*.85),14+i*n*.18,13,.01);
            }
            for(int n=0;n<10;n++){
                double x=10*sin(n*.38)+s*3,y=15+6*sin(n*.25),z=15-2.4*n;
                twig(BEAST_HORN,x,y,z,s,3+n%5);
                rod(n%2==0?BEAST_RUBY:BEAST_EMERALD,x,y,z,1.25,x,y+4,z-1,.05);
            }
            for(int i=0;i<2;i++){
                bone=s*(20+i*2);
                double x=i==0?9:-3,z=i==0?8:-8;
                path(BEAST_PLATES,x,14,z,3,x+s*7,7,z-3,2,x+s*8,1,z,1);
                for(int n=-2;n<=2;n++)rod(BEAST_SCALE,x+8*s,1,z,.55,x+8*s+n*1.5,0,z+3,.15);
            }
        }
    }
    void horse(){
        oval(MARE_COAT,0,21,0,5,5.6,12);
        oval(MARE_SADDLE,0,26,-1,5.2,1.7,6);
        path(MARE_COAT,0,22,7,5,0,34,12,3.7,0,32,17,2.6,0,28,19,1.7);
        for(int s:new int[]{-1,1}){
            bone=0;
            rod(MARE_BONE,1.9*s,34,12,1.2,2.6*s,40,11,.02);
            path(BONE,s,35,14,.8,s*2.2,32,17,.55,s,28,20,.27);
            oval(AMBER,2.4*s,33,16,.57,.6,.65);
            for(int n=0;n<6;n++)path(BONE,s,26,n*2-3,.55,5.3*s,22,n*2-3,.67,3*s,16,n*2-2,.32);
            for(int t:new int[]{-1,1}){
                bone=s*(t<0?20:22);
                double x=s*3,z=t*8,h=t==1&&s==1?5:0;
                path(MARE_BONE,x,21,z,2.15,x,11+h,z+3*t,1.3,x,4+h,z-1,.85,x,2+h,z+1,1);
                oval(MARE_HOOF,x,1.5+h,z+1,1.65,1.6,2);
            }
            for(int n=0;n<15;n++){
                bone=s*(30+n);
                int i=n;
                grid(n%2==0?MARE_MANE:MOTH_FUR,2,10,(u,v)->p(s*(1+i*.25+u*(1-v)*1.8+2*v+sin(v*6)),37-i*.44-5*v+sin(9*v+i),12-i*.32-19*v));
                grid(FEATHER,2,10,(u,v)->p(s*(1+sin(i)+u+2*v),22-v*(13+4*sin(i)),-10-i*.4-8*v+sin(7*v)));
            }
        }
        bone=0;
        oval(MARE_MEDAL,0,22,12,1.8,1.8,.6);
        for(int s:new int[]{-1,1}){
            grid(MARE_CLOTH,8,8,(u,v)->p(s*(5.3+.4*sin(8*u)+v),26-v*9,2-u*8));
            oval(HORSE,s*5.7,24,-2,.46,1,1);
        }
        grid(MARE_BRIDLE,8,6,(u,v)->p((u-.5)*4,35-v*6,16+4*v));
    }
    static float angle(int bone,float t){
        return (float)(bone==3?.19*sin(t*PI/30):bone*(.21+.57*sin(t*PI/50)));
    }
    void moth(){
        oval(MOTH_FUR,0,22,0,2.5,6,2.4);
        oval(MOTH_MOON,0,23,2.2,1.35,1.3,.57);
        for(int i=0;i<6;i++)oval(i%2==0?MOTH_PLATE:MOTH_SCALE,0,19-i*1.45,0,2-i*.24,1.16,1.9-i*.23);
        for(int s:new int[]{-1,1}){
            oval(MOTH_EYE,1.5*s,27,3.25,.56,.8,.42);
            for(int i=0;i<3;i++){
                path(MOTH_LEG,1.8*s,23-i,0,.3,5*s,20-i*2,2,.25,(4+i)*s,16-i*2,3,.11);
                rod(i%2==0?FUR:MOTH_HAIR,s,25,1,.75,(3+i)*s,19-i,2,.03);
            }
            oval(CRYSTAL,s*1.6,27,3.62,.16,.23,.18);
        }
        oval(WIDOW_LILY,0,27,1,2.4,2.45,2.2);
        for(int s:new int[]{-1,1}){
            bone=0;oval(CHITIN,s*1.4,27,2.8,.74,1,.47);
            for(int n=0;n<18;n++){
                double x=s*(1+.44*n),y=28+n*.46;
                rod(GOLD,x,y,1,.13,x+.46*s,y+.49,1,.12);
                rod(MOTH_PLUME,x,y,1,.12,x+.29*s,y+1.7,1,.01);
                rod(MOTH_PLUME,x,y,1,.12,x+1.75*s,y+.2,1,.01);
            }
            for(int i=0;i<7;i++){
                int n=i;
                grid(i%2==0?MOTH_FUR:WIDOW_LILY,3,14,(u,v)->p(s*(.5+u*(1-v)*1.3+v*(2+n)+sin(v*7+n)),24-v*(18+n%4),1+sin(n+v*5)));
            }
            bone=s;
            grid(WING,20,16,(u,v)->p(s*(1+23*u),24+15*(1-2*v),-1-3*sin(u*PI)-v*u));
        }
    }
    void crab(){
        for(int strip=0;strip<18;strip++){
            int i=strip;
            grid(i%3==1?REEF_PEARL:REEF_SHELL,9,16,(u,v)->{
                double t=(u+i)/18,a=t*PI*5,r=10*pow(1-t,.8),b=v*2*PI;
                double w=(6-3.6*t)*(1+.045*sin(21*a)+.032*cos(9*b));
                return p((r+w*cos(b))*cos(a)+10*t-2,18+21*t+w*sin(b),(r+w*cos(b))*sin(a)-6*t);
            });
            double h=i/18.,a=h*PI*5,r=10*pow(1-h,.8)+5-3*h;
            for(int n=0;n<3;n++)oval(REEF_SHELL,r*cos(a)+10*h-2+n*.51,19+21*h+n*.6,r*sin(a)-6*h,1.1,.9,1.3);
        }
        for(int s:new int[]{-1,1})for(int i=0;i<7;i++){
            twig(BONE,s*(11-i*.92),21+2*i,3+i*.24,s,5+i%4);
            rod(REEF_CRAB,s*5,18,12,.22,s*(8+i),22+i,14,.045);
        }
        oval(REEF_SHELL,0,19,-1,10,10,10);
        oval(NAUTILUS,8,38,-6,3.2,3,3);
        for(int n=0;n<10;n++){
            double a=n*PI/5;
            oval(n%2==0?SHELL:REEF_FIN,10*sin(a),17,10*cos(a),2.4,1.3,2.4);
            rod(REEF_CLOTH,10*sin(a),18,10*cos(a),.5,12*sin(a),11,12*cos(a),.12);
            twig(REEF_CROWN,7*sin(a),26,7*cos(a),n%2==0?-1:1,4);
        }
        oval(REEF_ARMOR,0,14,7,6,5,5);
        for(int s:new int[]{-1,1}){
            for(int n=0;n<4;n++){
                bone=s*(20+n);
                double z=n*5-9;
                path(REEF_CRAB,5*s,14,z,2.2,s*(14+n),12,z+3,1.55,s*(15+n),0,z+5,.12);
                bone=0;
                twig(BONE,s*(6-n),22+n*3,-2+n,s,7+n%2);
            }
            rod(REEF_CLAW,2*s,14,10,.65,3*s,19,13,.48);
            oval(REEF_PEARL,3*s,19,13,1.2,1.2,1.2);
            rod(BRONZE,2*s,15,10,.19,13*s,22,16,.05);
            bone=10*s;
            double r=s<0?6:2.5;
            oval(REEF_CRAB,8*s,11,12,r,r,5);
            for(int n:new int[]{-1,1})path(REEF_CLAW,8*s+n*r*.5,11,13,r*.48,8*s+n*r,6,16,r*.37,8*s+n*r*.5,2,17,.05);
        }
    }
    void tree(){
        path(TREE_BARK,0,12,0,5,1,26,0,6,-1,34,-1,3.7);
        grid(TREE_FIRE,10,10,(u,v)->p(10*u-4,30-12*v,6.2-5*pow(u-.5,2)));
        for(int s:new int[]{-1,1}){
            path(TREE_ROOT,s*2,18,0,4,s*6,10,1,3,s*7,3,0,2.5);
            for(int n=0;n<10;n++)rod(TREE_ROOT,7*s,6,0,1.6,7*s+6*sin(n),0,6*cos(n),.13);
            bone=10*s;
            path(TREE_BARK,2*s,30,0,3.5,12*s,25,-2,2,15*s,14,2,1.35);
            for(int n=-2;n<=2;n++)path(TREE_COAL,15*s,15,2,.6,15*s+n,11,4,.45,15*s+n*1.4,7,5,.06);
            bone=0;
            for(int n=0;n<4;n++){
                path(TREE_BARK,s*3,28,-1,1.5,s*(10+n),33+n,-1,.8,s*(21-n*3),34+n*2,-1,.14);
                twig(TREE_COAL,(17-n*2)*s,34+n*2,-1,s,4+n%2);
                rod(TREE_LICHEN,s*(7+2*n),31+n,0,.36,s*(7+2*n),23+2*n,0,.07);
                path(TREE_ROOT,4*s,29,5,.67,s*(1+n),23,6.5,.48,3*s,17,5,.3);
            }
            stack(3*s,31,0,11+s*2);
        }
        stack(0,31,-2,14);
        oval(ROOT,0,30,5,2,2,1);
        for(int s:new int[]{-1,1})for(int i=0;i<5;i++)oval(TREE_LEAF,s*(6+i*1.5),29+i*.84,0,1.5,1,1);
    }
}
