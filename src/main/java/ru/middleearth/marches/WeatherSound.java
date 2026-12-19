package ru.middleearth.marches;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

/** LOTR Ambience queries pitch/volume before SoundEngine resolves a weather sample. */
@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class WeatherSound {
    @SubscribeEvent(priority=EventPriority.HIGHEST)
    public static void prepare(PlaySoundEvent event){
        var sound=event.getSound();
        if(sound==null||sound.getSound()!=null)return;
        switch(event.getName()){
            case "weather.rain","weather.rain.above","entity.lightning_bolt.thunder" ->
                    sound.resolve(Minecraft.getInstance().getSoundManager());
        }
    }
}
