package ru.middleearth.marches;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;

/** Read-only snapshot. All purchases and changes to the active book are validated here. */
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
        var old=nodes.getItem(slot);
        if(!old.isEmpty()&&old.getHoverName().getString().equals(value))return;
        var stack=new ItemStack(Items.PAPER);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,Component.literal(value));
        nodes.setItem(slot,stack);
    }
    private void career(Realm.Citizen c){
        var a=c.hero.career;
        field(5,String.valueOf(Careers.specs.indexOf(a.current())));
        field(6,String.valueOf(a.charge));
        long now=Vocations.now(owner);
        long wait=Math.max(Math.max(a.combat,a.change),Math.max(a.ready,a.empowered));
        field(7,String.valueOf(Math.max(0,wait-now+19)/20));
        var xp=new StringBuilder();
        for(var s:Careers.specs)xp.append((char)(256+a.practice.getOrDefault(s.key(),0)));
        field(8,xp.toString());
        var bits=new StringBuilder();
        for(var s:Careers.specs)bits.append((char)(256+a.talents.getOrDefault(s.key(),0)));
        field(10,bits.toString());
        field(9,c.race.isBlank()||c.choosingOrigin?"0":"1");
    }
    private void sync(Realm.Citizen c){
        lastPoints=c.hero.skills;
        if(paths){
            // The six-row book transports one compact snapshot, independent of tree size.
            career(c);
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
        var states=new StringBuilder(Lore.SIZE);
        for(int n=0;n<Lore.SIZE;n++)
            states.append(c.lore.contains(Lore.id(n))?'3':Lore.available(c.lore,n)?'2':'1');
        field(0,states.toString());
        field(1,String.valueOf(lastPoints));
        refresh(c);
    }
    private void refresh(Realm.Citizen c){
        for(int s=0;s<6;s++){
            var v=Spellcraft.profile(owner,c,s);
            field(2+s,""+v.total());
            field(10+s,""+v.base());field(16+s,""+v.past());field(22+s,""+v.path());field(28+s,""+v.gear());
        }
        long time=owner.server.overworld().getGameTime();
        field(34,""+c.reserve.available(time));field(35,""+c.rings.corruption);
        var remaining=new StringBuilder();
        for(var art:Lore.Art.values())remaining.append(c.reserve.waitFor(art,time)).append(',');
        field(36,remaining.toString());
        var equipped=Lore.prepared(c);
        var previous=Lore.known(c,c.previousArt);
        field(8,Integer.toString(equipped==null?-1:Lore.node(equipped)));
        field(9,Integer.toString(previous==null?-1:Lore.node(previous)));
    }
    @Override public void broadcastChanges(){
        if(owner!=null&&owner.tickCount%10==0){
            var c=Marches.ledger(owner.server).realm.citizen(owner.getStringUUID());
            if(lastPoints!=c.hero.skills)sync(c);else if(!paths)refresh(c);else career(c);
        }
        super.broadcastChanges();
    }
    @Override public boolean stillValid(Player p){return p==owner&&p.isAlive()&&!p.isSpectator();}
    @Override public ItemStack quickMoveStack(Player p,int slot){return ItemStack.EMPTY;}
    @Override public boolean clickMenuButton(Player p,int n){
        if(!stillValid(p)||p.containerMenu!=this)return false;
        var ledger=Marches.ledger(owner.server);
        var c=ledger.realm.citizen(owner.getStringUUID());
        if(paths){
            if(n>=Mastery.start()){
                if(c.choosingOrigin||c.race.isBlank()||!Mastery.buy(c.hero.career,n-Mastery.start()))return false;
                HeroProgress.apply(owner,c);
            }else if(n>=Paths.NODES.size()){
                if(!Vocations.select(owner,c,n-Paths.NODES.size()))return false;
            }else{
                if(n<0||!c.hero.paths.buy(c.hero,n,owner.isCreative()))return false;
                HeroProgress.apply(owner,c);
            }
        }else if(!Lore.choose(c,n,owner.isCreative()))return false;
        ledger.setDirty();sync(c);sendAllDataToRemote();
        return true;
    }
    @Override public void clicked(int n,int button,ClickType type,Player p){}
}
