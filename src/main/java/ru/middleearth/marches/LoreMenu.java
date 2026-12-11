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
    static void open(ServerPlayer p){
        if(!p.isSpectator())p.openMenu(new SimpleMenuProvider((id,inventory,viewer)->new LoreMenu(id,p,new SimpleContainer(54)),
                Component.translatableWithFallback("marches.lore","Книга искусств")));
    }
    private LoreMenu(int id,ServerPlayer player,SimpleContainer nodes){
        super(MenuType.GENERIC_9x6,id,player.getInventory(),nodes,6);
        this.owner=player;this.nodes=nodes;
        sync(Marches.ledger(player.server).realm.citizen(player.getStringUUID()));
    }
    private void sync(Realm.Citizen c){
        var equipped=Lore.prepared(c);
        for(int n=0;n<Lore.SIZE;n++){
            boolean known=c.lore.contains(Lore.id(n));
            int state=known?(equipped!=null&&equipped==Lore.art(n)?4:3):Lore.available(c.lore,n)?2:1;
            var stack=new ItemStack(Items.PAPER,state);
            if(n%9==0)stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(Integer.toString(c.hero.magic(c.race,n/9))));
            if(n==1)stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(Integer.toString(c.hero.skills)));
            nodes.setItem(n,stack);
        }
    }
    @Override public boolean stillValid(Player p){return p==owner&&p.isAlive()&&!p.isSpectator();}
    @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
    @Override public void clicked(int n,int button,ClickType type,Player p){
        if(!stillValid(p)||p.containerMenu!=this||n<0||n>=Lore.SIZE||button!=0||type!=ClickType.PICKUP)return;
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
