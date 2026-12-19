package ru.middleearth.marches;

import static ru.middleearth.marches.AshWildlife.*;
import net.minecraft.network.syncher.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** The Land of Shadow (VI.2) and The Black Gate Opens (V.10). */
public final class MordorHost extends Monster {
    private int rest=30, windup;
    private Vec3 aim;
    private LivingEntity marked;

    MordorHost(EntityType<? extends MordorHost> type, Level level){super(type,level);xpReward=is(OLOG)?12:is(RIDER)?2:5;}
    int fedUntil;
    private int lastCall=-200;
    private boolean tracker(){return is(GOBLIN)||getType()==AshWildlife.TRACKER.get();}
    private boolean wolf(){return is(GREY)||is(WARG);}
    private boolean troll(){return getType()==AshWildlife.TROLL.get();}
    private static final EntityDataAccessor<Boolean> CHARGING=SynchedEntityData.defineId(MordorHost.class,EntityDataSerializers.BOOLEAN);
    private int poseStart=-100;
    @Override protected void defineSynchedData(SynchedEntityData.Builder b){
        super.defineSynchedData(b);b.define(CHARGING,false);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);
        if(key==CHARGING && entityData.get(CHARGING))poseStart=tickCount;
    }
    boolean is(java.util.function.Supplier<EntityType<MordorHost>> type){return getType()==type.get();}
    float pose(float age){
        if(is(RIDER)&&getVehicle() instanceof MordorHost mount)return mount.pose(age);
        if(!entityData.get(CHARGING))return 0;
        return Math.min(1,Math.max(0,(age-poseStart)/(.72f*delay())));
    }
    int huntBonus(){
        if(is(RIDER))return 0;
        if(is(OLOG)||troll())return 12;
        if(is(WIGHT)||is(WHITE)||is(MORGUL))return 7;
        return is(WARG)||is(EAST)||is(HARAD)||is(DUN)||is(CORSAIR)?4:2;
    }
    private int delay(){
        return is(WIGHT)?28:is(HARAD)?21:is(DUN)?25:is(CORSAIR)?17:is(OLOG)?34:is(MORGUL)?16:is(WARG)?19:is(WHITE)?20:is(EAST)?22:tracker()?14:troll()?26:16;
    }
    private double reach(){
        return is(WIGHT)?5.0:is(HARAD)?4.5:is(DUN)?3.25:is(CORSAIR)?6.0:is(GREY)?4.8:is(OLOG)?3.3:is(MORGUL)?2.65:is(WARG)?4.2:is(WHITE)?2.8:is(EAST)?3:tracker()?16:troll()?2.85:7;
    }
    private String faction(){
        return is(HARAD)||is(CORSAIR)?"harad":is(DUN)?"isengard":is(EAST)?"east":is(WHITE)||is(WARG)||is(RIDER)?"isengard":"mordor";
    }
    @Override public boolean canControlVehicle(){
        return !is(RIDER)&&super.canControlVehicle();
    }
    @Override protected Vec3 getPassengerAttachmentPoint(Entity passenger,EntityDimensions size,float scale){
        if(is(WARG))return new Vec3(0,(.84-pose(tickCount)*.10)*scale,0);
        return super.getPassengerAttachmentPoint(passenger,size,scale);
    }
    private void equip(Item item){
        // Keep melee damage in the encounter table, independent of item attributes.
        var hand=new ItemStack(item);
        hand.set(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS,
            net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY);
        setItemSlot(EquipmentSlot.MAINHAND,hand);
        setDropChance(EquipmentSlot.MAINHAND,0);
    }
    @Override public SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor world,
            net.minecraft.world.DifficultyInstance difficulty,MobSpawnType reason,SpawnGroupData group){
        var data=super.finalizeSpawn(world,difficulty,reason,group);
        if(is(GOBLIN))equip(Items.BOW);
        if(is(DUN))equip(Items.IRON_AXE);
        if(is(CORSAIR))equip(Items.IRON_SWORD);
        if(is(HARAD))equip(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse("lotr:spear_iron")));
        if(is(EAST))equip(Items.IRON_AXE);
        if(is(WHITE)||is(MORGUL))equip(Items.IRON_SWORD);
        if(is(WARG)&&!isVehicle()){
            var rider=RIDER.get().create(level());
            if(rider!=null){
                rider.moveTo(getX(),getY(),getZ(),getYRot(),0);
                rider.equip(Items.STONE_SWORD);
                rider.startRiding(this,true);
            }
        }
        return data;
    }
    private boolean inArc(ServerPlayer p,double radius,double cosine){
        Vec3 dir=aim.subtract(position()).multiply(1,0,1).normalize();
        Vec3 delta=p.position().subtract(position()).multiply(1,0,1);
        return distanceTo(p)<=radius && hasLineOfSight(p) && (delta.lengthSqr()<.04||dir.dot(delta.normalize())>=cosine);
    }
    private void arc(ServerLevel world,double radius,double cosine,int damage){
        for(var p:world.getEntitiesOfClass(ServerPlayer.class,getBoundingBox().inflate(radius),this::enemy)){
            if(inArc(p,radius,cosine)&&p.hurt(damageSources().mobAttack(this),damage)){
                p.knockback(is(OLOG)?1.3:.48,getX()-p.getX(),getZ()-p.getZ());
                if(is(OLOG))p.setDeltaMovement(p.getDeltaMovement().add(0,.18,0));
            }
        }
    }
    private void signal(ServerLevel world){
        if(windup%4!=0)return;
        if(is(WIGHT)){
            for(int k=0;k<24;k++)world.sendParticles(ParticleTypes.SOUL,getX()+Math.cos(k*Math.PI/12)*5,getY()+.22,getZ()+Math.sin(k*Math.PI/12)*5,1,0,0,0,0);
            return;
        }
        if(is(CORSAIR)||is(HARAD)){
            var line=aim.subtract(getEyePosition()).normalize();
            for(int k=1;k<=10;k++){
                var q=getEyePosition().add(line.scale(k*reach()/10));
                world.sendParticles(ParticleTypes.CRIT,q.x,q.y,q.z,1,0,0,0,0);
            }
            return;
        }
        if(!(is(EAST)||is(OLOG)||is(DUN)))return;
        double heading=Math.atan2(aim.z-getZ(),aim.x-getX()),half=is(OLOG)?.64:1.34;
        for(int i=-6;i<=6;i++){
            double a=heading+half*i/6;
            world.sendParticles(ParticleTypes.CRIT,getX()+Math.cos(a)*reach(),getY()+.18,getZ()+Math.sin(a)*reach(),1,0,0,0,0);
        }
    }
    private boolean enemy(Player player){
        return player instanceof ServerPlayer p && !p.isCreative() && !p.isSpectator()
            && !faction().equals(Marches.ledger(p.server).realm.citizen(p.getStringUUID()).oath);
    }
    @Override protected void registerGoals(){
        goalSelector.addGoal(0,new FloatGoal(this));
        if(is(GREY))targetSelector.addGoal(2,new NearestAttackableTargetGoal<>(this,WildBeast.class,18,true,false,
            prey->tickCount>=fedUntil&&prey instanceof WildBeast beast&&beast.grazing()&&Range.inHunt(this,beast)));
        goalSelector.addGoal(2,new MeleeAttackGoal(this,1.0,false){
            @Override public boolean canUse(){return !isPassenger()&&!stepping()&&!Arms.broken(MordorHost.this)&&windup==0&&rush==0&&follow==0&&super.canUse();}
            @Override public boolean canContinueToUse(){return !isPassenger()&&!stepping()&&!Arms.broken(MordorHost.this)&&windup==0&&rush==0&&follow==0&&super.canContinueToUse();}
        });
        goalSelector.addGoal(5,new WaterAvoidingRandomStrollGoal(this,.8){
            @Override public boolean canUse(){return getTarget()==null&&!isPassenger()&&super.canUse();}
            @Override public boolean canContinueToUse(){return getTarget()==null&&!isPassenger()&&super.canContinueToUse();}
        });
        goalSelector.addGoal(6,new LookAtPlayerGoal(this,Player.class,10));
        targetSelector.addGoal(1,new NearestAttackableTargetGoal<>(this,Player.class,10,true,false,
            p->p instanceof Player player&&enemy(player)));
    }
    static net.minecraft.world.entity.ai.attributes.AttributeSupplier stats(double hp,double speed,double damage,double armor){
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,hp).add(Attributes.MOVEMENT_SPEED,speed)
            .add(Attributes.ATTACK_DAMAGE,damage).add(Attributes.ARMOR,armor).add(Attributes.FOLLOW_RANGE,26).build();
    }
    private int flankUntil,readAgain;
    private net.minecraft.core.BlockPos flankGoal;
    private boolean stepping(){return tickCount<flankUntil;}
    private boolean adjust(Player player){
        if(stepping()){
            if(getNavigation().isDone()&&tickCount==flankUntil-11)getNavigation().moveTo(flankGoal.getX()+.5,flankGoal.getY(),flankGoal.getZ()+.5,1.12);
            return true;
        }
        if(tickCount<readAgain||isPassenger()||rush>0||follow>0||windup>0)return false;
        readAgain=tickCount+24;
        double distance=distanceTo(player);
        if(distance<1.3||distance>13)return false;
        var nav=getNavigation();
        if(player.getUseItem().getUseAnimation()==UseAnim.BOW&&!tracker()&&distance>4){
            nav.moveTo(player,is(MORGUL)||is(WARG)?1.32:1.13);return false;
        }
        boolean retreat=tracker()&&distance<5;
        boolean circle=player.isBlocking()&&!is(WHITE)&&!troll()&&!is(OLOG)&&distance<6;
        boolean avoid=!tracker()&&getHealth()<getMaxHealth()*.32&&distance<3&&tickCount%3!=0;
        if(!retreat&&!circle&&!avoid)return false;
        var offset=position().subtract(player.position()).multiply(1,0,1).normalize();
        if(circle)offset=offset.yRot((getId()&1)==0?1.23f:-1.23f);
        var dest=player.position().add(offset.scale(circle?2.8:distance+2.2));
        var pos=net.minecraft.core.BlockPos.containing(dest);
        if(!level().hasChunkAt(pos)||!level().getFluidState(pos).isEmpty())return false;
        var path=nav.createPath(pos,0);
        if(path==null||!path.canReach()||!nav.moveTo(path,1.12))return false;
        flankGoal=pos;flankUntil=tickCount+12;return true;
    }
    @Override protected void customServerAiStep(){
        super.customServerAiStep();
        var target=getTarget();
        if(is(GREY)&&level() instanceof ServerLevel l)Range.track(this,l);
        if(is(GREY)&&target instanceof WildBeast prey&&!Range.inHunt(this,prey)){
            setTarget(null);getNavigation().stop();return;
        }
        if(is(WIGHT)&&level().isDay()&&level().canSeeSky(blockPosition())){
            if(tickCount%20==0)hurt(damageSources().magic(),4);
            setTarget(null);getNavigation().stop();windup=0;entityData.set(CHARGING,false);return;
        }
        if((is(GREY)||is(GOBLIN))&&target!=null&&tickCount-lastCall>160&&hasLineOfSight(target)){
            lastCall=tickCount;
            if(is(GREY))playSound(SoundEvents.WOLF_HOWL,.75f,.85f);
            for(var ally:level().getEntitiesOfClass(MordorHost.class,getBoundingBox().inflate(14),
                m->m!=this&&m.getTarget()==null&&m.getType()==getType()&&m.tickCount>=m.fedUntil)){
                if(ally.hasLineOfSight(target)){ally.setTarget(target);ally.lastCall=ally.tickCount;}
            }
        }
        if(isPassenger()||!(target instanceof Player player)||!target.isAlive()||!enemy(player)||!hasLineOfSight(target)){
            follow=0;windup=0;marked=null;entityData.set(CHARGING,false);if(target instanceof Player pl&&!enemy(pl))setTarget(null);return;
        }
        if(Arms.broken(this)){
            marked=null;windup=rush=follow=0;entityData.set(CHARGING,false);
            getNavigation().stop();rest=Math.max(rest,10);return;
        }
        if(adjust(player))return;
        var world=(ServerLevel)level();
        if(rest>0){rest--;return;}
        if(windup==0){
            if(distanceTo(target)>reach())return;
            marked=target;aim=target.getBoundingBox().getCenter();
            windup=delay();entityData.set(CHARGING,true);
            playSound(tracker()?SoundEvents.SKELETON_AMBIENT:troll()?SoundEvents.RAVAGER_ROAR:SoundEvents.ZOMBIE_ATTACK_IRON_DOOR,.55f,.8f);
        }
        if(marked!=target){windup=0;entityData.set(CHARGING,false);return;}
        signal(world);
        getNavigation().stop();
        getLookControl().setLookAt(target,35,35);
        if(wolf()){
            float yaw=(float)Math.toDegrees(Math.atan2(aim.z-getZ(),aim.x-getX()))-90;
            setYRot(yaw);yBodyRot=yaw;yHeadRot=yaw;
        }
        if(troll()&&windup%3==0)for(int i=0;i<20;i++){
            double a=Math.PI*i/10;
            world.sendParticles(ParticleTypes.ASH,getX()+Math.cos(a)*3,getY()+.3,getZ()+Math.sin(a)*3,2,.04,.05,.04,.01);
        }
        if(--windup>0)return;
        entityData.set(CHARGING,false);
        marked=null;
        swing(InteractionHand.MAIN_HAND);
        if(is(WIGHT)){
            for(var victim:world.getEntitiesOfClass(ServerPlayer.class,getBoundingBox().inflate(5),this::enemy)){
                if(distanceToSqr(victim)<=25&&hasLineOfSight(victim)&&victim.hurt(damageSources().mobAttack(this),4)){
                    victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.WEAKNESS,65,0));
                    victim.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,45,0));
                }
            }
            rest=112;
        }else if(is(HARAD)){
            if(inArc((ServerPlayer)player,4.7,.94)&&player.hurt(damageSources().mobAttack(this),7))
                player.knockback(.5,getX()-player.getX(),getZ()-player.getZ());
            rest=84;
        }else if(is(CORSAIR)){
            if(inArc((ServerPlayer)player,6.2,.88)&&player.hurt(damageSources().mobAttack(this),3)){
                var pull=position().subtract(player.position()).multiply(1,0,1).normalize().scale(.49);
                player.setDeltaMovement(pull.add(0,.12,0));player.hurtMarked=true;
            }
            rest=98;
        }else if(is(DUN)){
            if(inArc((ServerPlayer)player,3.5,.2)&&player.isBlocking())((ServerPlayer)player).disableShield();
            else arc(world,3.5,.2,7);
            rest=100;
        }else if(is(OLOG)){
            arc(world,3.65,.80,10);rest=115;
            playSound(SoundEvents.RAVAGER_ATTACK,1,.68f);
        }else if(is(MORGUL)){
            if(inArc((ServerPlayer)player,3,.25)&&player.hurt(damageSources().mobAttack(this),4))
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN,42,0));
            Vec3 back=position().subtract(aim).multiply(1,0,1).normalize();
            setDeltaMovement(back.scale(.47).add(0,.18,0));hasImpulse=true;rest=90;
        }else if(is(EAST)){
            arc(world,3.3,.22,7);rest=94;
        }else if(is(WHITE)){
            if(inArc((ServerPlayer)player,3.1,.4)){
                if(player.isBlocking())((ServerPlayer)player).disableShield();
                else if(player.hurt(damageSources().mobAttack(this),4))player.knockback(.3,getX()-player.getX(),getZ()-player.getZ());
                follow=13;
            }
            rest=105;
        }else if(is(RIDER)){
            if(inArc((ServerPlayer)player,2.6,0))player.hurt(damageSources().mobAttack(this),4);
            rest=86;
        }else if(tracker()){
            var shot=new Arrow(world,this,new ItemStack(Items.ARROW),null);
            Vec3 d=aim.subtract(shot.position());
            shot.shoot(d.x,d.y+d.horizontalDistance()*.08,d.z,1.35f,2);
            shot.setBaseDamage(2);
            shot.pickup=net.minecraft.world.entity.projectile.AbstractArrow.Pickup.DISALLOWED;
            world.addFreshEntity(shot);
            rest=76;
        }else if(troll()){
            world.sendParticles(ParticleTypes.POOF,getX(),getY()+.2,getZ(),25,1.6,.15,1.6,.03);
            for(var victim:world.getEntitiesOfClass(ServerPlayer.class,getBoundingBox().inflate(3),this::enemy)){
                if(victim.onGround()&&distanceTo(victim)<=3.2&&hasLineOfSight(victim)
                    &&victim.hurt(damageSources().mobAttack(this),8))
                    victim.knockback(.8,getX()-victim.getX(),getZ()-victim.getZ());
            }
            rest=105;
        }else{
            Vec3 d=aim.subtract(position()).multiply(1,0,1).normalize();
            setDeltaMovement(d.scale(wolf()?.91:.84).add(0,wolf()?.38:.16,0));hasImpulse=true;
            rush=wolf()?11:8;rest=88;
        }
    }
    private int rush,follow;
    @Override public void tick(){
        super.tick();
        if(is(RIDER)&&getVehicle() instanceof MordorHost mount){
            setYRot(mount.getYRot());yBodyRot=mount.yBodyRot;yHeadRot=mount.yHeadRot;
        }
        if(level().isClientSide)return;
        if(follow>0&&--follow==0&&getTarget() instanceof ServerPlayer victim&&enemy(victim)&&inArc(victim,3,.25)){
            swing(InteractionHand.MAIN_HAND);
            victim.hurt(damageSources().mobAttack(this),5);
        }
        if(rush>0){
            rush--;
            if(getTarget() instanceof ServerPlayer p&&enemy(p)&&distanceTo(p)<2&&hasLineOfSight(p)){
                if(is(WARG)&&getFirstPassenger() instanceof Mob rider)rider.swing(InteractionHand.MAIN_HAND);
                if(p.hurt(damageSources().mobAttack(this),is(WARG)&&isVehicle()?7:6))p.knockback(.65,getX()-p.getX(),getZ()-p.getZ());
                rush=0;
            }
        }
    }
}
