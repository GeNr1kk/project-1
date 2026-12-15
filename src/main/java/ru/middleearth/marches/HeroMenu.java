package ru.middleearth.marches;

import java.util.Arrays;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;

final class HeroMenu extends ChestMenu {
    private final ServerPlayer owner;
    private final SimpleContainer data;
    private final int[] plan=new int[7];
    private int previousXp=-1,previousLevel;
    static void open(ServerPlayer p){
        if(!p.isSpectator())p.openMenu(new SimpleMenuProvider((id,inventory,viewer)->new HeroMenu(id,p,new SimpleContainer(27)),
                Component.translatableWithFallback("marches.hero","Книга героя")));
    }
    private HeroMenu(int id,ServerPlayer player,SimpleContainer data){
        super(MenuType.GENERIC_9x3,id,player.getInventory(),data,3);
        owner=player;this.data=data;sync();
    }
    private void put(int slot,int count,String text){
        var stack=new ItemStack(Items.PAPER,count);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal(text));data.setItem(slot,stack);
    }
    private void sync(){
        var c=Marches.ledger(owner.server).realm.citizen(owner.getStringUUID());
        var h=c.hero;previousXp=h.xp;previousLevel=h.level;
        for(var s:Hero.Stat.values()){
            int i=s.ordinal();
            put(i,h.score(c.race,s),s.title);
            put(i+7,1+plan[i],s.ru);
            put(i+14,1+Hero.race(c.race,s),s.ru);
        }
        String faction=Origins.ALL.stream().filter(o->o.waypoint().equals(c.origin)).map(Origins.Choice::label).findFirst().orElse("Странник");
        put(21,h.level,(c.race.isEmpty()?"Путник":c.race)+" · "+faction);
        put(22,1,String.valueOf(h.xp));
        put(23,h.points+1,String.valueOf(h.skills));
        // Slot counts also carry path bonuses for the live stat previews.
        String name=owner.getGameProfile().getName();
        if(c.history.unlocked(c.history.title))name+=" · "+c.history.title.label;
        put(24,1+(int)(2*h.paths.bonus(Paths.Effect.DAMAGE)),name);
        put(25,1+h.paths.points(Paths.Effect.HEALTH),String.valueOf(c.lore.size()));
        put(26,1+h.paths.points(Paths.Effect.LOCK),String.valueOf(c.skill/15+h.paths.points(Paths.Effect.BARGAIN)));
    }
    @Override public boolean stillValid(Player p){return p==owner&&p.isAlive()&&!p.isSpectator();}
    @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
    @Override public void broadcastChanges(){
        if(owner!=null&&owner.tickCount%10==0){
            var h=Marches.ledger(owner.server).realm.citizen(owner.getStringUUID()).hero;
            if(h.xp!=previousXp||h.level!=previousLevel)sync();
        }
        super.broadcastChanges();
    }
    @Override public void clicked(int n,int button,ClickType type,Player p){
        if(!stillValid(p)||p.containerMenu!=this||n<0||n>18||button!=0||type!=ClickType.PICKUP)return;
        var ledger=Marches.ledger(owner.server);var c=ledger.realm.citizen(owner.getStringUUID());
        int used=Arrays.stream(plan).sum();
        if(n<7){
            if(used<c.hero.points&&c.hero.score(c.race,Hero.Stat.values()[n])+plan[n]<Hero.MAX)plan[n]++;
        }else if(n<14){if(plan[n-7]>0)plan[n-7]--;}
        else if(n==14){
            if(c.hero.allocate(c.race,plan)){
                HeroProgress.apply(owner,c);ledger.setDirty();
                if(FirstSteps.step(c)==FirstSteps.Step.LAND)
                    MarketCommands.link(owner,"Выбрать первый участок","/marches first");
            }
            Arrays.fill(plan,0);
        }else if(n==15)Arrays.fill(plan,0);
        else if(used==0){if(n==18)HistoryMenu.open(owner);else if(n==16)LoreMenu.open(owner);else LoreMenu.paths(owner);return;}
        sync();sendAllDataToRemote();
    }
}
