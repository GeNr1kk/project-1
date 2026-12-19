package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import static net.minecraft.world.effect.MobEffects.*;
import static ru.middleearth.marches.Lore.Art;

final class Spellcraft {
    record Pattern(int source,int target,int radius,int school) implements CustomPacketPayload {
        static final Type<Pattern> TYPE=new Type<>(ResourceLocation.parse("marches:council_pattern"));
        static final StreamCodec<RegistryFriendlyByteBuf,Pattern> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Pattern::source,ByteBufCodecs.VAR_INT,Pattern::target,
            ByteBufCodecs.VAR_INT,Pattern::radius,ByteBufCodecs.VAR_INT,Pattern::school,Pattern::new);
        public Type<Pattern> type(){return TYPE;}
    }
    private static void pattern(ServerPlayer p,Pending cast,int radius){
        var packet=new Pattern(p.getId(),cast.target.getId(),radius,Lore.school(Lore.node(cast.spell)));
        for(var viewer:p.serverLevel().players())
            if(viewer.distanceToSqr(p)<=32*32)PacketDistributor.sendToPlayer(viewer,packet);
    }
    record Cast(int spell,int face,int bonus) implements CustomPacketPayload {
        static final Type<Cast> TYPE=new Type<>(ResourceLocation.parse("marches:cast"));
        static final StreamCodec<RegistryFriendlyByteBuf,Cast> CODEC=StreamCodec.composite(
            ByteBufCodecs.VAR_INT,Cast::spell,ByteBufCodecs.VAR_INT,Cast::face,ByteBufCodecs.VAR_INT,Cast::bonus,Cast::new);
        public Type<Cast> type(){return TYPE;}
    }
    record OpenTree(boolean paths) implements CustomPacketPayload {
        static final Type<OpenTree> TYPE=new Type<>(ResourceLocation.parse("marches:open_tree"));
        static final StreamCodec<RegistryFriendlyByteBuf,OpenTree> CODEC=StreamCodec.composite(
            ByteBufCodecs.BOOL,OpenTree::paths,OpenTree::new);
        public Type<OpenTree> type(){return TYPE;}
    }
    record Swap() implements CustomPacketPayload {
        static final Type<Swap> TYPE=new Type<>(ResourceLocation.parse("marches:swap_art"));
        static final StreamCodec<RegistryFriendlyByteBuf,Swap> CODEC=StreamCodec.unit(new Swap());
        public Type<Swap> type(){return TYPE;}
    }
    private static final ResourceLocation BOOK=ResourceLocation.parse("marches:grimoire");
    static boolean holding(Player p){
        return p.isHolding(stack->BOOK.equals(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem())));
    }
    static void network(RegisterPayloadHandlersEvent event){
        event.registrar("2").playToServer(Swap.TYPE,Swap.CODEC,(packet,ctx)->ctx.enqueueWork(()->{
            if(!(ctx.player() instanceof ServerPlayer p)||!p.isAlive()||p.isSleeping()||p.isSpectator()
                    ||p.containerMenu!=p.inventoryMenu||!holding(p))return;
            var ledger=Marches.ledger(p.server);
            var c=ledger.realm.citizen(p.getStringUUID());
            if(c.choosingOrigin)return;
            Art prev=Lore.known(c,c.previousArt);
            if(prev!=null&&Lore.choose(c,Lore.node(prev),false)){
                ledger.setDirty();
                p.displayClientMessage(Component.literal("Подготовлено · "+prev.title),true);
            }else p.displayClientMessage(Component.literal("Подготовьте вторые чары в древе магии"),true);
        }));
        event.registrar("2").playToServer(OpenTree.TYPE,OpenTree.CODEC,(packet,ctx)->ctx.enqueueWork(()->{
            if(!(ctx.player() instanceof ServerPlayer p)||!p.isAlive()||p.isSleeping()||p.isSpectator())return;
            if(p.containerMenu!=p.inventoryMenu&&!(p.containerMenu instanceof LoreMenu))return;
            if(Marches.ledger(p.server).realm.citizen(p.getStringUUID()).choosingOrigin)return;
            if(packet.paths())LoreMenu.paths(p);else LoreMenu.open(p);
        }));
        event.registrar("2").playToClient(Pattern.TYPE,Pattern.CODEC,(packet,ctx)->ctx.enqueueWork(()->FateScreen.pattern(packet)));
        event.registrar("2").playToClient(Cast.TYPE,Cast.CODEC,(packet,ctx)->ctx.enqueueWork(()->FateScreen.receive(packet)));
    }
    private record Pending(Art spell,Check check,int due,Level level,LivingEntity target,boolean enhanced,int duration){}
    private static final Map<ServerPlayer,Pending> pending=new WeakHashMap<>();
    private static final Item[] FOCI={Items.AMETHYST_SHARD,Items.HONEYCOMB,Items.IRON_INGOT,Items.OAK_SAPLING,Items.FEATHER,Items.ECHO_SHARD};
    static Council.School profile(ServerPlayer p,Realm.Citizen c,int s){
        return Council.profile(c,s,p.getOffhandItem().is(FOCI[s]));
    }
    static Council.Plan plan(ServerPlayer p,Realm.Citizen c,Art art){
        return Council.plan(c.lore,art,s->profile(p,c,s).total(),p.getHealth()<=p.getMaxHealth()/2,c.rings.corruption);
    }
    static void register(){
        book("star",Art.STAR);book("mend",Art.MEND);book("veil",Art.VEIL);book("grimoire",null);
    }
    private static void book(String id,Art fixed){
        Marches.ITEMS.register(id,()->new Item(new Item.Properties().stacksTo(1)){
            @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
                if(player instanceof ServerPlayer p&&!p.isSpectator()){
                    var c=Marches.ledger(p.server).realm.citizen(p.getStringUUID());
                    Art art=fixed==null?Lore.prepared(c):fixed;
                    if(p.isShiftKeyDown()||art==null)LoreMenu.open(p);
                    else cast(p,art,c);
                }
                return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
            }
        });
    }
    static void cast(ServerPlayer p,Art art,Realm.Citizen c){
        if(pending.containsKey(p)||p.isSpectator()||!p.isAlive()||p.isSleeping()||c.choosingOrigin)return;
        long time=p.server.overworld().getGameTime();
        int now=p.server.getTickCount(),wait=c.reserve.waitFor(art,time);
        var plan=plan(p,c,art);
        if(wait>0){p.displayClientMessage(Component.literal(art.title+" · "+((wait+19)/20)+" с"),true);return;}
        LivingEntity target=p;
        if(art.targeted){
            var eye=p.getEyePosition();var ray=p.getLookAngle().scale(24);
            var hit=ProjectileUtil.getEntityHitResult(p,eye,eye.add(ray),p.getBoundingBox().expandTowards(ray).inflate(1),
                e->e instanceof LivingEntity mob && hostile(p,mob),576);
            if(hit==null){p.displayClientMessage(Component.literal("Наведитесь на враждебное существо"),true);return;}
            target=(LivingEntity)hit.getEntity();
        }
        if(!c.reserve.spend(art,plan,time)){
            p.displayClientMessage(Component.literal("Средоточие "+c.reserve.available(time)+" / нужно "+plan.cost()),true);return;
        }
        Marches.ledger(p.server).setDirty();
        if(c.hero.career.current()!=null){
            Echoes.signal(p,c.hero.career,Inscriptions.bit(31));
        }
        int bonus=plan.bonus();
        var roll=Check.roll(p.serverLevel().getRandom()::nextLong,bonus,art.dc);
        boolean enhanced=art.weave!=null?Lore.echo(c.lore,art):switch(art.ordinal()%4){case 1->Lore.has(c.lore,art,5);case 2->Lore.has(c.lore,art,6);default->false;};
        pending.put(p,new Pending(art,roll,now+12,p.level(),target,enhanced,plan.duration()));
        PacketDistributor.sendToPlayer(p,new Cast(art.ordinal(),roll.face(),roll.bonus()));
    }
    private static boolean hostile(ServerPlayer p,LivingEntity mob){
        if(!mob.isAlive()||p.isAlliedTo(mob)||mob.getTags().contains("marches_actor"))return false;
        if(Keeper.slot(mob)>=0)return Keeper.engaged(p,mob)&&p.hasLineOfSight(mob);
        // Faction NPCs in Middle-earth need not implement vanilla Enemy.
        boolean attacking=mob instanceof net.minecraft.world.entity.Mob m&&m.getTarget()==p;
        return (attacking||mob instanceof Enemy)&&p.hasLineOfSight(mob);
    }
    static void tick(ServerTickEvent.Post e){
        var it=pending.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();var p=entry.getKey();var a=entry.getValue();
            if(p.server!=e.getServer()||p.isRemoved()||!p.isAlive()||p.level()!=a.level||p.isSpectator()){it.remove();continue;}
            if(p.server.getTickCount()<a.due)continue;
            it.remove();
            if(!a.check.passed())continue;
            if(a.spell.targeted&&(a.target.level()!=p.level()||!hostile(p,a.target)||p.distanceToSqr(a.target)>625))continue;
            if(Vocations.recordOf(p).current()!=null)Vocations.gain(p,14);
            apply(p,a);
            BookMenu.event(p,RedBook.Task.MAGIC);
        }
    }
    private static void effect(LivingEntity t,Holder<MobEffect> effect,int ticks,int amp){
        t.addEffect(new MobEffectInstance(effect,ticks,amp));
    }
    private static List<LivingEntity> nearby(ServerPlayer p,int radius){
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(radius),
            t->p.distanceToSqr(t)<=radius*radius&&hostile(p,t));
    }
    private static List<ServerPlayer> allies(ServerPlayer p,int radius){
        return p.serverLevel().players().stream().filter(a->a==p||a.isAlive()&&!a.isSpectator()&&
            p.isAlliedTo(a)&&p.distanceToSqr(a)<=radius*radius&&p.hasLineOfSight(a)).toList();
    }
    private static void heal(ServerPlayer p,LivingEntity target,int amount){
        float hp=target.getHealth();
        target.heal(amount);
        if(target!=p&&target instanceof ServerPlayer ally&&!ally.isCreative()&&target.getHealth()-hp>=2){
            for(var mob:p.serverLevel().getEntitiesOfClass(LivingEntity.class,ally.getBoundingBox().inflate(32),
                m->Keeper.engaged(ally,m)))Keeper.support(p,mob,ally);
        }
    }
    private static void mark(ServerPlayer p,LivingEntity target,int ticks){
        boolean fresh=!target.hasEffect(GLOWING);
        effect(target,GLOWING,ticks,0);
        if(fresh&&target.hasEffect(GLOWING))Keeper.support(p,target,null);
    }
    private static void hit(ServerPlayer p,LivingEntity t,float damage){
        t.hurt(p.damageSources().indirectMagic(p,p),damage);
    }
    private static void apply(ServerPlayer p,Pending a){
        boolean crit=a.check.face()==20,up=a.enhanced;
        int power=crit?2:1;
        var t=a.target;
        if(a.spell.targeted)pattern(p,a,0);
        else if(a.spell==Art.ESTEL)pattern(p,a,12);
        else if(a.spell==Art.DAWN)pattern(p,a,16);
        if(a.spell.weave!=null)weave(p,a,power);
        else switch(a.spell){
            case STAR -> hit(p,t,6*power);
            case LANTERN -> {effect(p,NIGHT_VISION,900*power,0);if(up)effect(p,WATER_BREATHING,900*power,0);}
            case DAWN -> {for(var m:nearby(p,16)){mark(p,m,240*power);if(up)effect(m,WEAKNESS,240*power,0);}}
            case SILMARIL -> {for(var m:nearby(p,10)){hit(p,m,8*power);effect(m,BLINDNESS,160,0);}}
            case MEND -> p.heal(5*power);
            case ATHELAS -> {
                p.removeEffect(POISON);p.removeEffect(WITHER);p.removeEffect(WEAKNESS);
                if(up){p.removeEffect(BLINDNESS);p.removeEffect(MOVEMENT_SLOWDOWN);}
                p.heal(2*power);
            }
            case HAVEN -> {effect(p,REGENERATION,240,power-1);if(up)effect(p,SATURATION,3,0);}
            case ESTEL -> {
                for(var ally:allies(p,12)){
                    heal(p,ally,8*power);effect(ally,ABSORPTION,300,1);
                }
            }
            case VEIL -> effect(p,DAMAGE_RESISTANCE,crit?200:120,power-1);
            case FORGE -> {p.clearFire();effect(p,FIRE_RESISTANCE,600*power,0);if(up)effect(p,ABSORPTION,240,0);}
            case DELVE -> {effect(p,DIG_SPEED,700,power);if(up)effect(p,NIGHT_VISION,700,0);}
            case MOUNTAIN -> {effect(p,DAMAGE_RESISTANCE,280,power);repel(p,7,1.3,false,false);}
            case ROOT -> effect(t,MOVEMENT_SLOWDOWN,120*power,6);
            case GREEN -> {effect(p,MOVEMENT_SPEED,360,power);effect(p,JUMP,360,0);if(up)effect(p,SLOW_FALLING,360,0);}
            case THORN -> {for(var m:nearby(p,7)){hit(p,m,4*power);effect(m,MOVEMENT_SLOWDOWN,100,2);if(up)effect(m,WEAKNESS,100,0);}}
            case ENT -> {for(var m:nearby(p,12))effect(m,MOVEMENT_SLOWDOWN,180*power,6);effect(p,REGENERATION,240,power);}
            case FEATHER -> {p.fallDistance=0;effect(p,SLOW_FALLING,300*power,0);}
            case GUST -> repel(p,8,1.4*power,up,false);
            case STRIDE -> {
                p.setDeltaMovement(p.getLookAngle().scale(crit?1.8:1.2));p.hurtMarked=true;
                effect(p,SLOW_FALLING,160,0);if(up)effect(p,MOVEMENT_SPEED,160,1);
            }
            case STORM -> repel(p,12,1.8*power,true,true);
            case DREAD -> {effect(t,WEAKNESS,180*power,1);effect(t,MOVEMENT_SLOWDOWN,180*power,1);}
            case MIST -> {effect(p,INVISIBILITY,240*power,0);if(up)effect(p,NIGHT_VISION,400*power,0);}
            case DRAIN -> {
                float hp=t.getHealth();hit(p,t,6*power);p.heal(Math.max(0,hp-t.getHealth())/2);
                if(up)effect(t,MOVEMENT_SLOWDOWN,100,2);
            }
            case NIGHT -> {for(var m:nearby(p,12)){effect(m,WEAKNESS,300*power,2);effect(m,MOVEMENT_SLOWDOWN,300*power,3);}}
        }
        if(!a.spell.targeted&&a.spell!=Art.ESTEL&&a.spell!=Art.DAWN)p.serverLevel().sendParticles(ParticleTypes.ENCHANTED_HIT,t.getX(),t.getY()+1,t.getZ(),20,.4,.5,.4,.05);
    }
    private static void weave(ServerPlayer p,Pending cast,int power){
        var w=cast.spell.weave;
        int radius=w.radius(),duration=cast.duration*power;
        List<LivingEntity> foes=radius<0?List.of(cast.target):
            w.first().hostile||w.second().hostile?nearby(p,radius):List.of();
        var friends=radius>0&&(!w.first().hostile||!w.second().hostile)?allies(p,radius):List.of(p);
        for(var rune:List.of(w.first(),w.second())){
            if(rune.hostile){
                for(var target:foes)invoke(p,target,rune,duration,power);
            }else{
                for(var ally:friends)invoke(p,ally,rune,duration,power);
            }
        }
        if(cast.enhanced)invoke(p,p,w.echo(),120,1);
        if(radius>0)pattern(p,cast,radius);
    }
    private static void invoke(ServerPlayer p,LivingEntity t,Lore.Rune rune,int ticks,int power){
        switch(rune){
            case SIGHT -> effect(t,NIGHT_VISION,ticks,0);
            case WARD -> effect(t,DAMAGE_RESISTANCE,ticks,0);
            case HASTE -> effect(t,DIG_SPEED,ticks,1);
            case SPEED -> effect(t,MOVEMENT_SPEED,ticks,1);
            case REGEN -> effect(t,REGENERATION,ticks,1);
            case SHIELD -> effect(t,ABSORPTION,ticks,1);
            case FIRE -> {t.clearFire();effect(t,FIRE_RESISTANCE,ticks,0);}
            case AIR -> effect(t,WATER_BREATHING,ticks,0);
            case FALL -> {t.fallDistance=0;effect(t,SLOW_FALLING,ticks,0);}
            case LEAP -> effect(t,JUMP,ticks,1);
            case SNEAK -> effect(t,INVISIBILITY,ticks,0);
            case CURE -> {t.removeEffect(POISON);t.removeEffect(WITHER);t.removeEffect(WEAKNESS);t.removeEffect(MOVEMENT_SLOWDOWN);}
            case HEAL -> heal(p,t,6*power);
            case MARK -> mark(p,t,ticks);
            case FRAIL -> effect(t,WEAKNESS,ticks,1);
            case CHILL -> effect(t,MOVEMENT_SLOWDOWN,ticks,2);
            case ROOT -> effect(t,MOVEMENT_SLOWDOWN,ticks,6);
            case SCORCH -> t.igniteForSeconds(ticks/20f);
            case PUSH -> t.knockback(1.3*power,p.getX()-t.getX(),p.getZ()-t.getZ());
            case SMITE -> hit(p,t,6*power);
            case SIP -> {
                float before=t.getHealth();
                hit(p,t,4*power);p.heal(Math.max(0,before-t.getHealth())/2);
            }
        }
    }
    private static void repel(ServerPlayer p,int radius,double force,boolean slow,boolean damage){
        for(var m:nearby(p,radius)){
            if(damage)hit(p,m,8);
            m.knockback(force,p.getX()-m.getX(),p.getZ()-m.getZ());
            if(slow)effect(m,MOVEMENT_SLOWDOWN,80,1);
        }
    }
}
