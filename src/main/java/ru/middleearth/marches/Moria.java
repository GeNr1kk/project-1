package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.minecraft.world.phys.AABB;
import static ru.middleearth.marches.Realm.require;

/** Two independent gate economies. The original waypoints and caravan endpoints stay outside. */
enum Moria {
    WEST("west_gate",41536,117,18368,41702,18380,0,1,"Западные врата"),
    EAST("dimrill_dale",47040,81,17216,46518,17728,-1,0,"Долина Тусклых Струй");

    final String id,label;
    final BlockPos gate,landing;
    final int dx,dz;
    Moria(String id,int x,int y,int z,int hallX,int hallZ,int dx,int dz,String label){
        this.id=id;this.label=label;gate=new BlockPos(x,y,z);
        landing=new BlockPos(hallX,88,hallZ);this.dx=dx;this.dz=dz;
    }
    static Moria of(String id){
        return WEST.id.equals(id)?WEST:EAST.id.equals(id)?EAST:null;
    }
    BlockPos lane(int along,int across){
        return landing.offset(along*dx+across*dz,0,along*dz-across*dx);
    }
    BlockPos market(){return lane(12,1);}
    boolean inside(ServerPlayer p){
        return Math.abs(p.getY()-landing.getY())<=5 && landing.distToCenterSqr(p.position())<=56*56;
    }
    static boolean nearMarket(int x,int z){
        for(var route:values())if(Math.hypot(x-route.landing.getX(),z-route.landing.getZ())<22)return true;
        return false;
    }
    static BlockPos street(ServerLevel level,int x,int z,int playerY){
        for(int y:new int[]{88,63,38,15}){
            if(Math.abs(playerY-y)>5)continue;
            if(y==88&&nearMarket(x,z))return null;
            for(int dx:new int[]{0,-3,3,-6,6}){
                var pos=new BlockPos(x+dx,y,z);
                if(floor(level,pos))return pos;
            }
        }
        return null;
    }
    static boolean floor(ServerLevel l,BlockPos pos){
        if(!l.hasChunkAt(pos))return false;
        var state=l.getBlockState(pos.below());
        var name=BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return name.getNamespace().equals("lotr") && name.getPath().startsWith("dwarven_")
            && safe(l,pos);
    }
    private static boolean safe(ServerLevel l,BlockPos pos){
        return l.getWorldBorder().isWithinBounds(pos) && l.getBlockState(pos.below()).isFaceSturdy(l,pos.below(),Direction.UP)
            && l.getFluidState(pos.below()).isEmpty() && l.getBlockState(pos).isAir() && l.getBlockState(pos.above()).isAir();
    }
    private static void actor(Map<String,Scenery.Actor> actors,String key,String type,String name,BlockPos at,String town){
        actors.put("mar_"+key,new Scenery.Actor("mar_"+key,"lotr:"+type,name,at.getX(),at.getZ(),"marches_town_"+town,at));
    }
    void populate(ServerLevel level,Marches.Ledger data,Map<String,Scenery.Actor> actors,boolean millenaire){
        boolean outside=false,hall=false;
        for(var player:level.players()){
            outside|=gate.distToCenterSqr(player.position())<80*80;
            hall|=inside(player);
        }
        if(!outside&&!hall)return;
        var site=SettlementAtlas.index().byId().get(id);
        SettlementAtlas.register(site,data);
        var town=data.realm.towns.get(id);
        if(outside){
            BlockPos guide=gate.offset(this==WEST?2:-2,0,0);
            if(level.hasChunkAt(guide)&&safe(level,guide))
                actor(actors,"guide_in_"+id,"blue_dwarf_miner","Проводник в Морию",guide,id);
        }
        if(!hall||!floor(level,landing))return;
        BlockPos market=market();
        if(floor(level,market)){
            var place=new Realm.Place(market.getX(),market.getY(),market.getZ());
            if(!place.equals(town.meeting)){
                town.meeting=place;town.linked=false;data.setDirty();
            }
            if(millenaire&&!town.linked)AtlasVillages.sync(level,town);
            actor(actors,"merchant_"+id,"blue_dwarf_smith","Купец Мории",market,id);
        }
        actor(actors,"guide_out_"+id,"blue_dwarf_miner","Проводник к выходу",lane(-2,-2),id);
        actor(actors,"leader_"+id,"blue_dwarf_warrior","Наместник · "+label,lane(14,-2),id);
        for(int i=0;i<town.residents.size();i++){
            var v=town.residents.get(i);
            if(!v.employer.isEmpty()||Restoration.managed(v))continue;
            int along=2+3*(i%4);
            int side=i%2==0?1:-1;
            if((data.realm.hour+v.home)%24>=12)along++;
            actor(actors,"local_"+v.id,v.job.equals("smith")?"blue_dwarf_smith":"blue_dwarf_miner",
                v.name+" · "+Scenery.role(town,v),lane(along,side),id);
        }
    }
    // The LOTR navigator can refuse simultaneous requests. Stagger them across server ticks.
    private static final SequencedMap<Mob,BlockPos> pending=new LinkedHashMap<>();
    static void schedule(Mob mob,BlockPos target){
        if(!mob.blockPosition().equals(target))pending.put(mob,target);
    }
    static void stop(ServerStoppedEvent event){pending.clear();}
    static void walk(ServerTickEvent.Post event){
        if(pending.isEmpty()||event.getServer().getTickCount()%20==0)return;
        var next=pending.pollFirstEntry();
        Mob mob=next.getKey();
        BlockPos target=next.getValue();
        if(!mob.isAlive()||mob.getServer()!=event.getServer()||mob.getTarget()!=null
                ||!(mob.level() instanceof ServerLevel level)||!Workplaces.safe(level,target))return;
        mob.getNavigation().moveTo(target.getX()+.5,target.getY(),target.getZ()+.5,.85);
    }
    static void travel(ServerPlayer p,Entity guide){
        var l=p.serverLevel();
        require(StaticMap.middleEarth(l)&&p.isAlive()&&!p.isSpectator()&&!p.isPassenger()&&!p.isSleeping(),
            "Для перехода нужно встать на ноги в Средиземье.");
        require(guide!=null&&guide.isAlive()&&guide.level()==l&&guide.distanceToSqr(p)<=36
            &&guide.getTags().contains("marches_actor"),"Подойдите к проводнику.");
        for(var route:values()){
            boolean in=guide.getTags().contains("mar_guide_in_"+route.id);
            if(!in&&!guide.getTags().contains("mar_guide_out_"+route.id))continue;
            BlockPos from=in?route.gate:route.landing;
            require(from.distToCenterSqr(p.position())<=12*12,"Вернитесь к проводнику у входа.");
            BlockPos target=in?route.landing:route.gate;
            l.getChunkAt(target);
            for(int i:new int[]{0,1,-1,2,-2}){
                BlockPos dest=in?route.lane(i,0):target.offset(i,0,0);
                if(!l.hasChunkAt(dest)||!(in?floor(l,dest):safe(l,dest)))continue;
                var box=new AABB(dest).expandTowards(0,1,0);
                if(!l.noCollision(p,box)||!l.getEntities(p,box,e->e.isAlive()&&e.isPickable()).isEmpty())continue;
                p.closeContainer();
                p.teleportTo(l,dest.getX()+.5,dest.getY(),dest.getZ()+.5,in?(route==WEST?0f:90f):p.getYRot(),0f);
                p.fallDistance=0;
                p.displayClientMessage(Component.literal(in?"Мория · Купец в 12 блоках впереди":route.label),true);
                return;
            }
            throw new IllegalArgumentException("Проход занят или перекрыт. Попробуйте позже.");
        }
        throw new IllegalArgumentException("Проводник ушёл.");
    }
}
