package ru.middleearth.marches.steel;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import static java.lang.Math.*;

/** Local rotations relative to the walking cycle. Angles are radians. */
public final class CombatPose {
    private record Key(float lift,float cross,float roll,float turn,float lean,float bend){}
    private static final Key REST=new Key(0,0,0,0,0,0);
    private static final Key[][] clips={
        {},
        {new Key(-.86f,.16f,.22f,.26f,.02f,.14f),new Key(-1.59f,-.09f,.02f,-.43f,.21f,.29f),new Key(-1.04f,-.21f,.14f,-.19f,.10f,.13f)},
        {new Key(-2.53f,.47f,1.14f,.69f,-.12f,.23f),new Key(-1.63f,-.18f,.38f,-.34f,.19f,.41f),new Key(-.83f,-1.03f,-.39f,-.82f,.31f,.31f)},
        {new Key(-3.06f,.13f,.38f,.42f,-.31f,.29f),new Key(-1.97f,-.17f,.12f,-.12f,.22f,.48f),new Key(-.52f,-.49f,-.15f,-.51f,.52f,.38f)},
        {new Key(-.67f,.21f,.12f,.65f,-.13f,.33f),new Key(-1.61f,-.17f,.04f,-.59f,.31f,.49f),new Key(-1.49f,-.21f,.15f,-.43f,.24f,.39f)},
        {new Key(-2.31f,.23f,.38f,.34f,-.09f,.25f),new Key(-1.72f,-.15f,.25f,-.24f,.14f,.32f),new Key(-1.12f,-.58f,-.08f,-.46f,.23f,.23f)}
    };
    private static float ease(float x){return x*x*(3-2*x);}
    private static float mix(float a,float b,float x){return a+(b-a)*x;}
    private static Key sample(Key a,Key b,float t){
        float f=ease(t);
        return new Key(mix(a.lift,b.lift,f),mix(a.cross,b.cross,f),mix(a.roll,b.roll,f),
            mix(a.turn,b.turn,f),mix(a.lean,b.lean,f),mix(a.bend,b.bend,f));
    }
    public static void apply(HumanoidModel<?> model,LivingEntity e,float age){
        boolean hero=e instanceof Player;
        if(!hero&&!(e instanceof net.minecraft.world.entity.monster.Enemy))return;
        if(!e.isAlive()||e.isSleeping()||e.isFallFlying()||e.isSwimming()||e.isAutoSpinAttack())return;
        float partial=max(0,min(1,age-e.tickCount));
        int sign=e.getMainArm()==HumanoidArm.RIGHT?1:-1;
        var main=sign>0?model.rightArm:model.leftArm;
        var other=sign>0?model.leftArm:model.rightArm;
        var forward=sign>0?model.leftLeg:model.rightLeg;
        var back=sign>0?model.rightLeg:model.leftLeg;
        var type=Steel.style(e);
        float swing=e.getAttackAnim(partial);
        int step=Steel.pose(e,0);
        if(e.isBlocking()){
            boolean primary=e.getUsedItemHand()==InteractionHand.MAIN_HAND;
            var brace=primary?main:other;
            int side=primary?sign:-sign;
            float lift=min(1,(e.getTicksUsingItem()+partial)/5f);
            float shock=pulse(e,1,partial)+pulse(e,2,partial)*1.45f;
            brace.xRot=mix(brace.xRot,-1.38f-.35f*shock,lift);
            brace.yRot=-side*(.49f+.14f*shock)*lift;
            brace.zRot=side*.16f*lift;
            model.body.yRot-=side*.38f*lift;
            model.body.xRot+=(.16f-.29f*shock)*lift;
            if(!primary)main.xRot-=.6f*lift;
            if(!e.isPassenger()){forward.xRot-=.28f*lift;back.xRot+=.19f*lift;}
        }else if(swing>0&&type!=Steel.Style.NONE&&!e.isUsingItem()&&e.swingingArm==InteractionHand.MAIN_HAND
                &&(hero||Steel.host.animated(e))){
            var keys=clips[type.ordinal()];
            float t=min(1,swing);
            float power=ease(min(1,min(t/.19f,(1-t)/.28f)));
            Key k=t<.29f?sample(REST,keys[0],t/.29f):t<.54f?sample(keys[0],keys[1],(t-.29f)/.25f):
                t<.75f?sample(keys[1],keys[2],(t-.54f)/.21f):sample(keys[2],REST,(t-.75f)/.25f);
            int direction=sign*(step==2&&type==Steel.Style.BLADE?-1:1);
            float weight=step==3?1.17f:1;
            main.xRot=mix(main.xRot,k.lift,power);
            main.yRot=mix(main.yRot,k.cross*direction,power);
            main.zRot=mix(main.zRot,k.roll*direction,power);
            model.body.yRot=mix(model.body.yRot,k.turn*direction*weight,power);
            model.body.xRot+=k.lean*weight;
            model.head.yRot-=k.turn*direction*.44f;
            model.head.xRot-=k.lean*.53f;
            if(type==Steel.Style.HEAVY&&e.getOffhandItem().isEmpty()){
                other.xRot=mix(other.xRot,k.lift+.2f,power);
                other.yRot=sign*.52f*power;
            }else{
                other.xRot=mix(other.xRot,type==Steel.Style.GUARD?-1.22f:type==Steel.Style.FIST?-1.12f:-.44f,power);
                other.zRot-=sign*(type==Steel.Style.REACH?.67f:.29f)*power;
            }
            if(!e.isPassenger()){forward.xRot-=k.bend;back.xRot+=k.bend*.74f;}
        }
        // School accents combine with the equipment clip and mirror with handedness.
        int school=Steel.host.school(e);
        float accent=(float)sin(PI*swing);
        if(!e.isUsingItem()&&accent>0&&type!=Steel.Style.NONE){
            switch(school){
                case 1 -> {other.xRot-=.29f*accent;model.body.yRot+=.09f*sign*accent;}
                case 2 -> {main.zRot+=sign*.47f*accent;model.body.xRot+=.11f*accent;}
                case 3 -> {main.yRot-=sign*.27f*accent;other.zRot-=sign*.26f*accent;}
                case 4 -> {model.head.xRot+=.22f*accent;model.body.xRot+=.26f*accent;}
                case 5 -> {model.body.yRot-=.34f*sign*accent;other.xRot-=.48f*accent;}
                case 6 -> {other.zRot-=sign*.51f*accent;main.yRot+=sign*.19f*accent;}
                case 7 -> {main.xRot-=.32f*accent;model.body.xRot+=.19f*accent;}
                case 8 -> {model.body.xRot+=.3f*accent;main.yRot-=sign*.32f*accent;}
            }
        }
        float release=pulse(e,8,partial);
        if(e.getUseItem().getUseAnimation()==net.minecraft.world.item.UseAnim.BOW||release>0){
            float draw=min(1,(e.getTicksUsingItem()+partial)/20f);
            boolean off=e.isUsingItem()?e.getUsedItemHand()==InteractionHand.OFF_HAND:
                    e.getOffhandItem().getUseAnimation()==net.minecraft.world.item.UseAnim.BOW&&e.getMainHandItem().getUseAnimation()!=net.minecraft.world.item.UseAnim.BOW;
            var string=off?main:other;
            var bow=off?other:main;
            float side=off?-sign:sign;
            float pull=ease(draw);
            float full=release>0?release:1;
            model.body.yRot+=side*(.12f+.26f*pull)*full;
            bow.xRot=mix(bow.xRot,-1.57f+model.head.xRot-.13f*release,full);
            bow.yRot=mix(bow.yRot,model.head.yRot+.07f*side,full);
            string.xRot=mix(string.xRot,-1.48f+model.head.xRot-.24f*pull,full);
            string.yRot=mix(string.yRot,model.head.yRot+side*(.25f+.55f*pull+.92f*release),full);
            string.zRot+=side*(.25f*pull+.42f*release);
            if(school==6)bow.zRot+=side*.29f*full;
            if(school==3)model.head.xRot+=.09f*full;
        }
        float guard=pulse(e,4,partial);
        if(guard>0){
            main.xRot=mix(main.xRot,-1.88f,guard);
            main.yRot=mix(main.yRot,-sign*.91f,guard);
            main.zRot=sign*.69f*guard;model.body.yRot-=sign*.41f*guard;
        }
        float sideStep=pulse(e,5,partial)-pulse(e,6,partial);
        float retreat=pulse(e,7,partial);
        model.body.yRot+=sideStep*.48f;
        model.body.xRot+=abs(sideStep)*.35f-retreat*.22f;
        if(!e.isPassenger()){
            model.leftLeg.zRot+=sideStep*.49f;
            model.rightLeg.zRot+=sideStep*.49f;
            forward.xRot+=retreat*.54f;back.xRot-=retreat*.61f;
        }
        float preparation=pulse(e,9,partial);
        float finish=pulse(e,10,partial);
        if(!e.isUsingItem()&&preparation+finish>0){
            main.xRot-=preparation*(type==Steel.Style.HEAVY?1.6f:.78f)+finish*.62f;
            main.yRot+=sign*(preparation*.39f-finish*.86f);
            main.zRot+=sign*(preparation*.26f-finish*.52f);
            model.body.yRot+=sign*(preparation*.27f-finish*.47f);
            model.body.xRot+=finish*.35f;
            if(!e.isPassenger())forward.xRot-=finish*.39f;
        }
        float flinch=e.hurtTime>0?(float)sin(PI*max(0,min(1,(e.hurtTime-partial)/10f))):0;
        float stagger=pulse(e,3,partial);
        if(flinch>0||stagger>0){
            float f=flinch+.7f*stagger;
            model.body.xRot-=.28f*f;
            model.body.yRot+=(e.getId()%2==0?.32f:-.32f)*f;
            model.head.xRot-=.21f*f;
            main.zRot+=sign*.31f*f;other.zRot-=sign*.31f*f;
            if(!e.isPassenger())back.xRot+=.29f*f;
        }
        model.hat.copyFrom(model.head);
    }
    private static float pulse(LivingEntity e,int kind,float partial){
        return (float)sin(PI*max(0,Steel.pose(e,kind)-partial)/9);
    }
}
