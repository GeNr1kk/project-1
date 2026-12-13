package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BedPart;
import org.millenaire.building.SpecialPoint;
import org.millenaire.village.Village;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.MinasCity.point;

final class Hornburg {
    static final String PREFIX="mar_local_horn_";
    static final List<String> ROOMS=List.of("west_barracks","east_barracks","grain_store","quartermaster","watch");
    static final List<BlockPos> STORES=List.of(new BlockPos(40885,124,49159),new BlockPos(40926,124,49159));
    static int count(Town t){return FortSupply.CITY.equals(t.id)?Math.clamp(t.guards,0,16):0;}
    private static BlockPos head(int i){
        return i<4?new BlockPos(40884+i*2,124,49170):new BlockPos(40927,124,49164+2*(i-4));
    }
    private static Direction facing(int i){return i<4?Direction.SOUTH:Direction.EAST;}
    private static BlockPos door(int i){return head(i).relative(facing(i),-2);}
    private static BlockPos post(int i){return new BlockPos(40892+i*5,105,49155);}
    static void bind(Village v){
        for(int k=0;k<ROOMS.size();k++){
            var points=new ArrayList<SpecialPoint>();
            if(k<2)for(int i=k*4;i<k*4+4;i++)points.add(point(SpecialPoint.SLEEPING_POS,head(i)));
            else if(k<4)points.add(point(SpecialPoint.CHEST,STORES.get(k-2)));
            else for(int i=0;i<8;i++)points.add(point(SpecialPoint.PATH_START_POS,post(i)));
            String name=ROOMS.get(k);
            MinasCity.bindRoom(v,AtlasVillages.room(FortSupply.CITY,name),FortSupply.CITY+"/"+name,
                k<2?door(k*4):k<4?STORES.get(k-2):post(0),points);
        }
    }
    static void roster(Village v,Town t,Set<UUID> current){
        for(int i=0;i<count(t);i++){
            var id=Scenery.residentId(t.id,PREFIX+i);
            current.add(id);
            if(v.getVillagerRecord(id)==null)v.addVillager(id,ResourceLocation.parse("marches:guard"),
                AtlasVillages.room(t.id,ROOMS.get(i%2)));
        }
    }
    private static boolean free(ServerLevel l,Realm r,BlockPos p){
        return Workplaces.safe(l,p)&&!Scenery.claimed(r,p,null);
    }
    private static void fit(ServerLevel l,Marches.Ledger d,Town t){
        for(int i=0;i<8;i++){
            var h=head(i);var foot=h.relative(facing(i),-1);
            if((t.fortFittings&(1<<i))==0&&free(l,d.realm,h)&&free(l,d.realm,foot)&&free(l,d.realm,door(i))){
                var bed=Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING,facing(i));
                if(l.setBlock(foot,bed.setValue(BedBlock.PART,BedPart.FOOT),2)){
                    if(l.setBlock(h,bed.setValue(BedBlock.PART,BedPart.HEAD),2)){
                        t.fortFittings|=1<<i;d.setDirty();
                    }else l.removeBlock(foot,false);
                }
            }
            if((t.fortFittings&(1<<i))!=0)MinasHomes.releaseEmptyBed(l,new MinasHomes.Bed(h,door(i)));
        }
        for(int k=0;k<2;k++){
            var p=STORES.get(k);
            if(!l.hasChunkAt(p))continue;
            int flag=256<<k;
            if((t.fortFittings&flag)==0&&free(l,d.realm,p)){
                boolean clear=true;
                for(var dir:Direction.Plane.HORIZONTAL)if(!l.hasChunkAt(p.relative(dir))||
                    l.getBlockState(p.relative(dir)).is(Blocks.CHEST))clear=false;
                if(clear&&l.setBlock(p,Blocks.CHEST.defaultBlockState(),3)&&l.getBlockEntity(p) instanceof ChestBlockEntity box){
                    var label=Items.CHEST.getDefaultInstance();
                    label.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(k==0?"В гарнизон · пшеница":"В гарнизон · белая шерсть"));
                    box.applyComponentsFromItemStack(label);
                    box.getPersistentData().putBoolean("marches_fort_store",true);box.setChanged();
                    t.fortFittings|=flag;d.setDirty();
                }
            }
            if((t.fortFittings&flag)==0||!(l.getBlockEntity(p) instanceof ChestBlockEntity box)
                ||!box.getPersistentData().getBoolean("marches_fort_store"))continue;
            Item item=k==0?Items.WHEAT:Items.WHITE_WOOL;
            int room=k==0?48-t.fortGrain:16-t.fortWool;
            for(int slot=0;slot<box.getContainerSize()&&room>0;slot++){
                if(!ItemStack.isSameItemSameComponents(box.getItem(slot),item.getDefaultInstance()))continue;
                int n=box.removeItem(slot,room).getCount();
                if(k==0)t.fortGrain+=n;else t.fortWool+=n;
                room-=n;box.setChanged();d.setDirty();
            }
        }
    }
    static void populate(ServerLevel l,Marches.Ledger d,Town t,Map<String,Scenery.Actor> actors){
        if(!t.fortInitialized){FortSupply.initialize(t);d.setDirty();}
        fit(l,d,t);
        int shift=(int)(l.getDayTime()%24000/12000);
        for(int i=0;i<count(t);i++){
            // Each pair of shifts shares one bunk and one watch station.
            int index=i%2*4+i/4;
            boolean rest=i/2%2==shift;
            var at=rest?door(index):post(index);
            if(!Workplaces.safe(l,at))continue;
            String key=PREFIX+i;
            actors.put(key,new Scenery.Actor(key,Scenery.guardType(t.ruler),
                (rest?"Смена на отдыхе":"Дозор")+" · Хорнбург "+(i+1),at.getX(),at.getZ(),"marches_town_"+t.id,at));
        }
    }
    static void duty(ServerLevel l,Mob mob,Scenery.Actor a){
        var at=a.anchor();
        boolean rest=at.getY()==124;
        var h=at.getX()<40900?at.south(2):at.east(2);
        if(rest&&mob.getSleepingPos().filter(h::equals).isPresent())return;
        Households.leave(mob,Routine.FREE);mob.setNoAi(false);
        if(mob.getTarget()!=null)return;
        if(mob.distanceToSqr(at.getX()+.5,at.getY(),at.getZ()+.5)>36)
            mob.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        var bed=l.getBlockState(h);
        int i=Integer.parseInt(a.key().substring(PREFIX.length()));
        int index=i%2*4+i/4;
        var t=Marches.ledger(l.getServer()).realm.towns.get(FortSupply.CITY);
        if(rest&&(t.fortFittings&(1<<index))!=0&&bed.is(Blocks.RED_BED)&&bed.getValue(BedBlock.PART)==BedPart.HEAD&&!bed.getValue(BedBlock.OCCUPIED)){
            mob.getNavigation().stop();mob.setNoAi(true);mob.startSleeping(h);
        }else{
            var dest=rest||l.getGameTime()/100%2==0?at:at.south();
            if(Workplaces.safe(l,dest))Moria.schedule(mob,dest);
        }
    }
    static void draw(TownWindow menu,ServerPlayer p,Town t,Realm r){
        require(FortSupply.CITY.equals(t.id),"Вернитесь в Хорнбург.");
        menu.icon(4,Items.SHIELD,"Гарнизон · "+t.guards+"   Смена · "+(p.serverLevel().getDayTime()%24000<12000?"день":"ночь"),null);
        for(int k=0;k<2;k++){
            int beds=0;
            for(int i=k*4;i<k*4+4;i++)if(p.serverLevel().hasChunkAt(head(i))&&p.serverLevel().getBlockState(head(i)).is(Blocks.RED_BED))beds++;
            menu.icon(11+k*4,Items.RED_BED,(k==0?"Западная":"Восточная")+" казарма · коек "+beds+" · "+door(k*4).toShortString(),null);
            menu.icon(20+k*4,k==0?Items.WHEAT:Items.WHITE_WOOL,(k==0?"Зерно ×"+t.fortGrain:"Белая шерсть ×"+t.fortWool)+" · приём "+STORES.get(k).toShortString(),null);
        }
        menu.icon(22,Items.BREAD,"На смену "+FortSupply.ration(t)+" зерна · в сутки 1 шерсть · пропуски "+t.fortShortage,null);
        menu.icon(31,Items.CHEST,(FortSupply.open(r.towns.get("edoras"),t)?"Эдорас · получено обозов "+t.fortShipments:"Путь из Эдораса закрыт"),null);
        for(var j:r.trips)if(j.fortSupply)menu.icon(j.good==Good.GRAIN?29:33,Items.MINECART,
            "В пути · "+j.good.label+" ×"+j.load+" · ещё "+(j.end-r.hour)+" ч",null);
        menu.link(47,TownWindow.Page.COUNCIL,Items.BELL);
        menu.link(51,TownWindow.Page.TRIPS,Items.MINECART);
    }
}
