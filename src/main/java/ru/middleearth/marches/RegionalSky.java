package ru.middleearth.marches;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import static ru.middleearth.marches.RoadCycle.Sky;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class RegionalSky {
    private static Sky sky=Sky.CLEAR;
    private static float strength;
    @SubscribeEvent public static void tick(ClientTickEvent.Post e){
        var mc=Minecraft.getInstance();
        var l=mc.level;var p=mc.player;
        if(l==null||p==null||!StaticMap.middleEarth(l)){sky=Sky.CLEAR;strength=0;return;}
        if(mc.isPaused())return;
        var b=p.blockPosition();
        String biome=l.getBiome(b).unwrapKey().orElseThrow().location().getPath();
        Sky target=l.canSeeSky(b.above())?RoadCycle.sky(biome,b.getY(),l.getDayTime()):Sky.CLEAR;
        if(sky!=target){
            strength=Math.max(0,strength-.035f);
            if(strength==0)sky=target;
        }else if(sky!=Sky.CLEAR)strength=Math.min(1,strength+.025f);
        if(strength<=0||target==Sky.CLEAR||sky==Sky.FOG)return;
        boolean snow=sky==Sky.BLIZZARD,rain=sky==Sky.RAIN;
        var rng=l.random;
        for(int i=0;i<(snow?38:rain?24:6)*strength;i++){
            var at=b.offset(rng.nextInt(23)-11,rng.nextInt(9),rng.nextInt(23)-11);
            if(!l.hasChunkAt(at)||!l.canSeeSky(at)||!l.isEmptyBlock(at))continue;
            l.addParticle(snow?ParticleTypes.SNOWFLAKE:rain?ParticleTypes.RAIN:ParticleTypes.ASH,
                at.getX()+rng.nextDouble(),at.getY()+rng.nextDouble(),at.getZ()+rng.nextDouble(),
                snow?.55:.11,rain?-.65:snow?-.13:.01,.05);
        }
    }
    @SubscribeEvent public static void fog(ViewportEvent.RenderFog e){
        if(strength==0||e.getType()!=FogType.NONE)return;
        float end=switch(sky){case BLIZZARD->23;case FOG->33;case DUST->41;default->74;};
        float far=e.getFarPlaneDistance(),near=e.getNearPlaneDistance();
        e.setFarPlaneDistance(far+(Math.min(end,far)-far)*strength);
        e.setNearPlaneDistance(near+(Math.min(2,near)-near)*strength);
        e.setCanceled(true);
    }
    @SubscribeEvent public static void color(ViewportEvent.ComputeFogColor e){
        if(strength==0||e.getCamera().getFluidInCamera()!=FogType.NONE)return;
        float amount=.68f*strength;
        float light=Math.max(.13f,(e.getRed()+e.getGreen()+e.getBlue())/3);
        float r=sky==Sky.DUST?1.18f:.94f,g=sky==Sky.BLIZZARD?1.08f:1,b=sky==Sky.DUST?.66f:1.12f;
        e.setRed(e.getRed()*(1-amount)+light*r*amount);
        e.setGreen(e.getGreen()*(1-amount)+light*g*amount);
        e.setBlue(e.getBlue()*(1-amount)+light*b*amount);
    }
}
