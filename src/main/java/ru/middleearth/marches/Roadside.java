package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.AABB;
import static ru.middleearth.marches.RoadCycle.*;

final class Roadside {
    static final String TAG="marches_wayfarer";
    static boolean free(ServerLevel l,Realm r,BlockPos b){
        if(!l.hasChunkAt(b)||!l.getWorldBorder().isWithinBounds(b)||!Roads.earth(l,b.below())||
            Households.reserved(l,r,b)||r.justice.at(b.asLong())!=null)return false;
        var s=l.getBlockState(b);
        return (s.isAir()||s.is(net.minecraft.world.level.block.Blocks.SHORT_GRASS))&&
            l.isEmptyBlock(b.above())&&l.isEmptyBlock(b.above(2));
    }
    static BlockPos site(ServerLevel l,Realm r,BlockPos lane){
        for(int n=4;n<=10;n++)for(var dir:Direction.Plane.HORIZONTAL)for(int offset=-4;offset<=4;offset+=2){
            var p=lane.relative(dir,n).relative(dir.getClockWise(),offset);
            var b=Scenery.surface(l,p.getX(),p.getZ());
            if(b==null||Math.abs(b.getY()-lane.getY())>1||!free(l,r,b))continue;
            boolean ok=true;
            for(int i=-1;i<=1&&ok;i++)for(int k=-1;k<=1;k++)
                if(!free(l,r,b.offset(i,0,k))){ok=false;break;}
            if(ok&&free(l,r,b.east(2))&&l.getEntitiesOfClass(LivingEntity.class,new AABB(b).inflate(2)).isEmpty())return b;
        }
        return null;
    }
    static void near(ServerPlayer p,Marches.Ledger data,BlockPos lane){
        var l=p.serverLevel();var r=data.realm;long now=l.getGameTime();
        long key=area(lane.getX(),lane.getZ());
        if(p.isSpectator()||lane.distSqr(p.blockPosition())>24*24||r.encounters.containsKey(key))return;
        for(var other:r.encounters.values())if(BlockPos.of(other.at()).distSqr(lane)<160*160)return;
        var base=site(l,r,lane);
        if(base==null)return;
        start(l,data,key,base,kind(key,now));
    }
    static boolean start(ServerLevel l,Marches.Ledger data,long key,BlockPos base,Kind kind){
        long now=l.getGameTime();
        if(data.realm.encounters.containsKey(key))return false;
        var event=new Stop(base.asLong(),kind,now+6000,now+24000,false);
        var list=new ArrayList<Entity>();
        String title=switch(kind){
            case CART->"Извозчик · Сломанная ось";
            case REFUGEES->"Староста · Последний хлеб";
            case TRAVELLER->"Странник · Вести с тракта";
        };
        String culture=Regions.at(l,base);
        var lead=actor(l,base.east(2),title,culture);
        if(lead==null)return false;
        list.add(lead);
        if(kind==Kind.CART)list.add(cart(l,base,false));
        else {
            var other=actor(l,base.west(),kind==Kind.TRAVELLER?"Проводник":"Беженец",culture);
            if(other==null)return false;
            boolean maps=kind==Kind.TRAVELLER;
            lead.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(maps?Items.MAP:Items.BOWL));
            other.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(maps?Items.COMPASS:Items.LEATHER));
            list.add(other);
            list.add(display(l,base,(maps?InnDecor.DESK:InnDecor.PACKS).get()));
        }
        for(var entity:list){
            if(entity==null||!spawn(l,entity,event)){
                for(var added:list)if(added!=null&&added.isAddedToLevel())added.discard();
                return false;
            }
        }
        data.realm.encounters.put(key,event);data.setDirty();
        for(var player:l.players())if(player.blockPosition().distSqr(base)<40*40)
            MarketCommands.say(player,title+" · "+base.toShortString()+" · ПКМ по путнику");
        return true;
    }
    static boolean spawn(ServerLevel l,Entity e,Stop event){
        e.addTag(TAG);
        e.getPersistentData().putLong("camp",event.at());
        return l.addFreshEntity(e);
    }
    static Mob actor(ServerLevel l,BlockPos at,String title,String culture){
        String id=switch(culture){
            case "shire"->"hobbit_farmer";case "rohan"->"rohan_man";
            case "gondor"->"gondor_man";case "dwarves"->"blue_dwarf_miner";
            case "east"->"easterling_farmer";default->"bree_man";
        };
        if(culture.equals("bree")){
            if(title.startsWith("Староста"))id="bree_farmer";
            if(title.startsWith("Странник"))id="bree_brewer";
            if(title.equals("Проводник"))id="bree_mason";
        }
        var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("lotr:"+id));
        if(type==null||!(type.create(l) instanceof Mob mob))return null;
        mob.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,-20,0);
        if(!l.noCollision(mob))return null;
        mob.setNoAi(true);mob.setPersistenceRequired();mob.setInvulnerable(true);
        mob.setCustomName(Component.literal(title));mob.setCustomNameVisible(true);
        return mob;
    }
    static Display.BlockDisplay cart(ServerLevel l,BlockPos b,boolean repaired){
        return display(l,b,(repaired?InnDecor.CART:InnDecor.BROKEN).get());
    }
    static Display.BlockDisplay display(ServerLevel l,BlockPos b,net.minecraft.world.level.block.Block block){
        var d=EntityType.BLOCK_DISPLAY.create(l);
        if(d==null)return null;
        var tag=d.saveWithoutId(new CompoundTag());
        tag.put("block_state",NbtUtils.writeBlockState(block.defaultBlockState()));
        d.load(tag);d.moveTo(b.getX(),b.getY(),b.getZ(),0,0);
        return d;
    }
    static void expire(ServerLevel l,Marches.Ledger data){
        long now=l.getGameTime();
        for(var s:data.realm.encounters.values()){
            if(now<s.expires())continue;
            var b=BlockPos.of(s.at());
            if(l.hasChunkAt(b))for(var e:l.getEntities((Entity)null,new AABB(b).inflate(10),en->en.getTags().contains(TAG)&&en.getPersistentData().getLong("camp")==s.at()))e.discard();
        }
        if(data.realm.encounters.values().removeIf(s->now>=s.next()))data.setDirty();
        for(var p:l.players())for(var e:l.getEntities((Entity)null,p.getBoundingBox().inflate(60),en->en.getTags().contains(TAG))){
            long camp=e.getPersistentData().getLong("camp");
            if(data.realm.encounters.values().stream().noneMatch(s->s.at()==camp&&now<s.expires()))e.discard();
        }
    }
    static void talk(ServerPlayer p,Entity e){
        var data=Marches.ledger(p.server);
        var l=p.serverLevel();
        long at=e.getPersistentData().getLong("camp");
        var found=data.realm.encounters.entrySet().stream().filter(entry->entry.getValue().at()==at).findFirst();
        if(found.isEmpty()||p.isSpectator()||!p.isAlive()||p.distanceToSqr(e)>36)return;
        var event=found.get().getValue();
        long now=l.getGameTime();
        if(!event.open(now)){MarketCommands.say(p,"Благодарю тебя. Счастливого пути!");return;}
        String offer=switch(event.kind()){
            case CART->"Ось треснула. Нужны 4 палки и слиток железа. Заплачу 18 серебра.";
            case REFUGEES->"Два хлеба позволят нам дойти до города. Поделишься? Награда · 8 серебра.";
            case TRAVELLER->"Сверим карты? Расскажу о ближайших дорогах и заплачу 4 серебра.";
        };
        MarketCommands.say(p,offer);
        MarketCommands.link(p,"Помочь","/marches roadside "+at);
    }
    static void help(ServerPlayer p,Marches.Ledger data,String[] args){
        var l=p.serverLevel();long now=l.getGameTime();
        Realm.require(args.length==2&&StaticMap.middleEarth(l)&&p.isAlive()&&!p.isSpectator(),"Подойдите к путнику.");
        long at=Long.parseLong(args[1]);
        var entry=data.realm.encounters.entrySet().stream().filter(a->a.getValue().at()==at).findFirst()
            .orElseThrow(()->new IllegalArgumentException("Путники уже ушли."));
        var s=entry.getValue();
        Realm.require(s.open(now)&&!l.getEntitiesOfClass(Mob.class,p.getBoundingBox().inflate(6),
            e->e.isAlive()&&e.getTags().contains(TAG)&&e.getPersistentData().getLong("camp")==at&&e.distanceToSqr(p)<=36).isEmpty(),
            "Встреча завершена или путник далеко.");
        var hero=data.realm.citizen(p.getStringUUID());
        int silver=s.kind()==Kind.CART?18:s.kind()==Kind.REFUGEES?8:4;
        Realm.require(hero.coins<=Integer.MAX_VALUE-silver,"Кошелёк переполнен.");
        var b=BlockPos.of(at);
        if(s.kind()==Kind.CART){
            Realm.require(MarketCommands.count(p,Items.STICK)>=4&&MarketCommands.count(p,Items.IRON_INGOT)>=1,"Нужны четыре палки и слиток железа.");
            var old=l.getEntitiesOfClass(Display.BlockDisplay.class,new AABB(b).inflate(2),
                e->e.getTags().contains(TAG)&&e.getPersistentData().getLong("camp")==at);
            var fixed=cart(l,b,true);
            Realm.require(!old.isEmpty()&&fixed!=null&&spawn(l,fixed,s),"Повозка недоступна.");
            old.forEach(Entity::discard);
            MarketCommands.remove(p,Items.STICK,4);MarketCommands.remove(p,Items.IRON_INGOT,1);
        }else if(s.kind()==Kind.REFUGEES)MarketCommands.remove(p,Items.BREAD,2);
        else Roads.show(p,data.realm,p.blockPosition());
        hero.coins+=silver;
        entry.setValue(s.finish(now));Adventure.advance(p,Tales.Kind.AID);data.setDirty();
        String text=switch(s.kind()){case CART->"Повозка починена";case REFUGEES->"Беженцы получили хлеб";case TRAVELLER->"Карты сверены";};
        hero.journal.add(text+" · +"+silver+" серебра");
        MarketCommands.say(p,hero.journal.getLast());
    }
}
