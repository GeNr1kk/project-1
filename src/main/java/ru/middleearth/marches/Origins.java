package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.ModList;
import static ru.middleearth.marches.Realm.*;

final class Origins {
    record Choice(String race,String faction,String label,String waypoint) {}
    static final List<Choice> ALL=List.of(
        new Choice("Человек","rohan","Рохан","aldburg"),new Choice("Человек","gondor","Гондор","minas_tirith"),
        new Choice("Человек","bree","Земли Бри","bree"),new Choice("Человек","east","Рун","rhun_capital"),
        new Choice("Человек","harad","Харад","umbar_city"),new Choice("Хоббит","shire","Шир","bywater"),
        new Choice("Гном","dwarves","Синие горы","thorin_halls"),new Choice("Гном","erebor","Эребор","erebor"),
        new Choice("Эльф","elven","Ривенделл","rivendell"),new Choice("Эльф","wood_elves","Лесное королевство","thranduil_halls"),
        new Choice("Орк","mordor","Мордор","morannon"),new Choice("Орк","isengard","Изенгард","isengard"));
    static void start(ServerPlayer player,Choice choice) {
        var data=Marches.ledger(player.server); var citizen=data.realm.citizen(player.getStringUUID());
        require(citizen.origin.isEmpty(),"Происхождение уже выбрано.");
        var level=player.server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse("lotr:middle_earth")));
        require(level!=null,"Для выбора старта нужен LOTR DL.");
        var site=SettlementAtlas.index().byId().get(choice.waypoint);
        require(site!=null,"Метка старта недоступна.");
        for(int radius=0;radius<=32;radius+=4) for(int dx=-radius;dx<=radius;dx+=4) for(int dz=-radius;dz<=radius;dz+=4) {
            if(Math.max(Math.abs(dx),Math.abs(dz))!=radius) continue;
            level.getChunk((site.x()+dx)>>4,(site.z()+dz)>>4);
            var pos=level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,new BlockPos(site.x()+dx,0,site.z()+dz));
            if(!level.getWorldBorder().isWithinBounds(pos) || !level.getFluidState(pos.below()).isEmpty()
                    || !level.getBlockState(pos.below()).isFaceSturdy(level,pos.below(),net.minecraft.core.Direction.UP)
                    || !level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) continue;
            player.teleportTo(level,pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
            require(player.serverLevel()==level && player.blockPosition().equals(pos),"Переход прерван. Попробуйте снова.");
            player.closeContainer();
            player.setRespawnPosition(level.dimension(),pos,0,true,false);
            citizen.race=choice.race; citizen.origin=choice.waypoint; citizen.choosingOrigin=false;
            setFaction(player,citizen,choice);
            HeroProgress.apply(player,citizen);
            MarketCommands.link(player,"Открыть книгу героя · распределить очки","/marches hero");
            MarketCommands.link(player,"Первое поручение · Хлеб для путников","/marches first");
            citizen.note("Родина · "+choice.label); data.setDirty();
            SettlementAtlas.visit(player,data);
            HistoryMenu.open(player);
            return;
        }
        throw new IllegalArgumentException("Рядом с меткой нет безопасного места. Выберите другой старт.");
    }

    static void restoreFaction(ServerPlayer player, Citizen citizen) {
        if(citizen.origin.isEmpty() || citizen.originFactionSynced || !ModList.get().isLoaded("lotr")) return;
        ALL.stream().filter(choice->choice.waypoint.equals(citizen.origin)).findFirst()
                .ifPresent(choice->setFaction(player,citizen,choice));
    }

    private static void setFaction(ServerPlayer player,Citizen citizen,Choice choice) {
        citizen.oath=choice.faction;
        String faction=MarketCommands.PEOPLES.get(choice.faction);
        String race=switch(choice.race) {
            case "Человек" -> "human"; case "Хоббит" -> "hobbit"; case "Гном" -> "dwarf";
            case "Эльф" -> "elf"; case "Орк" -> "orc"; default -> throw new IllegalArgumentException("Неизвестный народ.");
        };
        var character=lotr.modern.character.Characters.e(player);
        if(!lotr.modern.character.Characters.r(player)) {
            // The final flag disables LOTR's second teleport. Marches owns the arrival point.
            lotr.modern.character.Characters.a(player,race,faction,"scout",0,false);
        } else if(!race.equals(character.getString("race")) || !faction.equals(character.getString("faction"))) {
            // Existing characters retain their path and inventory without receiving starter gear twice.
            character.putString("race",race);
            character.putString("faction",faction);
            character.putInt("skin",0);
            lotr.modern.character.Characters.o(player);
            lotr.modern.character.CharacterPackets.l(player);
        }
        if(!faction.equals(lotr.modern.army.Pledge.m(player))) lotr.modern.army.Pledge.e(player,faction);
        citizen.originFactionSynced=true;
    }

    static void found(ServerPlayer p) {
        var d=Marches.ledger(p.server); var r=d.realm; var c=r.citizen(p.getStringUUID());
        require(MarketCommands.here(p,r) && r.dimension.equals("lotr:middle_earth"),"Перейдите в Средиземье.");
        require(c.founded.isEmpty(),"У вас уже есть своё поселение.");
        require(ModList.get().isLoaded("millenaire"),"Для основания нужен Millénaire.");
        int px=p.getBlockX(),pz=p.getBlockZ();
        require(!StaticMap.nearCity(px-65,pz-65,px+65,pz+65,300),"Оставьте 300 блоков между границей деревни и городом.");
        require(r.nearest(p.getBlockX(),p.getBlockZ()).distance(p.getBlockX(),p.getBlockZ())>=256,"Отойдите от поселения минимум на 256 блоков.");
        for(var site:SettlementAtlas.index().byId().values())
            require(!StaticMap.villageAllowed(site) || Math.hypot(site.x()-p.getX(),site.z()-p.getZ())>=256,"Слишком близко метка атласа.");
        var level=p.serverLevel(); var pos=p.blockPosition();
        for(int x=(pos.getX()-80)>>4;x<=(pos.getX()+80)>>4;x++) for(int z=(pos.getZ()-80)>>4;z<=(pos.getZ()+80)>>4;z++)
            require(!SettlementAtlas.nativeChunk(x,z),"Здесь находится город LOTR.");
        for(var citizen:r.citizens.values()) for(var plot:citizen.plots)
            require(Math.hypot(plot.x-p.getX(),plot.z-p.getZ())>112,"Рядом находится частный участок.");
        MillenaireTrade.found(p,d);
    }
}

