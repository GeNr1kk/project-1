package ru.middleearth.marches;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.TownWindow.Page.*;
import static ru.middleearth.marches.MarketCommands.*;

final class Lords {
    static boolean denied(Realm r,String actor,BlockPos at,Domain.Use use){
        if(use==Domain.Use.BUILD)for(var entry:r.citizens.entrySet()){
            if(entry.getKey().equals(actor))continue;
            Town t=r.towns.get(entry.getValue().founded);
            if(t!=null&&t.estate.reserved(at.getX(),at.getZ(),0))return true;
        }
        for(var entry:r.citizens.entrySet())if(!entry.getKey().equals(actor))for(var plot:entry.getValue().plots){
            if(Math.abs(at.getX()-plot.x)>6||Math.abs(at.getZ()-plot.z)>6)continue;
            if(use!=Domain.Use.BUILD&&(plot.blueprint==null||Math.abs(at.getX()-plot.x)>3
                    ||Math.abs(at.getZ()-plot.z)>3||at.getY()<plot.y||at.getY()>plot.y+9))continue;
            if(!Domain.permits(plot,actor,use))return true;
        }
        return false;
    }
    static void access(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p))return;
        var pos=e.getPos();
        var block=p.level().getBlockState(pos).getBlock();
        Domain.Use use=block instanceof DoorBlock?Domain.Use.DOOR:block instanceof BedBlock?Domain.Use.BED:
                block instanceof EntityBlock||block instanceof CraftingTableBlock||block instanceof AnvilBlock?Domain.Use.STORAGE:null;
        if(use==null)return;
        var r=Marches.ledger(p.server).realm;
        if(here(p,r)&&denied(r,p.getStringUUID(),pos,use)){
            e.setCancellationResult(InteractionResult.FAIL);e.setCanceled(true);
            p.displayClientMessage(net.minecraft.network.chat.Component.literal("Личное владение · требуется разрешение хозяина"),true);
        }
    }
    static void action(ServerPlayer player,Realm r,Citizen c,String[] a){
        if(a.length==1){TownWindow.open(player,LORDS);return;}
        switch(a[1]){
            case "policy" -> Domain.govern(r,c,"policy",number(a,2,0,Domain.POLICIES.length-1));
            case "build" -> Homestead.construct(player,r,c,kind(Trade.class,a,2));
            case "tax","guard","fund","grain","imports" -> Domain.govern(r,c,a[1],a[1].equals("tax")?number(a,2,0,4):0);
            case "doors","grant","revoke" -> {
                var lot=plot(c,Domain.seat(r,c));
                require(lot.blueprint!=null,"Сначала постройте здание.");
                if(a[1].equals("doors"))lot.openDoors=!lot.openDoors;
                else {
                    require(a.length>=3,"Укажите имя игрока.");
                    var target=player.server.getPlayerList().getPlayerByName(a[2]);
                    require(target!=null&&target!=player,"Выберите другого игрока в мире.");
                    if(a[1].equals("grant")){
                        lot.grants.put(target.getStringUUID(),kind(Domain.Role.class,a,3));
                        lot.granteeNames.put(target.getStringUUID(),target.getScoreboardName());
                    }else{
                        lot.grants.remove(target.getStringUUID());lot.granteeNames.remove(target.getStringUUID());
                    }
                }
            }
            default -> throw new IllegalArgumentException("Откройте /marches lords.");
        }
        say(player,"Владения · решение принято.");
    }
    static void draw(TownWindow w,ServerPlayer p,Realm r,Citizen c,TownWindow.Page page){
        Town town=r.towns.get(c.founded);
        Plot lot=town==null?null:c.active(town.id);
        w.icon(4,Items.GOLD_NUGGET,c.coins+" серебра · участков "+c.plots.size(),null);
        if(page==LORDS){
            w.icon(20,Items.WRITABLE_BOOK,"Книга владений · развитие и управляющий",()->BookMenu.post(p,-4,null));
            w.link(10,FOUND,Items.BELL);
            w.link(12,BUILD,Items.BRICKS);w.link(14,RULE,Items.GOLDEN_HELMET);w.link(16,RIGHTS,Items.TRIPWIRE_HOOK);
            w.icon(22,Items.COMPASS,town==null?"Выберите место для своей деревни":town.name+" · X "+town.x+" · Z "+town.z,null);
            int start=w.pageStart(c.plots.size(),9);
            for(int i=start;i<Math.min(start+9,c.plots.size());i++){
                var q=c.plots.get(i);var t=r.towns.get(q.town);
                w.icon(27+i-start,q.selected?Items.MAP:Items.PAPER,(t==null?q.town:t.name)+" · "+(q.trade==null?"участок":q.trade.label)+" · "+q.x+", "+q.z,()->{
                    c.select(q);Marches.ledger(p.server).setDirty();
                    if(t==town&&town!=null)w.navigate(BUILD);
                    else {require(local(p,r)==t,"Подойдите к рынку этого поселения.");w.command("land");p.closeContainer();}
                });
            }
            return;
        }
        w.link(45,LORDS,Items.GOLDEN_HELMET);
        if(town==null){w.link(22,FOUND,Items.BELL);return;}
        if(page==RULE){
            w.icon(10,Items.EMERALD,town.name+" · казна "+town.treasury+" · собрано за сутки "+town.lastLevy,null);
            w.icon(12,Items.PLAYER_HEAD,"Жителей Millénaire · "+town.visitors.size()+" · культура "+town.culture,null);
            w.icon(14,Items.IRON_CHESTPLATE,"Гарнизон "+town.guards+" · усилить за 60 ("+town.civicGuard+"/"+town.estate.guardLimit()+")",()->w.command("lords guard"));
            w.icon(16,Items.HAY_BLOCK,"Амбар "+town.publicGrain+"/"+town.estate.capacity()+" · купить 6 зерна за 30",()->w.command("lords grain"));
            for(int i=0;i<=4;i++){
                int rate=i;
                w.icon(20+i,i==town.tax?Items.GOLD_BLOCK:Items.GOLD_INGOT,"Налог "+i+" серебра в сутки с предприятия",()->w.command("lords tax "+rate));
            }
            w.icon(42,Items.MINECART,"Обозы с хлебом · "+(town.estate.importFood?"разрешены · отключить":"запрещены · включить"),()->w.command("lords imports"));
            w.icons.getItem(12).setCount(Math.clamp(town.visitors.size(),1,64));
            w.icons.getItem(14).setCount(Math.clamp(town.guards,1,64));
            w.icons.getItem(16).setCount(Math.max(1,town.publicGrain));
            w.icon(29,Items.WRITABLE_BOOK,"Совет · "+town.councilReport+" · расходы "+town.lastCouncilSpend,null);
            w.icon(35,Items.GOLD_NUGGET,"Резерв совета "+Domain.RESERVE+" · амбар на "+town.publicGrain/3+" сут.",null);
            String[] hints={"Без автозакупок","Если меньше 6 зерна · купить 6 за 30","Страж за 60 до предела дружины","Запасы еды, затем дозор · с 3-го стража резерв 104"};
            for(int i=0;i<Domain.POLICIES.length;i++){
                int policy=i;
                w.icon(37+i,i==town.councilPolicy?Items.EMERALD_BLOCK:Items.PAPER,
                    (i==town.councilPolicy?"✓ ":"")+Domain.POLICIES[i]+" · "+hints[i],()->w.command("lords policy "+policy));
            }
            w.icon(31,Items.SUNFLOWER,"Внести в казну 10 серебра",()->w.command("lords fund"));
            w.icon(33,Items.BREAD,"За сутки 3 зерна превращаются в 2 хлеба · запас "+town.get(Good.BREAD),null);
            return;
        }
        if(lot==null){
            w.icon(13,Items.COMPASS,"От 18 до 54 блоков от X "+town.x+" Z "+town.z,null);
            int x=p.getBlockX(),z=p.getBlockZ();
            w.icon(22,Items.OAK_FENCE,"Купить участок 13 × 13 за 45 · X "+x+" Z "+z,()->{
                require(local(p,r)==town&&p.getBlockX()==x&&p.getBlockZ()==z,"Вернитесь в свою деревню и проверьте координаты.");
                w.command("claim");
            });
            return;
        }
        w.icon(13,Items.OAK_SIGN,"Центр "+lot.x+", "+lot.y+", "+lot.z+" · вход с юга",null);
        if(page==BUILD){
            if(lot.trade==null){
                w.icon(10,Items.OAK_LOG,"Дубовые брёвна "+count(p,Items.OAK_LOG)+"/12",null);
                w.icon(16,Items.COBBLESTONE,"Булыжник "+count(p,Items.COBBLESTONE)+"/8 · работа 12 серебра",null);
                w.icon(20,Items.SMOKER,"Построить постоялый двор",()->w.command("lords build inn"));
                w.icon(22,Items.BLAST_FURNACE,"Построить кузницу",()->w.command("lords build forge"));
                w.icon(24,Items.BARREL,"Построить лавку",()->w.command("lords build shop"));
                w.icon(31,Items.COMPASS,"Площадка 9 × 9 · встаньте на X "+lot.x+" Z "+(lot.z+5),null);
            }else{
                w.icon(29,Items.CHEST,"Сырьё · "+lot.trade.input.label+" ×"+lot.get(lot.trade.input)+" · положить 2",()->{
                    require(local(p,r)==town,"Вернитесь в свою деревню.");w.command("deposit "+lot.trade.input+" 2");
                });
                w.icon(30,Items.IRON_PICKAXE,"Работать · 2 сырья и 1 серебро",()->{
                    require(local(p,r)==town,"Вернитесь в свою деревню.");w.command("work");
                });
                if(lot.trade.output!=null)w.icon(32,Items.HOPPER,"Забрать 2 · "+lot.trade.output.label+" ×"+lot.get(lot.trade.output),()->{
                    require(local(p,r)==town,"Вернитесь в свою деревню.");w.command("take "+lot.trade.output+" 2");
                });
                w.icon(22,Items.CRAFTING_TABLE,lot.trade.label+" · управление предприятием",()->{
                    require(local(p,r)==town,"Вернитесь в свою деревню.");w.command("land");p.closeContainer();
                });
                w.link(31,RIGHTS,Items.TRIPWIRE_HOOK);
                if(c.plots.stream().filter(q->q.town.equals(town.id)).count()<3){
                    int x=p.getBlockX(),z=p.getBlockZ();
                    w.icon(33,Items.OAK_FENCE,"Ещё один участок за 45 · X "+x+" Z "+z,()->{
                        require(local(p,r)==town&&p.getBlockX()==x&&p.getBlockZ()==z,"Проверьте новое место.");
                        w.command("claim");
                    });
                }
            }
        }else if(lot.blueprint==null)w.link(22,BUILD,Items.BRICKS);
        else{
            w.icon(20,Items.SPRUCE_DOOR,lot.openDoors?"Свободный вход · закрыть":"Личный вход · открыть всем",()->w.command("lords doors"));
            w.icon(22,Items.RED_BED,"Жилец · вход и кровать",null);
            w.icon(24,Items.BARREL,"Управляющий · склад, мастерская и стройка",null);
            w.icon(31,Items.NAME_TAG,"Разрешений "+lot.grants.size()+" · выбрать игрока",()->BookMenu.post(p,-9,null));
        }
    }
}
