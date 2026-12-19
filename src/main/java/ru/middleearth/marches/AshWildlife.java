package ru.middleearth.marches;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.*;
import net.neoforged.neoforge.registries.DeferredRegister;

final class AshWildlife {
    static final DeferredRegister<EntityType<?>> TYPES=DeferredRegister.create(Registries.ENTITY_TYPE,"marches");
    static final Supplier<EntityType<Spider>> WEAVER=TYPES.register("ash_weaver",()->EntityType.Builder
        .<Spider>of(Spider::new,MobCategory.MONSTER).sized(1.4f,.9f).clientTrackingRange(8).build("marches:ash_weaver"));
    static final Supplier<EntityType<Endermite>> MITE=TYPES.register("slag_mite",()->EntityType.Builder
        .<Endermite>of(Endermite::new,MobCategory.MONSTER).sized(.4f,.3f).clientTrackingRange(6).build("marches:slag_mite"));
    static final Supplier<EntityType<MagmaCube>> COAL=TYPES.register("cinder_heart",()->EntityType.Builder
        .<MagmaCube>of(MagmaCube::new,MobCategory.MONSTER).fireImmune().sized(.52f,.52f).clientTrackingRange(8).build("marches:cinder_heart"));

    static final Supplier<EntityType<MordorHost>> TRACKER=host("morgai_tracker",.54f,1.62f);
    static final Supplier<EntityType<MordorHost>> URUK=host("mordor_uruk",.7f,2f);
    static final Supplier<EntityType<MordorHost>> TROLL=host("gorgoroth_troll",1.35f,3.15f);
    static final Supplier<EntityType<MordorHost>> OLOG=host("olog_breaker",1.42f,3.32f);
    static final Supplier<EntityType<MordorHost>> MORGUL=host("morgul_stalker",.61f,1.75f);
    static final Supplier<EntityType<MordorHost>> RIDER=host("white_hand_rider",.56f,1.64f);
    static final Supplier<EntityType<MordorHost>> WARG=host("isengard_warg",1.03f,1.33f);
    static final Supplier<EntityType<MordorHost>> WHITE=host("white_hand_vanguard",.72f,2.06f);
    static final Supplier<EntityType<MordorHost>> EAST=host("rhun_axeman",.62f,1.93f);
    static final Supplier<EntityType<MordorHost>> WIGHT=host("barrow_wight",.62f,1.98f);
    static final Supplier<EntityType<MordorHost>> GOBLIN=host("misty_goblin",.54f,1.54f);
    static final Supplier<EntityType<MordorHost>> GREY=host("grey_warg",1.03f,1.33f);
    static final Supplier<EntityType<MordorHost>> DUN=host("dunland_raider",.65f,1.92f);
    static final Supplier<EntityType<MordorHost>> HARAD=host("harad_lancer",.62f,1.92f);
    static final Supplier<EntityType<MordorHost>> CORSAIR=host("umbar_corsair",.62f,1.85f);
    static final Supplier<EntityType<WildBeast>> STAG=animal("woodland_stag",1.75f);
    static final Supplier<EntityType<WildBeast>> BOAR=animal("woodland_boar",1.03f);
    static final Supplier<EntityType<WildBeast>> HORSE=animal("rohan_horse",1.85f);
    static final Supplier<EntityType<WildBeast>> SHEEP=animal("mountain_sheep",1.12f);
    static final Supplier<EntityType<WildBeast>> HIND=animal("forest_hind",1.56f);
    private static Supplier<EntityType<WildBeast>> animal(String name,float h){
        return TYPES.register(name,()->EntityType.Builder.<WildBeast>of(WildBeast::new,MobCategory.CREATURE)
            .sized(.96f,h).clientTrackingRange(8).build("marches:"+name));
    }
    private static Supplier<EntityType<MordorHost>> host(String name,float width,float height){
        return TYPES.register(name,()->EntityType.Builder.<MordorHost>of(MordorHost::new,MobCategory.MONSTER)
            .sized(width,height).clientTrackingRange(8).build("marches:"+name));
    }
    static void register(IEventBus bus){
        TYPES.register(bus);
        bus.addListener(AshWildlife::attributes);
        bus.addListener(AshWildlife::placements);
    }
    static void attributes(EntityAttributeCreationEvent e){
        e.put(WIGHT.get(),MordorHost.stats(32,.22,4,4));
        e.put(GOBLIN.get(),MordorHost.stats(16,.28,3,2));
        e.put(GREY.get(),MordorHost.stats(24,.31,4,2));
        e.put(DUN.get(),MordorHost.stats(28,.26,5,3));
        e.put(HARAD.get(),MordorHost.stats(25,.265,4,4));
        e.put(CORSAIR.get(),MordorHost.stats(23,.28,4,2));
        e.put(HORSE.get(),WildBeast.stats(true,26,.34));e.put(SHEEP.get(),WildBeast.stats(true,12,.24));
        e.put(HIND.get(),WildBeast.stats(true,14,.32));
        e.put(STAG.get(),WildBeast.stats(true));e.put(BOAR.get(),WildBeast.stats(false));
        e.put(TRACKER.get(),MordorHost.stats(16,.28,3,1));
        e.put(URUK.get(),MordorHost.stats(26,.255,5,5));
        e.put(TROLL.get(),MordorHost.stats(54,.20,7,6));
        e.put(OLOG.get(),MordorHost.stats(68,.21,7,8));
        e.put(MORGUL.get(),MordorHost.stats(20,.29,3,2));
        e.put(RIDER.get(),MordorHost.stats(15,.26,3,2));
        e.put(WARG.get(),MordorHost.stats(22,.30,4,2));
        e.put(WHITE.get(),MordorHost.stats(30,.265,5,6));
        e.put(EAST.get(),MordorHost.stats(26,.245,4,4));
        e.put(WEAVER.get(),Spider.createAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH,22).build());
        e.put(MITE.get(),Endermite.createAttributes().add(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED,.29).build());
        e.put(COAL.get(),MagmaCube.createAttributes().build());
    }
    private static <T extends Monster> void ground(RegisterSpawnPlacementsEvent e,EntityType<T> type){
        e.register(type,SpawnPlacementTypes.ON_GROUND,Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            (kind,level,reason,pos,rng)->level.getLevel().dimension().location().toString().equals("lotr:middle_earth")
                &&rng.nextInt(kind==TROLL.get()?6:kind==OLOG.get()?4:5)==0
                &&(kind==OLOG.get()||kind==WHITE.get()?Monster.checkAnyLightMonsterSpawnRules(kind,level,reason,pos,rng)
                    :Monster.checkMonsterSpawnRules(kind,level,reason,pos,rng)),
            RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }
    static void placements(RegisterSpawnPlacementsEvent e){
        ground(e,OLOG.get());
        ground(e,MORGUL.get());
        ground(e,WARG.get());
        ground(e,WHITE.get());
        ground(e,EAST.get());
        // Retain the old entity IDs for loading earlier worlds only.
        ground(e,TRACKER.get());ground(e,URUK.get());ground(e,TROLL.get());
    }
}
