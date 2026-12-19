package ru.middleearth.marches;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

final class WarWargModel extends EntityModel<MordorHost> {
    private final ModelPart root,head,tail;
    private final ModelPart[] paws=new ModelPart[4];
    WarWargModel(){
        MeshDefinition mesh=new MeshDefinition();
        var r=mesh.getRoot();
        r.addOrReplaceChild("body",CubeListBuilder.create()
            .texOffs(0,0).addBox(-5,4,-10,10,11,21)
            .texOffs(0,32).addBox(-6,2,-12,12,13,9)
            .texOffs(46,32).addBox(-5.5f,3,-3,11,2,10),PartPose.ZERO);
        r.addOrReplaceChild("head",CubeListBuilder.create()
            .texOffs(66,0).addBox(-5,-5,-8,10,10,9)
            .texOffs(66,20).addBox(-3,0,-14,6,5,6)
            .texOffs(94,20).addBox(-4,-9,-4,3,5,3)
            .texOffs(94,20).addBox(1,-9,-4,3,5,3),PartPose.offset(0,6,-10));
        r.addOrReplaceChild("tail",CubeListBuilder.create().texOffs(100,32).addBox(-2,-2,0,4,4,10),PartPose.offset(0,7,10));
        for(int i=0;i<4;i++)r.addOrReplaceChild("paw"+i,CubeListBuilder.create()
            .texOffs(48,46).addBox(-2,0,-2,4,12,4).texOffs(68,50).addBox(-2,9,-4,4,3,5),
            PartPose.offset(i%2==0?-3.6f:3.6f,12,i<2?-7:8));
        root=LayerDefinition.create(mesh,128,64).bakeRoot();
        head=root.getChild("head");tail=root.getChild("tail");
        for(int i=0;i<4;i++)paws[i]=root.getChild("paw"+i);
    }
    @Override public void setupAnim(MordorHost m,float walk,float amount,float age,float yaw,float pitch){
        float f=m.pose(age);
        head.xRot=pitch*Mth.DEG_TO_RAD+.35f*f;head.yRot=yaw*Mth.DEG_TO_RAD*.58f;
        tail.yRot=.25f*Mth.sin(age*.16f);tail.xRot=-.7f+.62f*f;
        for(int i=0;i<4;i++)paws[i].xRot=Mth.cos(walk*.65f)*amount*(i==0||i==3?1.1f:-1.1f)+(i<2?-.38f:.53f)*f;
        root.y=f*1.6f;
    }
    @Override public void renderToBuffer(PoseStack pose,VertexConsumer out,int light,int overlay,int tint){
        root.render(pose,out,light,overlay,tint);
    }
}
