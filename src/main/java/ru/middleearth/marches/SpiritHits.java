package ru.middleearth.marches;

import java.util.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import static ru.middleearth.marches.SpiritMesh.*;
import static java.lang.Math.*;

/** Narrow phase for vanilla entity picking and projectile segment clipping. */
final class SpiritHits extends AABB {
    private final Entity owner;
    private final int kind;
    private final AABB original;
    private static final byte[] mask=readMask();
    private static byte[] readMask(){
        try(var in=SpiritHits.class.getResourceAsStream("/marches/moonwing.mask")){
            byte[] bytes=Objects.requireNonNull(in).readAllBytes();
            if(bytes.length!=2048)throw new IllegalStateException("Invalid moth mask");
            return bytes;
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }
    private SpiritHits(Entity e,int k,AABB body){
        super(e.getX()-radius(k),e.getY(),e.getZ()-radius(k),e.getX()+radius(k),e.getY()+height(k),e.getZ()+radius(k));
        owner=e;kind=k;original=body;
    }
    private static double radius(int k){return SIZE[k]*switch(k){case 0->27;case 7->30;default->34;};}
    private static double height(int k){return SIZE[k]*switch(k){case 7->44;case 3->38;default->51;};}
    static void before(EntityTickEvent.Pre e){
        if(e.getEntity().getBoundingBox() instanceof SpiritHits b){
            b.owner.setBoundingBox(b.original);
            if(b.owner instanceof net.minecraft.world.entity.animal.IronGolem m&&m.level() instanceof net.minecraft.server.level.ServerLevel)
                Hunt.walk(m,b.kind);
        }
    }
    static void after(EntityTickEvent.Post event){
        var e=event.getEntity();
        if(!(e instanceof net.minecraft.world.entity.animal.IronGolem||e instanceof net.minecraft.world.entity.decoration.ArmorStand))return;
        int k=kind(e.getUUID());
        if(k>=0&&e.isAlive()&&!(e.getBoundingBox() instanceof SpiritHits)){
            e.setBoundingBox(new SpiritHits(e,k,e.getBoundingBox()));
        }
    }
    @Override public AABB inflate(double margin){return this;}
    @Override public boolean contains(Vec3 point){return false;}
    @Override public Optional<Vec3> clip(Vec3 a,Vec3 b){
        float yaw=(float)toRadians(owner.getYRot());
        Vec3 from=a.subtract(owner.position()).yRot(yaw).scale(1/SIZE[kind]);
        Vec3 to=b.subtract(owner.position()).yRot(yaw).scale(1/SIZE[kind]);
        double hit=trace(kind,from,to,SpiritMotion.pose(owner,kind,0));
        return hit>1?Optional.empty():Optional.of(a.lerp(b,hit));
    }
    private static Vec3 transform(org.joml.Matrix4f m,Vec3 p){
        var v=m.transformPosition(new org.joml.Vector3f((float)p.x,(float)p.y,(float)p.z));
        return new Vec3(v.x,v.y,v.z);
    }
    static double trace(int kind,Vec3 start,Vec3 end,SpiritMotion pose){
        double best=2;
        Vec3 origin=start,delta=end.subtract(start);
        AABB bounds=new AABB(start,end);
        int bone=Integer.MIN_VALUE;
        for(var f:SpiritMesh.of(kind).faces){
            if(f.bone()!=bone){
                bone=f.bone();
                var inv=pose.matrix(bone).invert();
                origin=transform(inv,start);delta=transform(inv,end).subtract(origin);
                bounds=new AABB(origin,origin.add(delta));
            }
            if(!bounds.intersects(f.bounds()))continue;
            boolean wing=f.tile()==Tile.WING;
            best=Math.min(best,triangle(origin,delta,f.a(),f.b(),f.c(),wing));
            best=Math.min(best,triangle(origin,delta,f.a(),f.c(),f.d(),wing));
        }
        return best;
    }
    private static double triangle(Vec3 o,Vec3 d,Point a,Point b,Point c,boolean wing){
        Vec3 ab=b.p().subtract(a.p()),ac=c.p().subtract(a.p()),h=d.cross(ac);
        double det=ab.dot(h);
        if(abs(det)<1e-9)return 2;
        Vec3 offset=o.subtract(a.p());
        double u=offset.dot(h)/det;
        if(u<0||u>1)return 2;
        Vec3 q=offset.cross(ab);
        double v=d.dot(q)/det;
        if(v<0||u+v>1)return 2;
        double t=ac.dot(q)/det;
        if(t<0||t>1)return 2;
        if(wing){
            int x=pixel(a.u(),b.u(),c.u(),u,v),y=pixel(a.v(),b.v(),c.v(),u,v);
            if((mask[y*16+x/8]&(1<<(x%8)))==0)return 2;
        }
        return t;
    }
    private static int pixel(float a,float b,float c,double u,double v){
        return Math.min(127,Math.max(0,(int)(128*(a+(b-a)*u+(c-a)*v))));
    }
}
