package ru.middleearth.marches;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import static ru.middleearth.marches.Chronicle.*;
import static ru.middleearth.marches.Realm.*;

/** The client displays the record. Only the server confirms a past, consumes goods or equips a title. */
final class HistoryMenu extends ChestMenu {
    private final ServerPlayer owner;
    private final SimpleContainer data;
    private Past preview;
    private String message="";
    static void open(ServerPlayer p){
        if(!p.isSpectator())p.openMenu(new SimpleMenuProvider((id,inv,viewer)->new HistoryMenu(id,p,new SimpleContainer(54)),
                Component.translatableWithFallback("marches.history","История героя")));
    }
    private HistoryMenu(int id,ServerPlayer p,SimpleContainer inventory){
        super(MenuType.GENERIC_9x6,id,p.getInventory(),inventory,6);
        owner=p;data=inventory;sync();
    }
    private void put(int n,Object text){
        var item=new ItemStack(Items.PAPER);
        item.set(DataComponents.CUSTOM_NAME,Component.literal(String.valueOf(text)));data.setItem(n,item);
    }
    private void sync(){
        var d=Marches.ledger(owner.server);
        var c=d.realm.citizen(owner.getStringUUID());var h=c.history;
        if(h.record(c,d.realm.hour))d.setDirty();
        put(0,h.past==null?-1:h.past.ordinal());put(1,preview==null?-1:preview.ordinal());
        put(2,h.fulfilled?1:0);put(3,h.title==null?-1:h.title.ordinal());put(4,message);
        put(5,h.past==null?0:MarketCommands.count(owner,Marches.item(h.past.due.item)));
        put(6,c.origin.isEmpty()?0:1);put(7,owner.getGameProfile().getName());put(8,h.dates.size());
        for(var deed:Deed.values()){
            put(10+deed.ordinal(),h.dates.getOrDefault(deed,0));
            put(22+deed.ordinal(),h.progress(c,deed));
        }
        for(var t:Title.values())put(34+t.ordinal(),h.unlocked(t)?1:0);
    }
    @Override public boolean stillValid(Player p){return p==owner&&owner.isAlive()&&!owner.isSpectator();}
    @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
    @Override public void clicked(int n,int button,ClickType type,Player actor){
        if(!stillValid(actor)||actor.containerMenu!=this||button!=0||type!=ClickType.PICKUP)return;
        var d=Marches.ledger(owner.server);var c=d.realm.citizen(owner.getStringUUID());var h=c.history;
        message="";
        try{
            if(n>=0&&n<Past.values().length&&h.past==null)preview=Past.values()[n];
            else if(n==9){
                require(h.past==null,"Прошлое уже выбрано.");
                require(preview!=null,"Выберите предысторию.");
                var item=Marches.item(preview.gift.item);
                require(item!=Items.AIR,"Предмет недоступен.");
                require(owner.getInventory().getFreeSlot()>=0,"Освободите ячейку инвентаря.");
                h.choose(c,preview);d.setDirty();
                MarketCommands.give(owner,item,preview.amount);
                message="Получено · "+itemName(preview.gift)+" ×"+preview.amount;
            }else if(n>=30&&n<30+Title.values().length){
                h.equip(Title.values()[n-30]);d.setDirty();message="Титул принят";
            }else if(n==36){
                h.equip(null);d.setDirty();message="Титул снят";
            }else if(n==37){
                require(!owner.isCreative(),"Перейдите в выживание.");
                require(h.past!=null&&!h.fulfilled,"Обещание уже закрыто или не выбрано.");
                var town=MarketCommands.local(owner,d.realm);
                require(MarketCommands.count(owner,Marches.item(h.past.due.item))>=h.past.need,
                        "Нужно · "+itemName(h.past.due)+" ×"+h.past.need);
                h.fulfill(c,town,()->MarketCommands.remove(owner,Marches.item(h.past.due.item),h.past.need));
                d.setDirty();
                HeroProgress.reward(owner,Source.ERRAND,60);
                message="Обещание исполнено · +1 очко навыков";
            }else if(n==38){HeroMenu.open(owner);return;}
            else if(n==39&&c.origin.isEmpty()){TownWindow.open(owner,TownWindow.Page.ORIGIN);return;}
            else if(n==40){TownWindow.open(owner,TownWindow.Page.FIRST);return;}
        }catch(IllegalArgumentException error){message=error.getMessage();}
        sync();sendAllDataToRemote();
    }
}
