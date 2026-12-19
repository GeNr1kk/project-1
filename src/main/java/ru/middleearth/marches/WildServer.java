package ru.middleearth.marches;

import java.util.*;
import net.minecraft.world.Difficulty;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

final class WildServer {
    static final String ELITE="marches_wild_elite",PALE="marches_pale_stag";
    static boolean wild(Entity m){return Range.horse(m)||m instanceof WildBeast||m instanceof MordorHost;}
    static String biome(ServerLevel l,BlockPos pos){
        return l.getBiome(pos).unwrapKey().map(b->b.location().getPath()).orElse("");
    }
    private static void record(ServerPlayer p,LivingEntity m,boolean kill){
        if(!wild(m)||p.isSpectator()||!StaticMap.middleEarth(p.level()))return;
        var id=Range.species(m);
        var ledger=Marches.ledger(p.server);
        var log=ledger.realm.citizen(p.getStringUUID()).wild;
        var existing=log.entries.get(id);
        long now=p.server.overworld().getGameTime();
        if(!kill&&existing!=null&&now-existing.last<600)return;
        var page=Wild.byId.get(id);if(page==null)return;
        log.record(id,biome(p.serverLevel(),m.blockPosition()),now,m.getBlockX(),m.getBlockZ(),kill);
        if(existing==null)p.displayClientMessage(Component.literal("Бестиарий  ·  "+page.name()+"   "+log.count()+"/"+Wild.pages.size()).withColor(0xeac37c),true);
        ledger.setDirty();
    }
    static void death(LivingDeathEvent e){
        if(e.getSource().getEntity() instanceof ServerPlayer p)record(p,e.getEntity(),true);
        if(e.getSource().getEntity() instanceof MordorHost wolf&&wolf.is(AshWildlife.GREY)&&e.getEntity() instanceof WildBeast)
            wolf.fedUntil=wolf.tickCount+1200;
    }
    private record Visit(long until,BlockPos place){}
    private static final Map<ServerPlayer,Visit> next=new WeakHashMap<>();
    static void tick(ServerTickEvent.Post event){
        for(var p:event.getServer().getPlayerList().getPlayers()){
            if(!p.isAlive()||p.isSpectator()||!StaticMap.middleEarth(p.level()))continue;
            var l=p.serverLevel();
            if(p.tickCount%10==0)Range.read(p,l);
            if(p.tickCount%40==0){
                for(var m:l.getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(22),WildServer::wild))
                    if(m.isAlive()&&p.hasLineOfSight(m))record(p,m,false);
            }
            var last=next.get(p);
            if(p.tickCount%200==60&&(last==null||l.getGameTime()>=last.until()||p.blockPosition().distSqr(last.place())>128*128)&&!p.isCreative()&&l.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING))visit(l,p);
        }
    }
    private static boolean coast(ServerLevel l,BlockPos b){
        for(int x=-16;x<=16;x+=8)for(int z=-16;z<=16;z+=8){
            var q=b.offset(x,0,z);
            if(l.hasChunkAt(q)&&!l.getFluidState(l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,q).below()).isEmpty())return true;
        }
        return false;
    }
    static boolean ground(ServerLevel l,BlockPos b){
        var floor=l.getBlockState(b.below());
        return l.getWorldBorder().isWithinBounds(b)&&l.getFluidState(b).isEmpty()&&l.getFluidState(b.below()).isEmpty()
            &&floor.isFaceSturdy(l,b.below(),net.minecraft.core.Direction.UP)
            &&(floor.is(net.minecraft.tags.BlockTags.DIRT)||floor.is(net.minecraft.tags.BlockTags.SAND)
                ||floor.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)||floor.is(net.minecraft.world.level.block.Blocks.GRAVEL)
                ||floor.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK)||BuiltInRegistries.BLOCK.getKey(floor.getBlock()).getNamespace().equals("lotr")&&
                BuiltInRegistries.BLOCK.getKey(floor.getBlock()).getPath().matches(".*(grass|sand|dirt|stone|rock|gravel)"));
    }
    private static void visit(ServerLevel l,ServerPlayer p){
        var rng=l.getRandom();var center=p.blockPosition();
        var nearby=l.getEntitiesOfClass(Mob.class,new AABB(center).inflate(90),m->m.getTags().contains("marches_wild"));
        boolean herd=nearby.stream().anyMatch(m->m instanceof WildBeast||Range.horse(m)&&!((net.minecraft.world.entity.animal.horse.Horse)m).isTamed());
        boolean patrol=nearby.stream().anyMatch(m->m instanceof MordorHost);
        if(herd&&patrol)return;
        for(int tryNo=0;tryNo<10;tryNo++){
            double angle=rng.nextDouble()*Math.PI*2,range=30+rng.nextInt(19);
            var pos=center.offset((int)(Math.cos(angle)*range),0,(int)(Math.sin(angle)*range));
            if(!l.hasChunkAt(pos)||StaticMap.nearCity(pos.getX(),pos.getZ(),pos.getX(),pos.getZ(),305))continue;
            var base=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,pos);
            if(Math.abs(base.getY()-center.getY())>22||!ground(l,base))continue;
            String region=biome(l,base);
            boolean shore=Set.of("pelargir","anduin_mouth","lebennin").contains(region)&&coast(l,base);
            int k=Wild.encounter(region,l.isNight(),l.isRaining(),shore,rng.nextInt(100));
            if(k<0||(k<6?patrol:herd)||k<6&&(l.getDifficulty()==Difficulty.PEACEFUL||l.getBrightness(LightLayer.BLOCK,base)>7))continue;
            int ally=Wild.companion(k,region,rng.nextInt(100));
            int size=ally>=0?2:Wild.size(k,rng.nextInt(100)),spawned=0;
            int primary=k;
            for(int j=0;j<size;j++){
                int member=j==1&&ally>=0?ally:k;
                var card=Wild.pages.get(member);
                EntityType<?> type=card.id().equals("rohan_horse")?EntityType.HORSE:BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("marches:"+card.id()));
                var loc=j==0?base:base.offset(j*2,0,j%2==0?-2:2);
                if(!l.hasChunkAt(loc))continue;
                var b=l.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,loc);
                if(!biome(l,b).equals(region)||!ground(l,b)||!l.hasChunksAt(b.offset(-2,0,-2),b.offset(2,0,2))
                    ||(k<6&&l.getBrightness(LightLayer.BLOCK,b)>7)||l.hasNearbyAlivePlayer(b.getX()+.5,b.getY(),b.getZ()+.5,24))continue;
                if(!(type.create(l) instanceof Mob mob))continue;
                mob.moveTo(b.getX()+.5,b.getY(),b.getZ()+.5,rng.nextFloat()*360,0);
                if(!l.noCollision(mob)||!mob.checkSpawnObstruction(l))continue;
                mob.finalizeSpawn(l,l.getCurrentDifficultyAt(b),MobSpawnType.NATURAL,null);
                mob.addTag("marches_wild");
                if(mob instanceof WildBeast||Range.horse(mob))mob.getPersistentData().putLong("marches_pasture",base.asLong());
                if(member==2)mob.getPersistentData().putLong("marches_den",base.asLong());
                if(k==6&&region.equals("mirkwood_north")&&rng.nextInt(12)==0)((WildBeast)mob).pale(true);
                if(k<6&&j==0&&rng.nextInt(12)==0){
                    mob.addTag(ELITE);
                    mob.setCustomName(Component.literal("Матёрый · "+card.name()).withColor(0xe7b869));
                    mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(card.health()*1.35);
                    mob.setHealth(mob.getMaxHealth());
                    mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(mob.getAttributeBaseValue(Attributes.ATTACK_DAMAGE)+1);
                }
                if(l.addFreshEntity(mob)){if(spawned==0)primary=member;spawned++;}
            }
            if(spawned>0){
                next.put(p,new Visit(l.getGameTime()+900,center));
                if(k<6)p.displayClientMessage(Component.literal(ally>=0&&spawned==2?"Засада · "+Wild.pages.get(k).name()+" и "+Wild.pages.get(ally).name():"Следы поблизости · "+Wild.pages.get(primary).region()).withColor(0xd5af7a),true);
                return;
            }
        }
    }
}
