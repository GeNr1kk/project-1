package ru.middleearth.marches;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.Mob;

final class InnGuests {
    static void fill(ServerLevel l,Realm.Town t,BlockPos o){
        guest(l,t,o.offset(-5,0,11),"cook","Повар",150);
        guest(l,t,o.offset(5,0,11),"guild","Поверенный торгового дома",150);
        guest(l,t,o.offset(-5,0,3),"bard","Странствующий музыкант",-65);
        guest(l,t,o.offset(3,0,8),"farmer","Путник",140);
    }

    private static void guest(ServerLevel l,Realm.Town t,BlockPos at,String job,String title,float yaw){
        var resident=new Realm.Resident("inn_"+job,title,job,0);
        var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(Scenery.residentType(t,resident)));
        if(type==null||!(type.create(l) instanceof Mob mob))return;
        mob.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,yaw,0);
        if(!l.noCollision(mob))return;
        mob.setNoAi(true);mob.setPersistenceRequired();mob.setInvulnerable(true);
        mob.setCustomName(Component.literal(title));
        mob.addTag("marches_inn_guest");mob.addTag("inn_"+job);
        l.addFreshEntity(mob);
    }

    static void talk(ServerPlayer p,Set<String> tags){
        if(tags.contains("inn_guild"))BookMenu.guild(p);
        else if(tags.contains("inn_bard")){
            int[] chord={0,7,12,15};
            for(int note:chord)p.playNotifySound(SoundEvents.NOTE_BLOCK_HARP.value(),SoundSource.RECORDS,.45f,
                (float)Math.pow(2,(note-6)/12.0));
            MarketCommands.say(p,"За тёмным перевалом горит один огонь. Там ждут того, кто помнит дорогу домой.");
        }else if(tags.contains("inn_cook"))MarketCommands.say(p,"Пирог у печи ещё тёплый. Угощайся, пока не разобрали.");
        else MarketCommands.say(p,"У входа стоит кафедра. Там ищут людей в дорогу.");
    }
}
