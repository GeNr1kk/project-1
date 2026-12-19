package ru.middleearth.marches;

import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.nbt.CompoundTag;

public final class WildBeast extends PathfinderMob {
    private static final EntityDataAccessor<Boolean> WHITE=SynchedEntityData.defineId(WildBeast.class,EntityDataSerializers.BOOLEAN);
    WildBeast(EntityType<? extends WildBeast> type,Level l){super(type,l);}
    boolean grazing(){return getType()!=AshWildlife.BOAR.get();}
    void pale(boolean value){entityData.set(WHITE,value);}
    boolean pale(){return entityData.get(WHITE);}
    protected void defineSynchedData(SynchedEntityData.Builder b){super.defineSynchedData(b);b.define(WHITE,false);}
    public void addAdditionalSaveData(CompoundTag t){super.addAdditionalSaveData(t);t.putBoolean("pale",pale());}
    public void readAdditionalSaveData(CompoundTag t){super.readAdditionalSaveData(t);pale(t.getBoolean("pale"));}
    static net.minecraft.world.entity.ai.attributes.AttributeSupplier stats(boolean deer){
        return stats(deer,deer?14:22,deer?.31:.24);
    }
    static net.minecraft.world.entity.ai.attributes.AttributeSupplier stats(boolean deer,int hp,double speed){
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,hp)
            .add(Attributes.MOVEMENT_SPEED,speed).add(Attributes.ATTACK_DAMAGE,deer?1:4)
            .add(Attributes.FOLLOW_RANGE,18).build();
    }
    protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        goalSelector.addGoal(1,new AvoidEntityGoal<>(this,MordorHost.class,14,1.22,1.5));
        if(grazing()){
            goalSelector.addGoal(4,new Range.HerdGoal(this));
            goalSelector.addGoal(2,new AvoidEntityGoal<Player>(this,Player.class,10,1.1,1.4){
                public boolean canUse(){return super.canUse()&&!toAvoid.isShiftKeyDown()&&!toAvoid.isSpectator();}
            });
            goalSelector.addGoal(3,new PanicGoal(this,1.42));
        }else goalSelector.addGoal(2,new MeleeAttackGoal(this,1.26,false));
        goalSelector.addGoal(5,new WaterAvoidingRandomStrollGoal(this,.8));
        goalSelector.addGoal(6,new LookAtPlayerGoal(this,Player.class,12));
    }
    private int alarm;
    protected void customServerAiStep(){
        if(getType()==AshWildlife.HORSE.get()&&level() instanceof net.minecraft.server.level.ServerLevel server){
            Range.upgrade(this,server);return;
        }
        if(!grazing()){
            var enemy=getLastHurtByMob();
            if(enemy!=null&&enemy.isAlive()&&tickCount-getLastHurtByMobTimestamp()<100&&distanceToSqr(enemy)<144&&
                (enemy instanceof Player player&&!player.isCreative()&&!player.isSpectator()||enemy instanceof MordorHost)){
                if(getTarget()!=enemy){alarm=tickCount;setTarget(enemy);playSound(net.minecraft.sounds.SoundEvents.PIG_HURT,.85f,.65f);}
                if(tickCount==alarm+10&&distanceToSqr(enemy)>4&&hasLineOfSight(enemy)){
                    setDeltaMovement(enemy.position().subtract(position()).normalize().scale(.65).add(0,.14,0));hasImpulse=true;
                }
            }else if(getTarget()!=null){setTarget(null);getNavigation().stop();}
        }
        super.customServerAiStep();
        if(level() instanceof net.minecraft.server.level.ServerLevel l)Range.track(this,l);
    }
}
