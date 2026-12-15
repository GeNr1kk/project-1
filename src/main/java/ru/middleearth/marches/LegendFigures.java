package ru.middleearth.marches;

import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import static ru.middleearth.marches.SpiritMesh.*;
import static java.lang.Math.*;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class LegendFigures {
    private static final ResourceLocation WING=ResourceLocation.fromNamespaceAndPath("marches","textures/entity/legends/moonwing.png");
    private static void vertex(VertexConsumer out,PoseStack.Pose pose,Face face,Point point,TextureAtlasSprite sprite,int light){
        var p=point.p();var n=face.normal();
        float u=point.u(),v=point.v();
        if(sprite!=null){u=sprite.getU(.004f+.992f*u);v=sprite.getV(.004f+.992f*v);}
        out.addVertex(pose,(float)p.x,(float)p.y,(float)p.z).setColor(-1).setUv(u,v)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose,(float)n.x,(float)n.y,(float)n.z);
    }
    private static void render(int i,PoseStack ps,MultiBufferSource buffers,int light,SpiritMotion motion){
        var atlas=Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        var out=buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        int bone=Integer.MIN_VALUE; boolean wing=false;
        ps.pushPose();
        for(var f:of(i).faces){
            if(f.bone()!=bone){
                ps.popPose();ps.pushPose();bone=f.bone();
                ps.mulPose(motion.matrix(bone));
            }
            if(wing!=(f.tile()==Tile.WING)){
                wing=!wing;
                out=buffers.getBuffer(RenderType.entityCutoutNoCull(wing?WING:InventoryMenu.BLOCK_ATLAS));
            }
            var sprite=f.tile()==Tile.WING?null:atlas.apply(f.tile().id);
            int lit=f.tile().luminous()||sprite==null?LightTexture.FULL_BRIGHT:light;
            var pose=ps.last();
            vertex(out,pose,f,f.a(),sprite,lit);vertex(out,pose,f,f.b(),sprite,lit);
            vertex(out,pose,f,f.c(),sprite,lit);vertex(out,pose,f,f.d(),sprite,lit);
        }
        ps.popPose();
    }
    static void preview(GuiGraphics g,int i){
        if(i<0||i>=SIZE.length)return;
        g.flush();var ps=g.pose();ps.pushPose();
        float t=(net.minecraft.Util.getMillis()%1000000)/50f;
        float scale=i==3||i==5?5.45f:5.6f;
        ps.translate(926,i==5?365:i==3?390:413,220);
        ps.scale(scale,-scale,scale);
        ps.mulPose(Axis.XP.rotationDegrees(7));
        ps.mulPose(Axis.YP.rotationDegrees((i==5||i==6||i==3?-9:9)+(float)sin(t*.035)*15));
        render(i,ps,g.bufferSource(),LightTexture.FULL_BRIGHT,new SpiritMotion(i,t,((int)t/80)%3,t%80-43));
        ps.popPose();g.flush();
    }
    @SubscribeEvent public static void draw(RenderLivingEvent.Pre<?,?> event){
        var mob=event.getEntity();int i=kind(mob.getUUID());
        if(i<0)return;
        event.setCanceled(true);
        var ps=event.getPoseStack();ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-mob.getYRot()));
        ps.scale(SIZE[i],SIZE[i],SIZE[i]);
        render(i,ps,event.getMultiBufferSource(),LightTexture.pack(max(13,LightTexture.block(event.getPackedLight())),LightTexture.sky(event.getPackedLight())),SpiritMotion.pose(mob,i,event.getPartialTick()));
        ps.popPose();
    }
}
