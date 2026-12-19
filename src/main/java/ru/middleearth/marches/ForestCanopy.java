package ru.middleearth.marches;

import net.minecraft.world.level.block.*;
import static net.minecraft.world.level.block.Blocks.*;
import static ru.middleearth.marches.ForestPlan.*;
import static ru.middleearth.marches.GondorFeature.Column;

/** A tree writes only the part of its silhouette in the current decorating chunk. */
final class ForestCanopy {
    private static Grove grove(String zone){
        return switch(zone){
            case "mirkwood" -> Grove.DARK;
            case "fangorn" -> Grove.ANCIENT;
            case "lorien" -> Grove.GOLD;
            case "shire" -> Grove.ORCHARD;
            case "rohan" -> Grove.OPEN;
            default -> Grove.PLAIN;
        };
    }
    record Root(Tree tree,int y) {}
    static java.util.List<Root> candidates(GondorPlan plan,int x0,int z0,ArdaRelief relief){
        var trees=new java.util.ArrayList<Root>();
        for(int x=x0-REACH;x<=x0+15+REACH;x++)for(int z=z0-REACH;z<=z0+15+REACH;z++){
            if(plan.noise(x,z,65536)>=2700||Math.max(Math.abs(x),Math.abs(z))<202)continue;
            String zone=Westlands.zone(x,z);
            if(zone.equals("harad")||zone.equals("mordor")||zone.equals("forochel"))continue;
            var tree=ForestPlan.at(plan,x,z,grove(zone));
            if(tree==null)continue;
            int h=relief.height(x,z,true);
            int ramp=Westlands.adit(x,z,h);
            if(h<72||h>119||ramp>0&&ramp<=h&&ramp+4>=h||ArdaHomes.plot(x,z,plan,relief)!=null)continue;
            trees.add(new Root(tree,h));
        }
        return trees;
    }

    static void paint(Column c,GondorPlan p,int h,java.util.List<Root> trees){
        int x=c.x(),z=c.z();
        Tree trunk=null;
        int woodTop=0;
        for(var root:trees){
            var t=root.tree();
            int dx=x-t.x(),dz=z-t.z();
            if(Math.abs(dx)>REACH||Math.abs(dz)>REACH)continue;
            int r=t.radius(),dist=dx*dx+dz*dz;
            if(dist>(r+3)*(r+3))continue;
            int base=root.y(),top=base+t.height();
            boolean gold=t.grove()==Grove.GOLD,dark=t.grove()==Grove.DARK;
            if(dist==0||t.height()>=14&&dist<=1&&Math.abs(h-base)<=2){
                trunk=t;woodTop=top-(dist==0?0:4);
            }
            var leaves=(gold?OAK_LEAVES:dark?DARK_OAK_LEAVES:t.grove()==Grove.ANCIENT?SPRUCE_LEAVES:OAK_LEAVES)
                .defaultBlockState().setValue(LeavesBlock.PERSISTENT,true);
            for(int k=0;k<t.arms();k++){
                double angle=Math.toRadians(t.rotation()+k*137.5);
                double arm=k==0?0:r*.72;
                double u=dx-arm*Math.cos(angle),v=dz-arm*Math.sin(angle);
                int mid=top-(k==0?0:1+k%3);
                double width=k==0?r*.88:r*.71;
                double q=1-(u*u+v*v)/(width*width);
                if(q<=0)continue;
                int depth=(int)Math.round(Math.sqrt(q)*width*(gold?.67:.91));
                for(int y=Math.max(h+1,mid-depth);y<=mid+depth;y++)c.put(y,leaves);
            }
        }
        if(trunk!=null){
            Block log=switch(trunk.grove()){case GOLD->BIRCH_LOG;case DARK,ANCIENT->DARK_OAK_LOG;default->OAK_LOG;};
            for(int y=h+1;y<=woodTop;y++)c.put(y,log);
        }
    }
}
