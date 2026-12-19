package ru.middleearth.marches;

import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.*;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

final class WoodlandModel extends EntityModel<WildBeast>{
    private final ModelPart root,head;
    private final ModelPart[] legs=new ModelPart[4];
    WoodlandModel(int kind){
        boolean sheep=kind==3,deer=kind==0||kind==4;
        var mesh=new MeshDefinition();var r=mesh.getRoot();
        int y=deer?8:13,h=deer?13:7;
        r.addOrReplaceChild("body",CubeListBuilder.create().texOffs(0,0).addBox(-5,y-4,-9,10,deer?9:11,20)
            .texOffs(0,33).addBox(-2,y-1,10,4,5,3),PartPose.ZERO);
        if(sheep)r.addOrReplaceChild("fleece",CubeListBuilder.create().texOffs(0,0).addBox(-6,7,-10,12,13,21),PartPose.ZERO);
        var face=CubeListBuilder.create().texOffs(64,0).addBox(-4,-4,-6,8,8,8)
            .texOffs(65,17).addBox(-3,0,-11,6,4,5)
            .texOffs(97,0).addBox(-5,-7,-1,3,4,2).texOffs(97,0).addBox(2,-7,-1,3,4,2);
        if(deer)face.texOffs(0,40).addBox(-3,1,-2,6,10,6);
        for(int side:new int[]{-1,1}){
            if(kind==0){
                face.texOffs(100,18).addBox(side*3-1,-13,-4,2,10,2)
                    .texOffs(102,35).addBox(side<0?-8:2,-11,-4,6,2,2)
                    .texOffs(100,18).addBox(side*7-1,-16,-4,2,7,2)
                    .texOffs(100,18).addBox(side*5-1,-14,-4,1,4,2);
            }else if(sheep)face.texOffs(100,18).addBox(side*5-1,-5,-5,2,5,6);
            else if(kind==1)face.texOffs(100,18).addBox(side*3-1,-2,-10,2,5,2);
        }
        r.addOrReplaceChild("head",face,PartPose.offset(0,deer?1:13,-9));
        for(int i=0;i<4;i++)r.addOrReplaceChild("leg"+i,CubeListBuilder.create().texOffs(38,34)
            .addBox(-1.5f,0,-1.5f,3,h,3),PartPose.offset(i%2==0?-3:3,24-h,i<2?-6:8));
        root=LayerDefinition.create(mesh,128,64).bakeRoot();
        head=root.getChild("head");for(int i=0;i<4;i++)legs[i]=root.getChild("leg"+i);
    }
    public void setupAnim(WildBeast m,float walk,float amount,float age,float yaw,float pitch){
        head.xRot=Mth.DEG_TO_RAD*pitch+(amount<.07f?.22f+.22f*Mth.sin(age*.09f):.1f);
        head.yRot=Mth.DEG_TO_RAD*yaw*.65f;
        for(int i=0;i<4;i++)legs[i].xRot=Mth.cos(walk*.66f)*amount*(i==0||i==3?1.25f:-1.25f);
    }
    public void renderToBuffer(PoseStack pose,VertexConsumer out,int light,int overlay,int tint){
        root.render(pose,out,light,overlay,tint);
    }
}
