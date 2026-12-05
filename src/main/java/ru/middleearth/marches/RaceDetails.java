package ru.middleearth.marches;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.entity.*;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import ru.middleearth.marches.mixin.CharacterView;

public final class RaceDetails extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private final ModelPart ears;
    private final ModelPart tusks;
    public RaceDetails(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> renderer) {
        super(renderer);
        MeshDefinition earMesh=new MeshDefinition(), tuskMesh=new MeshDefinition();
        for (int side : new int[]{-1,1}) {
            // Sample the side/cheek of the player's own head texture.
            var ear=CubeListBuilder.create().texOffs(side<0?1:17,10)
                    .addBox(-.5F,-2,-1,1,3,2).addBox(-.5F,-3,0,1,1,1);
            earMesh.getRoot().addOrReplaceChild("ear"+side,ear,PartPose.offsetAndRotation(side*4.35F,-3,0,-.3F,0,side*.45F));
            tuskMesh.getRoot().addOrReplaceChild("tusk"+side,CubeListBuilder.create().texOffs(0,0)
                    .addBox(-.5F,-1.5F,-.5F,1,1.5F,1), PartPose.offset(side*1.8F,-.4F,-4.25F));
        }
        ears=LayerDefinition.create(earMesh,64,64).bakeRoot();
        tusks=LayerDefinition.create(tuskMesh,16,16).bakeRoot();
    }
    @Override public void render(PoseStack pose, MultiBufferSource buffers,int light,AbstractClientPlayer player,
            float limb,float amount,float partial,float age,float yaw,float pitch) {
        if(!net.neoforged.fml.ModList.get().isLoaded("lotr") || player.isInvisible() || player.isSpectator() || !getParentModel().head.visible) return;
        var character=CharacterView.marchesCharacter(player);
        if(character==null) return;
        String race=character.getString("race");
        if(!race.equals("elf") && !race.equals("orc")) return;
        boolean elf=race.equals("elf");
        var texture=elf?player.getSkin().texture():ResourceLocation.withDefaultNamespace("textures/block/quartz_block_top.png");
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        (elf?ears:tusks).render(pose,buffers.getBuffer(RenderType.entityCutoutNoCull(texture)),light,
                LivingEntityRenderer.getOverlayCoords(player,0));
        pose.popPose();
    }
}
