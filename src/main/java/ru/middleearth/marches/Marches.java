package ru.middleearth.marches;

import ru.middleearth.marches.steel.Steel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.server.level.ServerPlayer;

import com.google.gson.Gson;
import com.mojang.logging.LogUtils;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod("marches")
public final class Marches {
    static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("marches");
    static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES=
            DeferredRegister.create(net.minecraft.core.registries.Registries.FEATURE,"marches");
    static {
        FEATURES.register("gondor",GondorFeature::new);
        FEATURES.register("atlas_settlement",AtlasFeature::new);
        for(var drink:Cellar.Drink.values())ITEMS.register(drink.id(),()->new Vintage(drink));
        ITEMS.register("flour",()->new Item(new Item.Properties()));
        ITEMS.register("ledger",()->new Item(new Item.Properties().stacksTo(1)) {
            @Override public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(
                    net.minecraft.world.level.Level level,net.minecraft.world.entity.player.Player player,InteractionHand hand) {
                if(player instanceof ServerPlayer p) TownWindow.open(p,TownWindow.Page.HOME);
                return net.minecraft.world.InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
            }
        });
    }
    public Marches(IEventBus bus) {
        LoadProfile.register();
        Spellcraft.register();
        AshWildlife.register(bus);
        NeoForge.EVENT_BUS.addListener(WildServer::tick);
        NeoForge.EVENT_BUS.addListener(WildServer::death);
        NeoForge.EVENT_BUS.addListener(Adventure::hunt);
        NeoForge.EVENT_BUS.addListener(Range::horses);
        InnDecor.BLOCKS.register(bus);
        ITEMS.register(bus);
        bus.addListener(Spellcraft::network);
        bus.addListener(SpiritMotion::network);
        bus.addListener(Duel::network);Duel.install();
        bus.addListener(ru.middleearth.marches.steel.Steel::network);
        NeoForge.EVENT_BUS.addListener(Spellcraft::tick);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,Wards::touch);
        NeoForge.EVENT_BUS.addListener(Wards::broken);
        NeoForge.EVENT_BUS.addListener(Wards::place);
        NeoForge.EVENT_BUS.addListener(Wards::blast);
        NeoForge.EVENT_BUS.addListener(Wards::piston);
        FEATURES.register(bus);
        NeoForge.EVENT_BUS.addListener(CitySnapshot::install);
        NeoForge.EVENT_BUS.addListener(SpiritHits::before);
        NeoForge.EVENT_BUS.addListener(SpiritHits::after);
        NeoForge.EVENT_BUS.addListener(GuardianHealth::join);
        NeoForge.EVENT_BUS.addListener(Keeper::prepare);
        NeoForge.EVENT_BUS.addListener(Keeper::stop);
        NeoForge.EVENT_BUS.addListener(Echo::discardSaved);
        NeoForge.EVENT_BUS.addListener(Keeper::hurt);
        NeoForge.EVENT_BUS.addListener(Keeper::credit);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,Keeper::died);
        NeoForge.EVENT_BUS.addListener(Gondor::tick);
        NeoForge.EVENT_BUS.addListener(Gondor::serve);
        NeoForge.EVENT_BUS.addListener(MarketCommands::register);
        NeoForge.EVENT_BUS.addListener(Marches::tick);
        NeoForge.EVENT_BUS.addListener(Moria::walk);
        NeoForge.EVENT_BUS.addListener(Moria::stop);
        NeoForge.EVENT_BUS.addListener(HallsRepair::tick);
        NeoForge.EVENT_BUS.addListener(Marches::registerCity);
        NeoForge.EVENT_BUS.addListener(Marches::interact);
        NeoForge.EVENT_BUS.addListener(Watch::patrol);
        NeoForge.EVENT_BUS.addListener(Watch::protect);
        NeoForge.EVENT_BUS.addListener(Watch::target);
        NeoForge.EVENT_BUS.addListener(Marches::fight);
        Steel.install(new Steel.Host(){
            public boolean casting(ServerPlayer p){return Duel.casting(p);}
            public boolean guardian(Mob m){return Duel.guardian(m);}
            public void hit(ServerPlayer p,Steel.Style style,int count,boolean counter,Mob target){
                Duel.hit(p,style,count,counter,target);
            }
            public int school(LivingEntity e){return Duel.school(e);}
            public boolean animated(LivingEntity e){return e instanceof MordorHost;}
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,HeroProgress::slain);
        NeoForge.EVENT_BUS.addListener(HeroProgress::respawn);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,Lords::access);
        NeoForge.EVENT_BUS.addListener(Marches::fire);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST,Marches::login);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST,Scenery::joining);
        NeoForge.EVENT_BUS.addListener(Scenery::leaving);
        NeoForge.EVENT_BUS.addListener(Scenery::unloading);
        NeoForge.EVENT_BUS.addListener(Scenery::breakBlock);
        NeoForge.EVENT_BUS.addListener(Scenery::placeBlock);
        LogUtils.getLogger().info("Marches {} loaded",ModList.get().getModContainerById("marches").orElseThrow().getModInfo().getVersion());
    }
    static class Ledger extends SavedData {
        private static final Gson JSON=new Gson();
        Realm realm=new Realm();
        @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider lookup) {
            tag.putByteArray("ledger",JSON.toJson(realm).getBytes(StandardCharsets.UTF_8)); return tag;
        }
        static Ledger read(CompoundTag tag,HolderLookup.Provider lookup) {
            Ledger data=new Ledger();
            data.realm=JSON.fromJson(new String(tag.getByteArray("ledger"),StandardCharsets.UTF_8),Realm.class);
            if(data.realm==null || data.realm.schema!=1) throw new IllegalStateException("Unsupported Marches ledger");
            if("lotr:middle_earth".equals(data.realm.dimension)) {
                for(var town:data.realm.towns.values()) {
                    var site=SettlementAtlas.index().byId().get(town.id);
                    if(site!=null) SettlementAtlas.configure(town,site);
                }
            }
            return data;
        }
    }
    static Ledger ledger(MinecraftServer s) {
        Ledger d=s.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Ledger::new,Ledger::read),"marches_economy");
        if(d.realm.towns.isEmpty()) {
            boolean lotr=ModList.get().isLoaded("lotr");
            var pos=s.overworld().getSharedSpawnPos();
            d.realm.found(lotr,lotr?64:pos.getX(),lotr?64:pos.getZ());
            d.realm.lastTick=s.overworld().getGameTime(); d.setDirty();
        }
        if(!d.realm.towns.containsKey("quay")) { d.realm.addHarbour(); d.setDirty(); }
        if("lotr:middle_earth".equals(d.realm.dimension) && ModList.get().isLoaded("lotr")) {
            d.realm.localBakeryEnabled=ModList.get().isLoaded("millenaire");
            for(String id:List.of(MinasBakery.CITY,"bywater")) {
                if(!d.realm.towns.containsKey(id)) SettlementAtlas.register(SettlementAtlas.index().byId().get(id),d);
            }
        }
        return d;
    }
    private static void tick(ServerTickEvent.Post e) {
        MinecraftServer s=e.getServer();
        if(s.getTickCount()%5==0){Watch.tick(s);Streets.tick(s);}
        Keeper.pulse(s);
        if(s.getTickCount()%20!=0) return;
        long begin=LoadProfile.now();
        Ledger d=ledger(s); Realm r=d.realm;
        long time=s.overworld().getGameTime();
        if(ModList.get().isLoaded("lotr"))for(var l:s.getAllLevels())if(StaticMap.middleEarth(l)){
            Roadside.expire(l,d);
            if(ModList.get().isLoaded("millenaire"))VillageDuties.dispatch(l,d);
        }
        if(r.book.expire(r,time))d.setDirty();
        if(!r.justice.closing.isEmpty())for(var level:s.getAllLevels())
            if(level.dimension().location().toString().equals(r.dimension))Wards.closeDoors(level,d,time);
        while(time-r.lastTick>=1000) { long econ=LoadProfile.now(); WorldEconomy.advance(r); LoadProfile.record(LoadProfile.ECONOMY,econ); r.lastTick+=1000; d.setDirty(); }
        long scenery=LoadProfile.now();
        Scenery.update(s,d,(time-r.lastTick)/1000.0);
        LoadProfile.record(LoadProfile.SCENERY,scenery);
        for(var player:s.getPlayerList().getPlayers()){
            var c=r.citizens.get(player.getStringUUID());
            Roads.tick(player,d);
            if(c!=null&&c.craft.cellar.load>0&&Adventure.eligible(player))Vintage.effects(player,c.craft.cellar,time);
            if(c!=null)Adventure.tick(player,d,c,time);
            if(c!=null)PostOffice.tick(player,d,c,time);
            if(c!=null)InnNetwork.tick(player,d);
            if(c!=null&&c.guest.stay!=null)WaysideInn.checkOut(player,c);
            if(c!=null&&c.law.seconds>0)Court.custody(player,d,c);
            if(c!=null&&c.rings.tracking!=null)BookMenu.guide(player,r,c);
            else if(c!=null&&!c.pages.pin.isEmpty())BookMenu.track(player,r,c,time);
            if(c!=null&&c.history.record(c,r.hour))d.setDirty();
        }
        LoadProfile.record(LoadProfile.MARCHES,begin);
    }
    static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)); }
    static void login(PlayerEvent.PlayerLoggedInEvent e) {
        if(e.getEntity() instanceof ServerPlayer p) {
            var d=ledger(p.server);
            if(!d.realm.citizens.containsKey(p.getStringUUID())) {
                d.realm.citizen(p.getStringUUID()).choosingOrigin=ModList.get().isLoaded("lotr"); d.setDirty();
                MarketCommands.link(p,"Открыть путеводитель по трактам Средиземья","/marches");
            }
            var citizen=d.realm.citizen(p.getStringUUID());
            PostOffice.login(p,d,citizen);
            WaysideInn.checkOut(p,citizen);
            HeroProgress.apply(p,citizen);
            if(!citizen.origin.isEmpty()&&citizen.history.past==null)
                MarketCommands.link(p,"Выбрать прошлое героя · прогресс сохранится","/marches history");
            if(!citizen.origin.isEmpty() && !citizen.originFactionSynced) {
                Origins.restoreFaction(p,citizen);
                if(citizen.originFactionSynced) d.setDirty();
            }
            if(citizen.origin.isEmpty() && ModList.get().isLoaded("lotr") && (citizen.choosingOrigin || !lotr.modern.character.Characters.r(p))) TownWindow.open(p,TownWindow.Page.ORIGIN);
        }
    }
    private static void registerCity(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        if(ModList.get().isLoaded("lotr"))Roads.load(event.getServer());
        if(!ModList.get().isLoaded("millenaire") || !ModList.get().isLoaded("lotr")) return;
        var server=event.getServer();
        for(var level:server.getAllLevels()) if(StaticMap.middleEarth(level)) {
            var data=ledger(server);
            Regions.load(level,data);
            RiverPorts.register(data);
            MillenaireTrade.discoverAll(level,data);
            var town=data.realm.towns.get(MinasBakery.CITY);
            if(town!=null){CityCourts.MINAS.settle(data,town);MinasCity.register(level,town);}
            var edoras=data.realm.towns.get(Edoras.CITY);
            if(edoras!=null)CityCourts.EDORAS.settle(data,edoras);
            for(var t:data.realm.towns.values())AtlasVillages.sync(level,t);
        }
    }
    static void interact(PlayerInteractEvent.EntityInteract e) {
        if(e.getHand()!=InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)) return;
        var tags=e.getTarget().getTags();
        if(tags.contains(Roadside.TAG)){
            e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
            Roadside.talk(p,e.getTarget());return;
        }
        if(tags.contains("marches_inn_guest")){
            e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
            if(!p.isSpectator()&&p.isAlive()&&p.containerMenu==p.inventoryMenu&&ledger(p.server).realm.citizen(p.getStringUUID()).law.seconds==0)
                InnGuests.talk(p,tags);
            return;
        }
        if(!tags.contains("marches_actor")){
            if(!p.isSpectator()&&e.getTarget().hasCustomName()){
                var realm=ledger(p.server).realm;
                for(var inn:realm.inns.values())if(inn.host.equals(e.getTarget().getStringUUID())){
                    e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
                    BookMenu.inn(p,inn);return;
                }
            }
            return;
        }
        e.setCancellationResult(InteractionResult.SUCCESS); e.setCanceled(true);
        var d=ledger(p.server);
        if(p.isShiftKeyDown()&&p.getMainHandItem().isEmpty()&&MarketCommands.here(p,d.realm)){
            if(!p.isSpectator()&&p.isAlive()&&p.containerMenu==p.inventoryMenu&&d.realm.citizen(p.getStringUUID()).law.seconds==0)
                CourtMenu.open(p,null,e.getTarget());
            return;
        }
        for(String tag:tags) if(tag.startsWith("marches_trip_")) {
            int id=Integer.parseInt(tag.substring("marches_trip_".length()));
            TownWindow.open(p,TownWindow.Page.TRIPS); return;
        }
        if(tags.stream().anyMatch(t->t.startsWith("mar_local_wharf_")))TownWindow.open(p,TownWindow.Page.RIVER);
        else if(tags.stream().anyMatch(t->t.startsWith("mar_guide_lift_")))TownWindow.open(p,TownWindow.Page.DEPTHS);
        else if(tags.stream().anyMatch(t->t.startsWith(Hornburg.PREFIX)))TownWindow.open(p,TownWindow.Page.GARRISON);
        else if(tags.contains("mar_gate_clerk") || tags.stream().anyMatch(t->t.startsWith("mar_leader_"))) TownWindow.open(p,TownWindow.Page.COUNCIL);
        else if(tags.stream().anyMatch(t->t.startsWith("mar_merchant_"))) TownWindow.open(p,TownWindow.Page.TRADE);
        else TownWindow.talk(p,e.getTarget());
    }
    static void fire(PlayerInteractEvent.RightClickBlock e) {
        if(!(e.getEntity() instanceof ServerPlayer p) || e.getHand()!=InteractionHand.MAIN_HAND) return;
        var level=p.serverLevel();
        if(Roads.open(p,e.getPos())||SevenLevels.open(p,e.getPos())){
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            e.setCanceled(true);
            return;
        }
        if(!level.getBlockState(e.getPos()).is(net.minecraft.world.level.block.Blocks.CAMPFIRE)
                || !e.getItemStack().is(net.minecraft.world.item.Items.FLINT_AND_STEEL)) return;
        var d=ledger(p.server); var t=d.realm.nearest(e.getPos().getX(),e.getPos().getZ());
        if(!level.dimension().location().toString().equals(d.realm.dimension) || t.distance(e.getPos().getX(),e.getPos().getZ())>40 || !t.ruler.equals("gondor")) return;
        try { WorldEconomy.signal(d.realm,t); d.setDirty(); MarketCommands.say(p,"На соседней заставе ответили. Подкрепление в пути."); }
        catch(IllegalArgumentException ex) { MarketCommands.say(p,ex.getMessage()); }
    }
    static void fight(net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) {
        if(!(e.getEntity() instanceof ServerPlayer p) || !e.getTarget().getTags().contains("marches_actor")) return;
        e.setCanceled(true);
        var d=ledger(p.server); var r=d.realm; var c=r.citizen(p.getStringUUID());
        for(Realm.Trip j:r.trips) {
            if(j.kind!=Realm.Passage.ARMY || !e.getTarget().getTags().contains("marches_trip_"+j.id)) continue;
            var defending=r.towns.get(j.to);
            if(!MarketCommands.allegiance(p,c).equals(defending.ruler)) return;
            if(p.getMainHandItem().isEmpty() || p.getAttackStrengthScale(.5f)<.95f) return;
            p.resetAttackStrengthTicker(); p.hurt(p.damageSources().mobAttack((net.minecraft.world.entity.LivingEntity)e.getTarget()),3);
            j.guards--; c.credit(defending,1);
            if(j.guards<=0) { r.trips.remove(j); defending.truceUntil=r.hour+48; r.report("Ополчение рассеяло отряд у "+defending.name+"."); }
            MarketCommands.say(p,"В походном отряде осталось "+j.guards+" бойцов.");
            d.setDirty(); return;
        }
    }
}
