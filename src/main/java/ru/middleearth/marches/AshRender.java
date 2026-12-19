package ru.middleearth.marches;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.*;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class AshRender {
    static ResourceLocation skin(String path){return ResourceLocation.parse("marches:textures/entity/"+path+".png");}
    @SubscribeEvent public static void register(EntityRenderersEvent.RegisterRenderers e){
        e.registerEntityRenderer(AshWildlife.WARG.get(),ctx->new MobRenderer<MordorHost,WarWargModel>(ctx,new WarWargModel(),.67f){
            final ResourceLocation texture=skin("isengard_warg");
            public ResourceLocation getTextureLocation(MordorHost mob){return texture;}
        });
        e.registerEntityRenderer(AshWildlife.GREY.get(),ctx->new MobRenderer<MordorHost,WarWargModel>(ctx,new WarWargModel(),.66f){
            final ResourceLocation texture=skin("grey_warg");
            public ResourceLocation getTextureLocation(MordorHost m){return texture;}
        });
        for(int kind=0;kind<5;kind++){
            int shape=kind==2?4:kind;
            var species=java.util.List.of(AshWildlife.STAG,AshWildlife.BOAR,AshWildlife.HORSE,AshWildlife.SHEEP,AshWildlife.HIND).get(kind);
            e.registerEntityRenderer(species.get(),ctx->new MobRenderer<WildBeast,WoodlandModel>(ctx,new WoodlandModel(shape),.53f){
                final ResourceLocation texture=skin(shape==4?"forest_hind":net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(species.get()).getPath()),white=skin("white_stag");
                public ResourceLocation getTextureLocation(WildBeast m){return m.pale()?white:texture;}
            });
        }
        host(e,AshWildlife.WIGHT.get(),"barrow_wight",1.04f,.95f);
        host(e,AshWildlife.GOBLIN.get(),"misty_goblin",.81f,1.03f);
        host(e,AshWildlife.DUN.get(),"dunland_raider",1.02f,1.1f);
        host(e,AshWildlife.HARAD.get(),"harad_lancer",1.02f,1f);
        host(e,AshWildlife.CORSAIR.get(),"umbar_corsair",.98f,1f);
        host(e,AshWildlife.TRACKER.get(),"morgai_tracker",.84f,1f);
        host(e,AshWildlife.URUK.get(),"mordor_uruk",1.04f,1.1f);
        host(e,AshWildlife.TROLL.get(),"gorgoroth_troll",1.61f,1.32f);
        host(e,AshWildlife.OLOG.get(),"olog_breaker",1.68f,1.32f);
        host(e,AshWildlife.MORGUL.get(),"morgul_stalker",.90f,1.02f);
        host(e,AshWildlife.RIDER.get(),"white_hand_rider",.85f,1f);
        host(e,AshWildlife.WHITE.get(),"white_hand_vanguard",1.06f,1.11f);
        host(e,AshWildlife.EAST.get(),"rhun_axeman",1f,1.03f);
        e.registerEntityRenderer(AshWildlife.WEAVER.get(),ctx->new SpiderRenderer<Spider>(ctx){
            public ResourceLocation getTextureLocation(Spider m){return skin("ash_weaver");}
        });
        e.registerEntityRenderer(AshWildlife.MITE.get(),ctx->new EndermiteRenderer(ctx){
            public ResourceLocation getTextureLocation(Endermite m){return skin("slag_mite");}
        });
        e.registerEntityRenderer(AshWildlife.COAL.get(),ctx->new MagmaCubeRenderer(ctx){
            public ResourceLocation getTextureLocation(MagmaCube m){return skin("cinder_heart");}
        });
    }

    private static void host(EntityRenderersEvent.RegisterRenderers e,net.minecraft.world.entity.EntityType<MordorHost> type,
                             String id,float height,float breadth){
        var texture=skin(id);
        e.registerEntityRenderer(type,ctx->new HumanoidMobRenderer<MordorHost,HumanoidModel<MordorHost>>(ctx,
                new HumanoidModel<MordorHost>(ctx.bakeLayer(net.minecraft.client.model.geom.ModelLayers.ZOMBIE)){
                    @Override public void setupAnim(MordorHost m,float walk,float amount,float age,float yaw,float pitch){
                        super.setupAnim(m,walk,amount,age,yaw,pitch);
                        float f=m.pose(age);
                        if(f<=0)return;
                        if(m.is(AshWildlife.WIGHT)){
                            rightArm.xRot=leftArm.xRot=-1.65f*f;leftArm.zRot=-.76f*f;rightArm.zRot=.76f*f;head.xRot=-.43f*f;
                        }else if(m.is(AshWildlife.HARAD)||m.is(AshWildlife.GOBLIN)){
                            rightArm.xRot=-1.65f*f;leftArm.xRot=-1.48f*f;rightArm.yRot=-.75f*f;body.yRot=.56f*f;
                        }else if(m.is(AshWildlife.CORSAIR)){
                            rightArm.xRot=-2.5f*f;rightArm.zRot=-1.2f*f;body.yRot=-.5f*f;
                        }else if(m.is(AshWildlife.OLOG)||m.is(AshWildlife.TROLL)){
                            rightArm.xRot=leftArm.xRot=-2.85f*f;rightArm.zRot=.34f*f;leftArm.zRot=-.34f*f;head.xRot-=.28f*f;
                        }else if(m.is(AshWildlife.EAST)){
                            rightArm.zRot=1.48f*f;rightArm.xRot=-.73f*f;body.yRot=.65f*f;leftArm.xRot=-1.1f*f;
                        }else if(m.is(AshWildlife.WHITE)){
                            leftArm.xRot=-1.55f*f;rightArm.xRot=-2.4f*f;leftArm.yRot=.6f*f;
                        }else if(m.is(AshWildlife.MORGUL)){
                            head.xRot+=.42f*f;rightArm.xRot=.98f*f;leftArm.xRot=-1.32f*f;body.yRot=-.59f*f;
                        }else{
                            rightArm.xRot=-2.2f*f;leftArm.xRot=-1.4f*f;head.xRot+=.16f*f;
                        }
                    }
                },.48f*height){
            public ResourceLocation getTextureLocation(MordorHost mob){return texture;}
            protected void scale(MordorHost mob,PoseStack pose,float partial){pose.scale(height*breadth,height,height*breadth);}
        });
    }
    private static final java.util.Map<String,ResourceLocation> TRADES=new java.util.HashMap<>();
    private static final java.util.Map<String,ResourceLocation> TITLES=new java.util.HashMap<>();
    static {
        for(String id:"grower brewer farmer miner mason builder miller cook smith innkeeper carpenter saddler toolmaker millhand ovenkeeper baker florist butcher greengrocer fishmonger bartender meadhost farmhand orcharder lumberman trader merchant vintner guard archer commander captain lord soldier warrior knight scout apprentice bard guild armourer axeman bandit bearer berserker blowgunner bombardier brute champion chief chieftain corsair crossbower hunter huntsman hutmaker keeper levyman marine marshal mercenary renegade sapper scavenger shaman shieldmaiden shirriff slave slaver spy stablemaster thrower vinehand vinekeeper warden warlord".split(" "))
            TRADES.put(id,skin("trades/"+id));
        for(var job:Profession.values())
            TITLES.put(job.title.toLowerCase(java.util.Locale.ROOT),java.util.Objects.requireNonNull(TRADES.get(job.name().toLowerCase(java.util.Locale.ROOT))));
        TITLES.put("комендант",TRADES.get("commander"));
        TITLES.put("ученик",TRADES.get("apprentice"));
        TITLES.put("странствующий музыкант",TRADES.get("bard"));
        TITLES.put("поверенный торгового дома",TRADES.get("guild"));
    }
    private static ResourceLocation rank(String id){
        String role=id.substring(id.lastIndexOf('_')+1);
        return TRADES.get(role.equals("blacksmith")?"smith":role);
    }

    @SubscribeEvent public static void layers(EntityRenderersEvent.AddLayers e){
        for(var type:e.getEntityTypes()){
            var key=BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if(!key.getNamespace().equals("lotr"))continue;
            var mark=rank(key.getPath());
            EntityRenderer<?> renderer=e.getRenderer(type);
            if(renderer instanceof LivingEntityRenderer<?,?> living && living.getModel() instanceof HumanoidModel<?>)
                attach(living,mark);
        }
    }
    private static <T extends LivingEntity,M extends EntityModel<T>> void attach(LivingEntityRenderer<T,M> renderer,ResourceLocation mark){
        var layer=new RenderLayer<T,M>(renderer){
            public void render(PoseStack pose,MultiBufferSource buffers,int light,T mob,float swing,float speed,float partial,float age,float yaw,float pitch){
                if(mob.isInvisible())return;
                var actual=mark;
                var custom=mob.getCustomName();
                if(custom!=null){
                    String label=custom.getString();
                    int split=label.lastIndexOf(" · ");
                    var role=(split<0?label:label.substring(split+3)).toLowerCase(java.util.Locale.ROOT);
                    if(role.equals("ребёнок"))return;
                    actual=TITLES.getOrDefault(role,mark);
                }
                if(actual==null)return;
                pose.pushPose();
                pose.translate(0,0,-.004);
                pose.scale(1.012f,1.002f,1.012f);
                renderColoredCutoutModel(getParentModel(),actual,pose,buffers,light,mob,-1);
                pose.popPose();
            }
        };
        ((ru.middleearth.marches.mixin.RankLayer)renderer).marches$add(layer);
    }
}
