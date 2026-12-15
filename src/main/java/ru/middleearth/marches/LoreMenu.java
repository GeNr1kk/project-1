package ru.middleearth.marches;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;

/** A slot's count encodes locked, available, learned or prepared. No items can be extracted. */
final class LoreMenu extends ChestMenu {
    private final ServerPlayer owner;
    private final SimpleContainer nodes;
    private final boolean paths;
    private int lastPoints;
    static void open(ServerPlayer p){open(p,false);}
    static void paths(ServerPlayer p){open(p,true);}
    private static void open(ServerPlayer p,boolean paths){
        if(!p.isSpectator())p.openMenu(new SimpleMenuProvider((id,inventory,viewer)->new LoreMenu(id,p,new SimpleContainer(54),paths),
                Component.translatableWithFallback(paths?"marches.paths":"marches.lore",paths?"Пути судьбы":"Книга искусств")));
    }
    private LoreMenu(int id,ServerPlayer player,SimpleContainer nodes,boolean paths){
        super(MenuType.GENERIC_9x6,id,player.getInventory(),nodes,6);
        this.paths=paths;this.owner=player;this.nodes=nodes;
        sync(Marches.ledger(player.server).realm.citizen(player.getStringUUID()));
    }
    private void field(int slot,String value){
        var stack=new ItemStack(Items.PAPER);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(value));
        nodes.setItem(slot,stack);
    }
    private void sync(Realm.Citizen c){
        lastPoints=c.hero.skills;
        if(paths){
            // The six-row book transports one compact snapshot, independent of tree size.
            var tree=c.hero.paths;
            var states=new StringBuilder();
            for(int i=0;i<Paths.NODES.size();i++)
                states.append(tree.known(i)?'3':tree.available(i)?'2':'1');
            field(0,states.toString());
            field(1,String.valueOf(lastPoints));
            field(2,String.valueOf(c.fateBonus(Paths.Effect.BARGAIN)));
            field(3,String.valueOf(c.fateBonus(Paths.Effect.RUMOR)));
            field(4,String.valueOf(c.fateBonus(Paths.Effect.LOCK)));
            return;
        }
        var equipped=Lore.prepared(c);
        for(int n=0;n<Lore.SIZE;n++){
            int state;
            if(c.lore.contains(Lore.id(n)))state=equipped!=null&&equipped==Lore.art(n)?4:3;
            else state=Lore.available(c.lore,n)?2:1;
            var stack=new ItemStack(Items.PAPER,state);
            if(n%9==0)stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(Integer.toString(c.hero.magic(c.race,n/9))));
            if(n==1)stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(Integer.toString(c.hero.skills)));
            nodes.setItem(n,stack);
        }
    }
    @Override public void broadcastChanges(){
        if(owner!=null&&owner.tickCount%10==0){
            var c=Marches.ledger(owner.server).realm.citizen(owner.getStringUUID());
            if(lastPoints!=c.hero.skills)sync(c);
        }
        super.broadcastChanges();
    }
    @Override public boolean stillValid(Player p){return p==owner&&p.isAlive()&&!p.isSpectator();}
    @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
    @Override public boolean clickMenuButton(Player p,int n){
        if(!paths||!stillValid(p)||p.containerMenu!=this)return false;
        var ledger=Marches.ledger(owner.server);
        var c=ledger.realm.citizen(owner.getStringUUID());
        if(!c.hero.paths.buy(c.hero,n,owner.isCreative()))return false;
        HeroProgress.apply(owner,c);
        ledger.setDirty();sync(c);sendAllDataToRemote();
        return true;
    }
    @Override public void clicked(int n,int button,ClickType type,Player p){
        if(paths||!stillValid(p)||p.containerMenu!=this||n<0||n>=Lore.SIZE||button!=0||type!=ClickType.PICKUP)return;
        var ledger=Marches.ledger(owner.server);var c=ledger.realm.citizen(owner.getStringUUID());
        if(!c.lore.contains(Lore.id(n))){
            int cost=Lore.COST[n%9];
            if(!Lore.available(c.lore,n)||!c.hero.learn(cost,owner.isCreative()))return;
            c.lore.add(Lore.id(n));
        }
        if(Lore.art(n)!=null)c.preparedArt=Lore.art(n).name();
        ledger.setDirty();sync(c);sendAllDataToRemote();
    }
}
