package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import static ru.middleearth.marches.RedBook.Site;

/** Only run at acceptance. A bounded walk over loaded ground keeps both clues on the same route. */
final class BookTrail {
    private record Step(BlockPos pos,Step parent,int distance){}
    private static boolean safe(ServerLevel l,BlockPos pos){
        if(!l.hasChunkAt(pos)||!l.getWorldBorder().isWithinBounds(pos))return false;
        var floor=pos.below();
        if(!l.getBlockState(floor).isFaceSturdy(l,floor,Direction.UP))return false;
        return l.getBlockState(pos).isAir()&&l.getBlockState(pos.above()).isAir();
    }
    static Site[] find(ServerPlayer p){
        var level=p.serverLevel();
        BlockPos origin=p.blockPosition();
        var todo=new ArrayDeque<Step>();
        var seen=new HashSet<BlockPos>();
        todo.add(new Step(origin,null,0));seen.add(origin);
        Step best=null;
        double far=0;
        while(!todo.isEmpty()&&seen.size()<3600){
            var s=todo.removeFirst();
            double d=s.pos.distSqr(origin);
            if(d>far){best=s;far=d;}
            if(far>=32*32)break;
            for(var dir:Direction.Plane.HORIZONTAL){
                var next=s.pos.relative(dir);
                if(seen.contains(next))continue;
                if(!safe(level,next)){
                    if(safe(level,next.above())&&level.getBlockState(s.pos.above(2)).isAir())next=next.above();
                    else if(safe(level,next.below())&&level.getBlockState(next.above()).isAir())next=next.below();
                    else continue;
                }
                if(seen.add(next))todo.addLast(new Step(next,s,s.distance+1));
            }
        }
        Realm.require(best!=null&&far>=18*18,"Выйдите на открытую улицу у рынка и повторите поиск.");
        Step middle=best;
        while(middle.parent!=null&&middle.pos.distSqr(origin)>far/4)middle=middle.parent;
        return new Site[]{site(middle.pos),site(best.pos)};
    }
    private static Site site(BlockPos p){return new Site(p.getX(),p.getY(),p.getZ());}
}
