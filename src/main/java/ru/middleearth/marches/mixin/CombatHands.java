package ru.middleearth.marches.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.middleearth.marches.steel.Steel;

@Mixin(ItemInHandRenderer.class)
abstract class CombatHands {
    @Inject(method="applyItemArmAttackTransform",at=@At("TAIL"))
    private void marchesSwing(PoseStack stack,HumanoidArm arm,float swing,CallbackInfo ci){
        var p=Minecraft.getInstance().player;
        if(p==null||p.getMainArm()!=arm||swing<=0||p.isUsingItem())return;
        float wave=(float)Math.sin(Math.PI*swing);
        int sign=arm==HumanoidArm.RIGHT?1:-1;
        int step=Steel.pose(p,0);
        switch(Steel.style(p)){
            case HEAVY -> {stack.translate(0,.18*wave,-.13*wave);stack.mulPose(Axis.XP.rotationDegrees(-36*wave));}
            case REACH -> stack.translate(-sign*.13*wave,.04*wave,-.46*wave);
            case BLADE -> stack.mulPose(Axis.ZP.rotationDegrees(sign*wave*(step==2?-32:step==3?41:25)));
            case GUARD -> stack.translate(.09*sign*wave,0,-.19*wave);
            case FIST -> stack.translate(0,0,-.16*wave);
            default -> {}
        }
    }
    @Inject(method="applyItemArmTransform",at=@At("TAIL"))
    private void marchesGuard(PoseStack stack,HumanoidArm arm,float equip,CallbackInfo ci){
        var p=Minecraft.getInstance().player;
        if(p==null)return;
        if(arm==p.getMainArm()){
            float parry=Steel.pose(p,4)/9f;
            int sign=arm==HumanoidArm.RIGHT?1:-1;
            float wind=Steel.pose(p,9)/9f,finish=Steel.pose(p,10)/9f;
            stack.translate(sign*(wind*.09f-finish*.19f),.11f*wind,-.21f*finish);
            stack.mulPose(Axis.ZP.rotationDegrees(sign*(wind*17-finish*32)));
            float evade=(Steel.pose(p,5)-Steel.pose(p,6))/9f;
            stack.translate(-.23f*parry,.24f*parry-.09f*Math.abs(evade),.1f*Steel.pose(p,7)/9f);
            stack.mulPose(Axis.ZP.rotationDegrees(49*parry+19*evade));
        }
        if((p.getMainArm()==arm?p.getMainHandItem():p.getOffhandItem()).getUseAnimation()==net.minecraft.world.item.UseAnim.BOW){
            float release=Steel.pose(p,8)/9f;
            stack.translate(0,release*.058,release*.1);
            stack.mulPose(Axis.XP.rotationDegrees(-release*8));
        }
        if(!p.isBlocking()||(arm==p.getMainArm())!=(p.getUsedItemHand()==InteractionHand.MAIN_HAND))return;
        float recoil=Steel.pose(p,2)+Steel.pose(p,1)*.6f;
        stack.translate(0,-.009*recoil,.018*recoil);
        stack.mulPose(Axis.XP.rotationDegrees(-1.7f*recoil));
    }
}
