package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import org.millenaire.building.SpecialPoint;
import org.millenaire.village.Village;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.MinasCity.point;
import static ru.middleearth.marches.Workplaces.place;
import static ru.middleearth.marches.Delving.CITY;

final class DeepHalls {
    static final List<String> ROOMS=List.of("north_hall","south_hall","iron_mine","stone_mine","west_forge","east_forge","kitchen","ore_depot","timber_depot","food_depot");
    static final List<Integer> LEVELS=List.of(88,63,38,15);
    private static final List<Good> GOODS=List.of(Good.ORE,Good.WOOD,Good.FLOUR);
    private static BlockPos at(int x,int y,int z){return new BlockPos(43520+x,y,18048+z);}
    static String home(int i){return ROOMS.get(i<6?0:1);}
    private static BlockPos bed(int i){return at(-13+2*(i%6)+(i%6>=3?5:0),63,i<6?-9:6);}
    private static Direction dir(int i){return i<6?Direction.NORTH:Direction.SOUTH;}
    private static BlockPos door(int i){return bed(i).relative(dir(i),-2);}
    private static BlockPos station(int i){
        if(i>=8)return at(i%2==0?-13:-9,i<10?15:88,6);
        return at(-13+4*(i%4)+(i%4>=2?4:0),i<4?15:38,-8);
    }
    private static Block fixture(int i){
        return i<4?Blocks.DEEPSLATE_IRON_ORE:i<8?Blocks.BLAST_FURNACE:i<10?Blocks.STONECUTTER:Blocks.SMOKER;
    }
    private static BlockPos store(int i){return at(-13+4*i,88,-8);}
    static void bind(Village v){
        for(int k=0;k<ROOMS.size();k++){
            String kind=ROOMS.get(k);
            var sites=new ArrayList<SpecialPoint>();
            BlockPos origin;
            if(k<2){
                origin=door(6*k);
                for(int i=6*k;i<6*k+6;i++)sites.add(point(SpecialPoint.SLEEPING_POS,bed(i)));
            }else if(k<7){
                int first=switch(k){case 2->0;case 3->8;case 4->4;case 5->6;default->10;};
                origin=station(first);
                for(int i=first;i<first+(k==2?4:2);i++)sites.add(point(SpecialPoint.CRAFTING_POS,station(i)));
            }else{
                origin=store(k-7);
                sites.add(point(SpecialPoint.CHEST,origin));
            }
            MinasCity.bindRoom(v,AtlasVillages.room(CITY,kind),CITY+"/"+kind,origin,sites);
        }
    }
    private static boolean free(ServerLevel l,Realm r,BlockPos p){
        return Moria.floor(l,p)&&!Scenery.claimed(r,p,null);
    }
    // Mark only successful placements. A removed fitting stays removed across restarts.
    private static boolean install(ServerLevel l,Realm r,Town t,int bit,BlockPos p,Block block){
        if((t.hallFittings&(1L<<bit))!=0||!free(l,r,p))return false;
        if(!l.setBlock(p,block.defaultBlockState(),3))return false;
        t.hallFittings|=1L<<bit;
        return true;
    }
    private static void furnish(ServerLevel l,Marches.Ledger d,Town t){
        long old=t.hallFittings;
        int active=t.hallStations;
        for(int i=0;i<12;i++){
            var head=bed(i);var foot=head.relative(dir(i),-1);
            if((t.hallFittings&(1L<<i))==0&&free(l,d.realm,head)&&free(l,d.realm,foot)&&free(l,d.realm,door(i))){
                var state=Blocks.BLUE_BED.defaultBlockState().setValue(BedBlock.FACING,dir(i));
                if(l.setBlock(foot,state.setValue(BedBlock.PART,BedPart.FOOT),2)){
                    if(l.setBlock(head,state.setValue(BedBlock.PART,BedPart.HEAD),2))t.hallFittings|=1L<<i;
                    else l.removeBlock(foot,false);
                }
            }
            var v=t.residents.get(i);
            if((t.hallFittings&(1L<<i))!=0){
                MinasHomes.releaseEmptyBed(l,new MinasHomes.Bed(head,door(i)));
                v.lodging=new Lodging(place(door(i)),place(head),true);
            }
            var p=station(i);var work=i<8?p.south():p.north();
            if(!l.hasChunkAt(p)||!l.hasChunkAt(work))continue;
            if(free(l,d.realm,work))install(l,d.realm,t,12+i,p,fixture(i));
            v.workplace=place(work);v.fixture=place(p);
            if(l.getBlockState(p).is(fixture(i))&&Moria.floor(l,work))t.hallStations|=1<<i;
            else t.hallStations&=~(1<<i);
        }
        for(int k=0;k<3;k++){
            var p=store(k);var g=GOODS.get(k);
            if(!l.hasChunkAt(p))continue;
            boolean clear=true;
            for(var side:Direction.Plane.HORIZONTAL)if(!l.hasChunkAt(p.relative(side))||l.getBlockState(p.relative(side)).is(Blocks.CHEST))clear=false;
            if(clear&&install(l,d.realm,t,24+k,p,Blocks.CHEST)&&l.getBlockEntity(p) instanceof ChestBlockEntity box){
                var label=Items.CHEST.getDefaultInstance();
                label.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal("На склад · "+g.label));
                box.applyComponentsFromItemStack(label);
                box.getPersistentData().putBoolean("marches_delving",true);box.setChanged();
            }
            if((t.hallFittings&(1L<<(24+k)))==0||!(l.getBlockEntity(p) instanceof ChestBlockEntity box)
                    ||!box.getPersistentData().getBoolean("marches_delving"))continue;
            var sample=Marches.item(g.item).getDefaultInstance();
            for(int slot=0;slot<box.getContainerSize()&&t.get(g)<96;slot++){
                if(!ItemStack.isSameItemSameComponents(box.getItem(slot),sample))continue;
                t.add(g,box.removeItem(slot,96-t.get(g)).getCount());box.setChanged();d.setDirty();
            }
        }
        int bit=27;
        for(int y:LEVELS)for(int x:new int[]{-13,3})for(int z:new int[]{-5,2})
            install(l,d.realm,t,bit++,at(x,y,z),Blocks.LANTERN);
        for(int i=0;i<4;i++){
            install(l,d.realm,t,bit++,station(i+4).east(),Blocks.ANVIL);
            install(l,d.realm,t,bit++,station(i).east(),Blocks.OAK_LOG);
        }
        for(int x=-12;x<=-3;x++)install(l,d.realm,t,bit++,at(x,15,3),Blocks.RAIL);
        if(old!=t.hallFittings||active!=t.hallStations)d.setDirty();
    }
    static boolean inside(ServerPlayer p){
        return StaticMap.middleEarth(p.serverLevel())&&LEVELS.stream().anyMatch(y->Math.abs(p.getY()-y)<5&&at(0,y,0).distToCenterSqr(p.position())<36*36);
    }
    private static void actor(Map<String,Scenery.Actor> actors,String key,String job,String name,BlockPos p){
        actors.put(key,new Scenery.Actor(key,"lotr:blue_dwarf_"+job,name,p.getX(),p.getZ(),"marches_town_"+CITY,p));
    }
    static void populate(ServerLevel l,Marches.Ledger d,Map<String,Scenery.Actor> actors,Map<String,Workplaces.Duty> duties,int hour){
        if(l.players().stream().noneMatch(DeepHalls::inside))return;
        var t=d.realm.towns.get(CITY);
        if(t==null){
            for(var route:Moria.values())SettlementAtlas.register(SettlementAtlas.index().byId().get(route.id),d);
            t=Delving.found(d.realm);d.setDirty();
        }
        furnish(l,d,t);
        if(!t.linked)AtlasVillages.sync(l,t);
        for(int y:LEVELS)actor(actors,"mar_guide_lift_"+y,"miner","Смотритель подъёмника",at(2,y,0));
        actor(actors,"mar_merchant_"+CITY,"smith","Купец Кхазад-дума",at(-1,88,2));
        actor(actors,"mar_leader_"+CITY,"warrior","Старейшина Кхазад-дума",at(2,88,4));
        for(int i=0;i<t.residents.size();i++){
            var v=t.residents.get(i);
            if(!v.id.startsWith("kd_")||!v.employer.isEmpty())continue;
            var job=Profession.of(t,v);
            var plan=Routine.plan(v,job,hour);
            BlockPos p;
            if(plan==Routine.SLEEP&&v.lodging!=null)p=door(i);
            else if(plan==Routine.WORK&&Delving.staffed(t,i))p=Workplaces.pos(v.workplace);
            else{
                plan=Routine.FREE;
                p=at(-13+(i%6)*3,88,i<6?-6:3);
            }
            if(!Moria.floor(l,p))continue;
            String key="mar_local_"+v.id;
            actor(actors,key,v.job.equals("smith")?"smith":"miner",v.name+" · "+job.title,p);
            duties.put(key,new Workplaces.Duty(d,t,v,job,p,plan));
        }
    }
    static void enter(ServerPlayer p,Entity guide){
        require(guide!=null&&guide.isAlive()&&guide.level()==p.serverLevel()&&guide.distanceToSqr(p)<=36
            &&Arrays.stream(Moria.values()).anyMatch(m->m.inside(p)&&guide.getTags().contains("mar_guide_out_"+m.id)),"Подойдите к проводнику.");
        travel(p,at(0,88,0));
    }
    private static void lift(ServerPlayer p,BlockPos target){
        require(inside(p)&&LEVELS.stream().anyMatch(y->at(2,y,0).distToCenterSqr(p.position())<36),"Подойдите к подъёмнику.");
        travel(p,target);
    }
    private static void travel(ServerPlayer p,BlockPos target){
        var l=p.serverLevel();
        require(StaticMap.middleEarth(l)&&p.isAlive()&&!p.isSpectator()&&!p.isPassenger()&&!p.isSleeping(),"Встаньте на ноги в Средиземье.");
        l.getChunkAt(target);
        for(int dz:new int[]{0,1,-1,2}){
            var pos=target.offset(0,0,dz);
            var box=new AABB(pos).expandTowards(0,1,0);
            if(!Moria.floor(l,pos)||!l.noCollision(p,box)||!l.getEntities(p,box,e->e.isAlive()&&e.isPickable()).isEmpty())continue;
            p.closeContainer();
            p.teleportTo(l,pos.getX()+.5,pos.getY(),pos.getZ()+.5,90,0);p.fallDistance=0;
            return;
        }
        throw new IllegalArgumentException("Площадка занята или перекрыта.");
    }
    static void draw(TownWindow w,ServerPlayer p,Realm r){
        var t=r.towns.get(CITY);
        require(t!=null&&inside(p),"Вернитесь в центральные залы.");
        w.icon(4,Items.BELL,"Кхазад-дум · "+t.residents.size()+" жителей · рабочих мест "+Integer.bitCount(t.hallStations)+"/12",null);
        w.icon(10,Items.CHEST,"Рынок и склады · 88",()->lift(p,at(0,88,0)));
        w.icon(12,Items.BLUE_BED,"Жилые залы · 63",()->lift(p,at(0,63,0)));
        w.icon(14,Items.BLAST_FURNACE,"Кузницы · 38",()->lift(p,at(0,38,0)));
        w.icon(16,Items.RAIL,"Шахты и каменоломня · 15",()->lift(p,at(0,15,0)));
        w.icon(20,Items.RAW_IRON,"Руда ×"+t.get(Good.ORE)+" · добыто "+t.hallMined+" · камня "+t.hallStone,null);
        w.icon(22,Items.OAK_LOG,"Брёвна ×"+t.get(Good.WOOD)+" · на инструмент 2 руды и 1 бревно",null);
        w.icon(24,Items.IRON_INGOT,"Инструменты ×"+t.get(Good.TOOLS)+" · выковано "+t.hallForged,null);
        w.icon(29,Items.BREAD,"Мука ×"+t.get(Good.FLOUR)+" · хлеб ×"+t.get(Good.BREAD),null);
        w.icon(31,Items.MINECART,"Воротам продано "+t.hallSold+" · закуплено "+t.hallImported,null);
        w.icon(33,Items.GOLD_NUGGET,"Казна · "+t.treasury,null);
        for(int k=0;k<3;k++){
            var g=GOODS.get(k);
            w.icon(46+k*2,Marches.item(g.item),"Приём · "+g.label+" · "+store(k).toShortString(),null);
        }
        w.icon(38,Items.LANTERN,"К западному рынку",()->lift(p,Moria.WEST.landing));
        w.icon(42,Items.LANTERN,"К восточному рынку",()->lift(p,Moria.EAST.landing));
        w.link(47,TownWindow.Page.COUNCIL,Items.BELL);
        w.link(51,TownWindow.Page.TRADE,Items.EMERALD);
    }
}
