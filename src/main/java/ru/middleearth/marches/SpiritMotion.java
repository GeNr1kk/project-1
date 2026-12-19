package ru.middleearth.marches;

import java.util.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.joml.Matrix4f;
import static java.lang.Math.*;

/** One timestamp at windup. Both sides evaluate the same articulated pose in model units. */
final class SpiritMotion {
    record Cue(int entity,int art,long impact) implements CustomPacketPayload {
        static final Type<Cue> TYPE=new Type<>(ResourceLocation.parse("marches:spirit_motion"));
        static final StreamCodec<RegistryFriendlyByteBuf,Cue> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Cue::entity,ByteBufCodecs.VAR_INT,Cue::art,ByteBufCodecs.VAR_LONG,Cue::impact,Cue::new);
        public Type<Cue> type(){return TYPE;}
    }
    static final Map<Entity,Cue> cues=Collections.synchronizedMap(new WeakHashMap<>());
    static void network(RegisterPayloadHandlersEvent event){
        event.registrar("2").playToClient(Cue.TYPE,Cue.CODEC,(cue,ctx)->ctx.enqueueWork(()->{
            var actor=ctx.player().level().getEntity(cue.entity);
            if(actor!=null&&SpiritMesh.kind(actor.getUUID())==cue.art/3)cues.put(actor,cue);
        }));
    }
    static void begin(Entity e,int art,int ticks){
        var cue=new Cue(e.getId(),art,e.level().getGameTime()+ticks);
        cues.put(e,cue);PacketDistributor.sendToPlayersTrackingEntity(e,cue);
    }
    static SpiritMotion pose(Entity e,int k,float partial){
        var c=cues.get(e);
        long t=e.level().getGameTime();
        var pose=new SpiritMotion(k,t%6000+partial,c==null?0:c.art%3,c==null?100:t-c.impact+partial);
        if(e instanceof net.minecraft.world.entity.LivingEntity actor){
            int shock=ru.middleearth.marches.steel.Steel.pose(actor,3);
            if(shock>0)pose.base.rotateX((float)sin((shock-partial)*PI/9)*(k==3||k==9?.04f:.095f));
        }
        return pose;
    }
    final int kind,move;
    final float time,wind,hit,follow,wave;
    final Matrix4f base;
    static float smooth(float x){
        x=max(0,min(1,x));return x*x*(3-2*x);
    }
    SpiritMotion(int k,float t,int art,float dt){
        kind=k;move=art;time=t;
        wind=smooth((dt+30)/21)*(1-smooth((dt+9)/8));
        hit=smooth((dt+8)/8)*(1-smooth(dt/12));
        follow=(float)(sin(max(0,dt)*.41)*(1-smooth(dt/23)));
        wave=(float)sin(t*PI/30);
        float power=hit-.52f*wind+.17f*follow;
        float sway=(float)sin(t*PI/60);
        float yaw=move==1?.48f*power:.075f*sway;
        float rise=move==2?2.3f*power:0;
        float thrust=move==0?3.6f*power:0;
        base=new Matrix4f();
        switch(k){
            case 0->base.rotateY(yaw*.45f).rotateX(.04f*power);
            case 1->base.translate(2*sway,1.4f*wave+rise,thrust).rotateY(yaw+wave*.19f);
            case 2->base.rotateY(yaw).scale(1+.09f*hit,1+.022f*wave+.035f*power,1+.09f*hit);
            case 3->base.translate(0,.38f*abs(wave),thrust).rotateY(yaw*.45f).scale(1,1-.066f*power,1);
            case 4->base.rotateY(yaw).scale(1+.055f*wind,1+.012f*wave+.025f*power,1+.06f*wind);
            case 5->base.translate(1.5f*wave,.52f*wave+rise,thrust).rotateY(yaw+.16f*wave);
            case 6->base.translate(0,.75f*abs(wave),thrust).rotateY(yaw).rotateX(-.17f*wind+.04f*hit);
            case 7->base.translate(1.1f*sway,.92f*wave+rise,thrust).rotateZ(.09f*sway+yaw*.37f);
            case 8->base.translate(2*sway,.36f*abs(wave),thrust).rotateY(yaw*.7f);
            case 9->base.rotateY(yaw*.65f).rotateX(.075f*power).scale(1,1+.014f*wave+.018f*rise,1);
        }
    }
    Matrix4f matrix(int bone){
        var m=new Matrix4f(base);
        if(bone==0)return m;
        float s=signum((float)bone),p=hit-.58f*wind+.16f*follow;
        int b=abs(bone);
        float a=SpiritMesh.of(kind).heading;
        m.rotateY(a);
        if(b==1){
            float fold=move==0?-.91f*p:move==1?1.05f*p:.45f*hit;
            m.rotateY(SpiritMesh.angle(bone,time)+s*fold).rotateZ(s*.16f*wind);
        }else if(b==3){
            m.translate(0,30,0).rotateZ(.19f*wave+(move==1?.88f:.33f)*p)
                .rotateX((move==0?-.73f:.38f)*p).translate(0,-30,0);
        }else if(b>=10&&b<20){
            float y=kind==4?(b==11?29:21):kind==0?29:kind==9?30:kind==2?27:15;
            float x=s*(kind==0?11:kind==2||kind==9?3:7);
            float strike=move==1?p*s:move==2?wind*.75f+hit*.4f:p;
            float swing=kind==0?.16f:kind==8?.38f:.6f;
            m.translate(x,y,0).rotateX(-swing*strike+s*wave*.065f)
                .rotateZ(s*(.065f*wave+(b==11?-.72f:.6f)*strike)).translate(-x,-y,0);
        }else if(b>=20&&b<30){
            float phase=(float)(time*PI/(kind==6?13:22)+(b-20)*PI/2+(s<0?PI:0));
            float lift=max(0,(float)sin(phase));
            float y=kind==3?18:kind==6?21:14;
            m.translate(0,lift*(kind==6?3:1.6f),0).translate(0,y,0)
                .rotateX(.14f*(float)cos(phase)+p*(b==20?.25f:-.18f)).translate(0,-y,0);
        }else if(b>=30){
            float lag=(float)sin(time*.12-b*.48);
            m.translate(0,30,0).rotateZ(s*(.12f*lag+.19f*p)).rotateX(.09f*lag).translate(0,-30,0);
        }
        return m.rotateY(-a);
    }
}
