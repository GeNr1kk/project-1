package ru.middleearth.marches;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class DistrictAtmosphere {
    private static final Map<String,SettlementAtlas.Style> HOSTS=new HashMap<>();
    static {
        for(var style:SettlementAtlas.Style.values()){
            var house=InnNetwork.house(style);
            HOSTS.put(house.keeper()+" · "+house.name(),style);
        }
    }
    private static final int[][] TUNES={
        {0,4,7,9,7,4,2,0},{-5,0,3,7,5,3,0,-5},{0,2,5,9,7,5,2,0},
        {-7,0,4,7,5,4,0,-3},{0,7,11,9,7,4,2,7},{-10,-5,-3,2,0,-3,-5,-10},
        {-8,-7,-3,-2,-3,-7,-8,-12},{0,1,5,7,8,7,5,1},{-5,-4,2,3,7,3,2,-4},
        {-2,3,5,8,10,8,5,3},{-7,-2,0,5,3,0,-2,-7}
    };
    private static BlockPos desk,market;
    private static SettlementAtlas.Style culture;
    private static int ticks;
    private static long lastBell=Long.MIN_VALUE,lastNotice=Long.MIN_VALUE;
    private static java.lang.ref.WeakReference<ClientLevel> world=new java.lang.ref.WeakReference<>(null);

    private static float volume(int i){
        return ((MarchHud.prefs[i]+2)%5)*.25f;
    }
    private static void survey(ClientLevel level,net.minecraft.client.player.LocalPlayer player){
        market=null;desk=null;
        double best=28*28;
        for(var places:MarketSites.sites.values()){
            var site=places.getFirst();
            var pos=new BlockPos(site.x(),site.y(),site.z());
            double distance=player.distanceToSqr(pos.getCenter());
            if(distance<best){market=pos;best=distance;}
        }
        best=36*36;
        for(var mob:level.getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(36),Mob::hasCustomName)){
            double distance=player.distanceToSqr(mob);
            if(distance>=best)continue;
            var style=HOSTS.get(mob.getCustomName().getString());
            if(style==null)continue;
            var pos=mob.blockPosition();
            if(!level.getBlockState(pos.offset(3,0,-9)).is(Blocks.LECTERN))continue;
            best=distance;desk=pos;culture=style;
        }
    }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event){
        var mc=Minecraft.getInstance();
        var level=mc.level;
        if(world.get()!=level){
            world=new java.lang.ref.WeakReference<>(level);
            market=desk=null;ticks=0;lastBell=lastNotice=Long.MIN_VALUE;
        }
        var player=mc.player;
        if(level==null||player==null||mc.isPaused()||!level.dimension().location().toString().equals("lotr:middle_earth"))return;
        if(ticks++%20==0)survey(level,player);
        long time=level.getDayTime();
        int hour=Math.floorMod(time,24000);
        if(market!=null){
            boolean day=hour<12000;
            if((hour==1000||hour==6000||hour==11900)&&volume(6)>0&&time!=lastBell){
                lastBell=time;
                level.playLocalSound(market.getX()+.5,market.getY()+3,market.getZ()+.5,
                    SoundEvents.BELL_BLOCK,SoundSource.AMBIENT,volume(6)*2,.84f,false);
            }
            if(day&&hour%3000==750&&MarchHud.prefs[9]==0&&lastNotice!=time&&mc.screen==null&&!mc.options.hideGui){
                lastNotice=time;
                String notice=switch(hour/3000){
                    case 0->"Рынок · Ищешь работу? Спроси о поручениях у торгового дома.";
                    case 1->"Почта · Письма и посылки принимают в трактире.";
                    case 2->"Путникам · За дорожными слухами загляните в таверну.";
                    default->"К вечеру · О ночлеге договоритесь с хозяином трактира.";
                };
                mc.gui.setOverlayMessage(Component.literal(notice),false);
            }
        }
        if(desk==null)return;
        if(ticks%12==0&&MarchHud.prefs[8]==0){
            var chimney=desk.offset(-7,16,-6);
            var state=level.getBlockState(chimney);
            if(state.is(Blocks.CAMPFIRE)&&state.getValue(BlockStateProperties.LIT)&&level.isEmptyBlock(chimney.above()))
                level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,chimney.getX()+.5,chimney.getY()+1,chimney.getZ()+.5,.012,.075,0);
        }
        if(hour<10000||hour>=19000||volume(7)==0||ticks%8!=0)return;
        var stage=desk.offset(-5,0,-8);
        if(player.distanceToSqr(stage.getCenter())>14*14)return;
        int beat=ticks/8%64;
        if(beat>=8)return;
        int note=TUNES[culture.ordinal()][beat];
        var sound=switch(culture){
            case DWARVEN,SHADOW->SoundEvents.NOTE_BLOCK_BASS;
            case ELVEN,SHIRE,JUNGLE->SoundEvents.NOTE_BLOCK_FLUTE;
            default->SoundEvents.NOTE_BLOCK_HARP;
        };
        level.playLocalSound(stage.getX()+.5,stage.getY()+1,stage.getZ()+.5,sound.value(),
            SoundSource.RECORDS,volume(7)*.65f,(float)Math.pow(2,note/12.0),false);
    }
}
