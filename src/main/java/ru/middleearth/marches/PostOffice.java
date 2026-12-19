package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.MarketCommands.*;

final class PostOffice {
    static void login(ServerPlayer p,Marches.Ledger d,Citizen c){
        c.post.address=p.getGameProfile().getName();
        c.post.notified=false;
        if(c.post.ride!=null)refund(p,c,"Рейс прерван при выходе");
        d.setDirty();
    }
    static void command(ServerPlayer p,Realm r,String raw,boolean coach){
        var args=raw.trim().split("\\s+",4);
        if(coach||args.length==1){
            BookMenu.post(p,coach?2:1,null);return;
        }
        local(p,r);
        require(args.length>=3,"/marches mail letter имя текст · parcel имя · silver имя сумма");
        var to=Post.lookup(r,args[2]);
        String name=r.citizens.get(to).post.address;
        Post.Draft draft;
        switch(args[1].toLowerCase(Locale.ROOT)){
            case "letter" -> {
                require(args.length==4&&!args[3].isBlank()&&args[3].length()<=160,"Введите письмо до 160 знаков.");
                draft=new Post.Draft(to,name,Post.Kind.LETTER,args[3],"",0);
            }
            case "silver" -> {
                int n=number(args,3,1,100000);
                draft=new Post.Draft(to,name,Post.Kind.SILVER,n+" серебра","",n);
            }
            case "parcel" -> {
                var stack=p.getMainHandItem();
                require(args.length==3&&!stack.isEmpty(),"Возьмите посылку в основную руку.");
                String label=stack.getHoverName().getString();
                var data=stack.save(p.registryAccess()).toString();
                require(data.length()<=16384,"Для почтовой сумки эта вещь слишком объёмна.");
                decode(p,data);
                draft=new Post.Draft(to,name,Post.Kind.PARCEL,label.substring(0,Math.min(60,label.length()))+" × "+stack.getCount(),data,0);
            }
            default -> throw new IllegalArgumentException("Виды отправлений · letter, parcel, silver");
        }
        BookMenu.post(p,1,draft);
    }
    private static ItemStack decode(ServerPlayer p,String data){
        try{
            return ItemStack.parse(p.registryAccess(),TagParser.parseTag(data)).filter(s->!s.isEmpty()).orElseThrow();
        }catch(Exception ex){throw new IllegalArgumentException("Содержимое недоступно. Посылка сохранена.");}
    }
    static void send(ServerPlayer p,Realm r,Post.Draft draft){
        local(p,r);
        var e=Post.send(r,p.getStringUUID(),draft,()->{
            var stack=p.getMainHandItem();
            require(ItemStack.matches(stack,decode(p,draft.item())),"Предмет изменился. Оформите посылку заново.");
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            p.getInventory().setChanged();
        });
        say(p,"Квитанция №"+e.number()+" · "+draft.kind().label+" → "+draft.address());
    }
    static void receive(ServerPlayer p,Realm r,Post.Envelope e){
        local(p,r);
        Post.receive(r,p.getStringUUID(),e,()->{
            var inventory=p.getInventory();
            int slot=inventory.getFreeSlot();
            require(slot>=0,"Освободите ячейку. Посылка на почте.");
            inventory.setItem(slot,decode(p,e.body().item()));inventory.setChanged();
        });
    }
    static boolean fit(ServerPlayer p){
        return p.isAlive()&&!p.isCreative()&&!p.isSpectator()&&!p.isPassenger()&&!p.isVehicle()
            &&!p.isSleeping()&&!p.isFallFlying()&&p.hurtTime==0;
    }
    static void book(ServerPlayer p,Realm r,Citizen c,Post.Route route){
        require(fit(p),"Сойдите с транспорта и дождитесь конца боя.");
        var from=local(p,r);var to=r.towns.get(route.to());
        require(to!=null&&r.relations(from.ruler,to.ruler)>-50,"Граница закрыта для карет.");
        Post.depart(c,from,to,route,p.server.overworld().getGameTime());
    }
    private static void refund(ServerPlayer p,Citizen c,String reason){
        var ticket=c.post.ride;
        Post.finish(c,ticket,false);
        say(p,reason+" · возвращено "+ticket.route().price()+" серебра.");
    }
    private static BlockPos stop(ServerPlayer p,Realm r,Place market){
        var level=p.serverLevel();
        var center=new BlockPos(market.x(),market.y(),market.z());
        if(!level.getWorldBorder().isWithinBounds(center)||level.isOutsideBuildHeight(center))return null;
        // Only request the destination market. Never walk the intervening chunks.
        level.getChunkAt(center);
        // Stay clear of the market's resident spawn point. Prefer a walkable square.
        for(int radius:new int[]{4,5,3,6,2,1,0})for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++){
            if(Math.max(Math.abs(x),Math.abs(z))!=radius)continue;
            for(int dy:new int[]{0,1,-1,2,-2}){
                var b=center.offset(x,dy,z);
                if(!level.getWorldBorder().isWithinBounds(b)||!Workplaces.safe(level,b)||Scenery.claimed(r,b,null))continue;
                var floor=level.getBlockState(b.below());
                if(floor.is(Blocks.CACTUS)||floor.is(Blocks.CAMPFIRE)||floor.is(Blocks.SOUL_CAMPFIRE))continue;
                int exits=0;
                for(var dir:net.minecraft.core.Direction.Plane.HORIZONTAL){
                    var next=b.relative(dir);
                    if(Workplaces.safe(level,next)&&level.getWorldBorder().isWithinBounds(next))exits++;
                }
                if(exits<3)continue;
                var space=new AABB(b).expandTowards(0,1,0).deflate(.01);
                if(level.noCollision(space)&&level.getEntities(p,space.inflate(1,0,1),e->e.isAlive()).isEmpty())return b;
            }
        }
        return null;
    }
    static void tick(ServerPlayer p,Marches.Ledger d,Citizen c,long time){
        var box=c.post;
        if(!box.notified&&!box.inbox.isEmpty()){
            link(p,"На почте ждут отправления · "+box.inbox.size(),"/marches mail");box.notified=true;
        }
        var ticket=box.ride;
        if(ticket==null)return;
        var r=d.realm;
        var route=ticket.route();
        var from=r.towns.get(route.from());var to=r.towns.get(route.to());
        boolean valid=fit(p)&&c.law.seconds==0&&route.equals(Post.quote(c,from,to))&&r.relations(from.ruler,to.ruler)>-50;
        if(valid)try{valid=local(p,r)==from;}catch(IllegalArgumentException ex){valid=false;}
        if(valid&&time<ticket.due()){
            p.displayClientMessage(Component.literal("Извозчик · "+to.name+" · "+((ticket.due()-time+19)/20)+" с"),true);
            return;
        }
        d.setDirty();
        if(!valid){refund(p,c,"Рейс сорван");return;}
        var b=stop(p,r,to.meeting);
        if(b==null){refund(p,c,"Площадка прибытия занята");return;}
        p.closeContainer();
        float yaw=(float)Math.toDegrees(Math.atan2(b.getX()-to.meeting.x(),to.meeting.z()-b.getZ()));
        p.connection.teleport(b.getX()+.5,b.getY(),b.getZ()+.5,yaw,0);
        p.setDeltaMovement(0,0,0);p.fallDistance=0;
        if(p.blockPosition().distSqr(b)>1){refund(p,c,"Переезд отменён");return;}
        Post.finish(c,ticket,true);
        say(p,"Извозчик · "+to.name+" · прибытие "+b.toShortString());
    }
}
