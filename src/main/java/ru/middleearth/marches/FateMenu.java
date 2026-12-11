package ru.middleearth.marches;

import static ru.middleearth.marches.Paths.Effect.*;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.ChestBlock;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class FateMenu extends ChestMenu {
    private final ServerPlayer owner;
    private final ServerLevel level;
    private final BlockPos pos;
    private final ChestBlockEntity chest;
    private final String town;
    private final SimpleContainer data;
    private final int bonus,dc;
    private boolean rolled,unlocked;
    static void rumor(ServerPlayer p){open(p,null,null,null);}
    static void haggle(ServerPlayer p,String town){open(p,null,null,town);}
    static void touch(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.isSpectator()||!StaticMap.middleEarth(p.level()))return;
        var pos=e.getPos();
        if(!(p.level().getBlockEntity(pos) instanceof ChestBlockEntity chest)
                || !CityStores.LOOT.equals(chest.getLootTable()) || chest.getBlockState().getValue(ChestBlock.TYPE)!=ChestType.SINGLE)return;
        if(Scenery.claimed(Marches.ledger(p.server).realm,pos,null))return;
        e.setCanceled(true);e.setCancellationResult(InteractionResult.SUCCESS);
        if(!(p.containerMenu instanceof FateMenu))open(p,pos.immutable(),chest,null);
    }
    private static void open(ServerPlayer p,BlockPos pos,ChestBlockEntity chest,String town){
        p.openMenu(new SimpleMenuProvider((id,inv,player)->new FateMenu(id,p,pos,chest,town,new SimpleContainer(27)),
            Component.translatableWithFallback(town!=null?"marches.haggle":pos==null?"marches.rumor":"marches.lock",town!=null?"Торг":pos==null?"Слухи":"Тайник")));
    }
    FateMenu(int id,ServerPlayer p,BlockPos pos,ChestBlockEntity chest,String town,SimpleContainer data){
        super(MenuType.GENERIC_9x3,id,p.getInventory(),data,3);
        owner=p;level=p.serverLevel();this.pos=pos;this.chest=chest;this.town=town;this.data=data;
        var c=Marches.ledger(p.server).realm.citizen(p.getStringUUID());
        var ability=town!=null?Hero.Stat.CHARISMA:pos==null?Hero.Stat.WISDOM:Hero.Stat.DEXTERITY;
        bonus=2+c.hero.mod(c.race,ability)+(town!=null?c.skill/15:0)
            +c.hero.paths.points(town!=null?BARGAIN:pos==null?RUMOR:LOCK);
        dc=town!=null?12:pos==null?10:13;
        line(0,"D20 + "+bonus+"   ·   Сложность "+dc);
        line(1,town!=null?"Скидка на одну покупку":pos==null?"Узнать о новом месте":"Открыть городской тайник");
        if(town!=null && percent(c,p)>0 && town.equals(c.dealTown))line(3,"Уже есть скидка "+c.dealPercent+"%");
    }
    static int percent(Realm.Citizen c,ServerPlayer p){
        return c.dealUntil>p.server.overworld().getGameTime()?c.dealPercent:0;
    }
    static int quote(ServerPlayer p,Realm.Citizen c,Realm.Town t,int base){
        return Check.price(base,t.id.equals(c.dealTown)?percent(c,p):0);
    }
    private void line(int slot,String text){
        var stack=new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal(text));data.setItem(slot,stack);
    }
    @Override public boolean stillValid(Player p){
        return p==owner && p.isAlive() && !p.isSpectator() && p.level()==level && (pos==null||
            (pos.distToCenterSqr(p.position())<=36 && level.getBlockEntity(pos)==chest));
    }
    @Override public ItemStack quickMoveStack(Player p,int i){return ItemStack.EMPTY;}
    @Override public void clicked(int slot,int button,ClickType type,Player p){
        if(!stillValid(p)||p.containerMenu!=this||button!=0||type!=ClickType.PICKUP)return;
        if(slot==11){
            if(town!=null)TownWindow.open(owner,TownWindow.Page.TRADE);
            else {
                owner.closeContainer();
                if(pos==null)return;
                var provider=level.getBlockState(pos).getMenuProvider(level,pos);
                if(unlocked && provider!=null)
                    owner.openMenu(provider);
            }
            return;
        }
        if(slot!=10||rolled)return;
        var ledger=Marches.ledger(owner.server);var c=ledger.realm.citizen(owner.getStringUUID());
        long now=owner.server.overworld().getGameTime();
        if(town!=null){
            try{if(!MarketCommands.local(owner,ledger.realm).id.equals(town))return;}
            catch(IllegalArgumentException ex){owner.closeContainer();return;}
        }else if(pos!=null && (!CityStores.LOOT.equals(chest.getLootTable())||Scenery.claimed(ledger.realm,pos,null))){
            line(3,"Тайник недоступен");return;
        }
        long wait=(town!=null?c.bargainAgain:pos==null?c.rumorAgain:c.pickAgain)-now;
        if(wait>0){line(3,"Повтор через "+((wait+19)/20)+" с");return;}
        rolled=true;
        var roll=Check.roll(level.getRandom()::nextLong,bonus,dc);
        var face=new ItemStack(Items.PAPER,roll.face());data.setItem(2,face);
        String result=roll.outcome();
        if(town==null && pos==null){
            c.rumorAgain=now+400+20*c.hero.paths.points(RUMOR_TIME);
            if(roll.passed()){
                var site=SettlementAtlas.index().byId().values().stream()
                    .filter(s->!c.discovered.contains(s.id()))
                    .min(java.util.Comparator.comparingDouble(s->Math.hypot(s.x()-p.getX(),s.z()-p.getZ())));
                if(site.isPresent()){
                    var s=site.get();
                    result=s.name();
                    line(6,"X "+s.x()+"   Z "+s.z());
                }else result="Все места уже известны";
            }
        }else if(town==null){
            c.pickAgain=now+100+20*c.hero.paths.points(LOCK_TIME);
            if(roll.passed()){chest.unpackLootTable(owner);chest.setChanged();unlocked=true;result="Тайник открыт";}
        }else{
            c.bargainAgain=now+1200+20*c.hero.paths.points(RETRY);
            if(roll.passed()){
                int seconds=60+c.hero.paths.points(DURATION);
                c.dealTown=town;c.dealPercent=roll.discount()+c.hero.paths.points(DISCOUNT);c.dealUntil=now+seconds*20;
                result="Скидка "+c.dealPercent+"% на "+seconds+" с";
            }
        }
        line(3,result);line(4,roll.sum());if(roll.passed())line(5,"ok");ledger.setDirty();sendAllDataToRemote();
    }
}
