package ru.middleearth.marches;

import java.util.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import static ru.middleearth.marches.Realm.*;

final class MarketCommands {
    static final List<String> ACTIONS=List.of("cellar","craft","tales","moon","bestiary","lair","rings","council","armistice","roads","mail","coach","vault","wire","guild","inn","book","notes","justice","history","lords","first","hero","districts","settlements","people","jobs","paths","window","start","found","caravans","map","market","buy","sell","journal","news","routes","send","escort","guards","land","claim","open","hire","manage","work","deposit","take","contract","invest","loan","repay","mint","bank","factions","aid","war","beacon","repair","restore","companion","scout","fair","evacuate","treaty");
    static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("marches")
            .executes(c->run(c.getSource().getPlayerOrException(),""))
            .then(Commands.literal("gondor").requires(s->s.hasPermission(2)).executes(c->Gondor.visit(c.getSource().getPlayerOrException(),Gondor.KEY)))
            .then(Commands.literal("houses").requires(s->s.hasPermission(2)).executes(c->Gondor.gallery(c.getSource().getPlayerOrException())))
            .then(Commands.literal("westlands").requires(s->s.hasPermission(2)).executes(c->Gondor.visit(c.getSource().getPlayerOrException(),Gondor.WEST)))
            .then(Commands.literal("arda").requires(s->s.hasPermission(2)).executes(c->Gondor.visit(c.getSource().getPlayerOrException(),Gondor.ARDA)))
            .then(Commands.literal("atlas").executes(c->SettlementAtlas.describe(c.getSource(),""))
                .then(Commands.argument("waypoint",StringArgumentType.word())
                    .suggests((c,b)->net.minecraft.commands.SharedSuggestionProvider.suggest(SettlementAtlas.index().byId().keySet(),b))
                    .executes(c->SettlementAtlas.describe(c.getSource(),StringArgumentType.getString(c,"waypoint")))))
            .then(Commands.literal("status").executes(c->{
                Realm r=Marches.ledger(c.getSource().getServer()).realm;
                c.getSource().sendSuccess(()->Component.literal("Marches: towns="+r.towns.size()+" hour="+r.hour+" trips="+r.trips.size()+" dimension="+r.dimension),false); return 1;
            }))
            .then(Commands.argument("action",StringArgumentType.greedyString()).suggests((ctx,b)->{
                for(String a:ACTIONS) if(a.startsWith(b.getRemaining())) b.suggest(a);
                return b.buildFuture();
            }).executes(c->run(c.getSource().getPlayerOrException(),StringArgumentType.getString(c,"action")))));
    }
    static void say(ServerPlayer p,String text) { p.sendSystemMessage(Component.literal(text)); }
    static void link(ServerPlayer p,String label,String command) {
        p.sendSystemMessage(Component.literal("› "+label).withStyle(s->s.withColor(ChatFormatting.GOLD)
            .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,command))
            .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,Component.literal(command)))));
    }
    static void row(ServerPlayer p,String title,String... entries) {
        var line=Component.literal(title+"  ").withStyle(ChatFormatting.GRAY);
        for(int i=0;i<entries.length;i+=2) {
            String command="/marches "+entries[i+1];
            line.append(Component.literal("["+entries[i]+"] ").withStyle(s->s.withColor(ChatFormatting.GOLD)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND,command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,Component.literal(command)))));
        }
        p.sendSystemMessage(line);
    }
    static void menu(ServerPlayer p,Realm r) {
        Citizen c=r.citizen(p.getStringUUID());
        link(p,"Кольца власти · поиски реликвий","/marches rings");
        link(p,"Военный совет · государства и снабжение","/marches council");
        link(p,"Владения · стройка и совет","/marches lords");
        link(p,"Первые шаги · от родины до своего участка","/marches first");
        link(p,"История героя · прошлое и титулы","/marches history");
        link(p,"Книга героя · характеристики и навыки","/marches hero");
        link(p,"Открыть окно поселения и караванов","/marches window");
        say(p,"ТРАКТЫ СРЕДИЗЕМЬЯ  ·  день "+(r.hour/24+1)+"  ·  "+c.coins+" серебра");
        row(p,"Путеводитель","Карта","map","Караваны","routes","Слухи","news","Алая книга","journal");
        if(r.dimension.equals("lotr:middle_earth")) link(p,"Поселения на карте LOTR","/marches atlas");
        row(p,"Управление","Рынок","market","Земля и дело","land","Договоры","contract","Фракции","factions");
        String nearest=here(p,r)?r.nearest(p.getBlockX(),p.getBlockZ()).name:"Средиземье за порталом LOTR";
        say(p,"Ближайший ориентир — "+nearest+".");
    }
    static boolean here(ServerPlayer p,Realm r) { return p.serverLevel().dimension().location().toString().equals(r.dimension); }
    static Town local(ServerPlayer p,Realm r) {
        require(here(p,r),"Действие доступно в "+r.dimension+".");
        for(var inn:r.inns.values())if(net.minecraft.core.BlockPos.of(inn.desk).distToCenterSqr(p.position())<144)
            return r.towns.get(r.justice.rooms.get(inn.room).town);
        for(var id:List.of(RiverTrade.LAKE,RiverTrade.FOREST))
            if(r.towns.containsKey(id)&&RiverPorts.near(p,id))return r.towns.get(id);
        if(DeepHalls.inside(p)&&r.towns.containsKey(Delving.CITY))return r.towns.get(Delving.CITY);
        for(var route:Moria.values())if(route.inside(p)&&r.towns.containsKey(route.id))return r.towns.get(route.id);
        if(r.towns.containsKey("helms_deep") && Math.hypot(p.getX()-SettlementAtlas.HORNBURG_X,p.getZ()-SettlementAtlas.HORNBURG_Z)<=64)
            return r.towns.get("helms_deep");
        if(r.towns.containsKey(Edoras.CITY)&&Edoras.near(p))return r.towns.get(Edoras.CITY);
        Town city=r.towns.get(MinasBakery.CITY);
        if(city!=null && (net.neoforged.fml.ModList.get().isLoaded("millenaire")&&MinasDistricts.near(p) || MinasBakery.STATION.distToCenterSqr(p.getX(),p.getY(),p.getZ())<=24*24 || MinasBakery.GATE.distToCenterSqr(p.getX(),p.getY(),p.getZ())<=24*24)) return city;
        Town t=r.nearest(p.getBlockX(),p.getBlockZ());
        require(t.distance(p.getBlockX(),p.getBlockZ())<=64,"Доберитесь до рынка. Координаты есть в /marches map.");
        return t;
    }
    static int number(String[] a,int i,int min,int max) {
        require(i<a.length,"Не хватает числового параметра.");
        int v;
        try { v=Integer.parseInt(a[i]); } catch(NumberFormatException e) { throw new IllegalArgumentException("Введите целое число."); }
        require(v>=min && v<=max,"Допустимый диапазон "+min+"–"+max+"."); return v;
    }
    static <T extends Enum<T>> T kind(Class<T> type,String[] a,int index) {
        require(index<a.length,"Выберите вариант: "+Arrays.toString(type.getEnumConstants()));
        try { return Enum.valueOf(type,a[index].toUpperCase(Locale.ROOT)); }
        catch(IllegalArgumentException ex) { throw new IllegalArgumentException("Варианты: "+Arrays.toString(type.getEnumConstants())); }
    }
    static Town destination(Realm r,String[] a,int i) {
        require(i<a.length && r.towns.containsKey(a[i]),"Укажите поселение из /marches map."); return r.towns.get(a[i]);
    }
    static Plot plot(Citizen c,Town t) {
        var lot=c.active(t.id);
        require(lot!=null,"Сначала приобретите участок у этого поселения.");
        return lot;
    }
    static void spend(Citizen c,int n) { require(c.coins>=n,"Не хватает серебра."); c.coins-=n; }

    static int run(ServerPlayer p,String args) {
        try { return runChecked(p,args); }
        catch(IllegalArgumentException ex) { say(p,"✦ "+ex.getMessage()); return 0; }
    }
    static int runChecked(ServerPlayer p,String args) {
        var d=Marches.ledger(p.server); Realm r=d.realm;
        String uuid=p.getStringUUID(); Citizen c=r.citizen(uuid);
        String[] a=args.trim().toLowerCase(Locale.ROOT).split("\\s+");
        require(c.law.seconds==0,"Вы отбываете срок · "+c.law.seconds+" с");
        switch(a[0]) {
            case "" -> menu(p,r);
            case "districts" -> {
                var city=local(p,r);
                if(WestRoad.town(city.id)){TownWindow.open(p,TownWindow.Page.WEST);break;}
                if(RiverTrade.port(city.id)){TownWindow.open(p,TownWindow.Page.RIVER);break;}
                if(NorthTrade.city(city.id)){TownWindow.open(p,TownWindow.Page.NORTH);break;}
                require(net.neoforged.fml.ModList.get().isLoaded("millenaire")&&(city.id.equals(MinasBakery.CITY)||city.id.equals(Edoras.CITY)||city.id.equals(FortSupply.CITY)||city.id.equals(Delving.CITY)),
                    "Доберитесь до Минас Тирита, Эдораса, Хорнбурга, Кхазад-дума, Эребора, Дейла, Озёрного города или залов Трандуила.");
                TownWindow.open(p,city.id.equals(Delving.CITY)?TownWindow.Page.DEPTHS:city.id.equals(FortSupply.CITY)?TownWindow.Page.GARRISON:city.id.equals(Edoras.CITY)?TownWindow.Page.HEARTHS:TownWindow.Page.DISTRICTS);
            }
            case "settlements" -> {
                if(StaticMap.middleEarth(p.serverLevel())&&net.neoforged.fml.ModList.get().isLoaded("millenaire"))
                    say(p,AtlasVillages.audit(p.serverLevel(),r));
                else say(p,"Откройте Средиземье с установленным Millénaire.");
            }
            case "people" -> TownWindow.open(p,TownWindow.Page.PEOPLE);
            case "jobs" -> TownWindow.open(p,TownWindow.Page.WORK);
            case "first" -> {
                if(a.length==1)TownWindow.open(p,TownWindow.Page.FIRST);
                else {
                    require(a.length==2,"Откройте /marches first.");
                    var town=local(p,r);
                    switch(a[1]){
                        case "accept" -> FirstSteps.accept(c,town);
                        case "deliver" -> {
                            require(!p.isSpectator()&&!p.isCreative(),"Сдайте зерно в режиме выживания или приключений.");
                            FirstSteps.deliver(c,town,()->remove(p,Items.WHEAT,FirstSteps.WHEAT));
                            d.setDirty();
                            HeroProgress.reward(p,Chronicle.Source.ERRAND,FirstSteps.XP);
                        }
                        default -> throw new IllegalArgumentException("Откройте /marches first.");
                    }
                    if(a[1].equals("accept"))say(p,c.journal.getLast());
                    else say(p,"Зерно передано · +"+FirstSteps.SILVER+" серебра.");
                    link(p,"Следующий шаг","/marches first");
                }
            }
            case "justice" -> Wards.command(p,r,c,a);
            case "history" -> HistoryMenu.open(p);
            case "hero" -> HeroMenu.open(p);
            case "paths" -> LoreMenu.paths(p);
            case "window" -> TownWindow.open(p,TownWindow.Page.HOME);
            case "start" -> {require(c.origin.isEmpty(),"Место старта уже выбрано."); TownWindow.open(p,TownWindow.Page.ORIGIN);}
            case "lords" -> Lords.action(p,r,c,a);
            case "found" -> TownWindow.open(p,TownWindow.Page.FOUND);
            case "market" -> TownWindow.open(p,TownWindow.Page.TRADE);
            case "caravans" -> TownWindow.open(p,TownWindow.Page.TRIPS);
            case "roadside" -> Roadside.help(p,d,a);
            case "map" -> Roads.atlas(p,r,c,a);
            case "moon" -> BookMenu.post(p,7,null);
            case "cellar" -> BookMenu.post(p,-7,null);
            case "craft" -> BookMenu.post(p,-6,null);
            case "tales" -> BookMenu.post(p,-5,null);
            case "bestiary" -> BookMenu.post(p,6,null);
            case "lair" -> BookMenu.post(p,5,null);
            case "rings" -> BookMenu.post(p,4,null);
            case "council" -> BookMenu.post(p,3,null);
            case "roads" -> {
                if(a.length==1)Roads.show(p,r,p.blockPosition());
                else Roads.guide(p,c,a[1]);
            }
            case "mail","coach" -> PostOffice.command(p,r,args,a[0].equals("coach"));
            case "guild" -> BookMenu.guild(p);
            case "vault","wire" -> {
                local(p,r);
                if(a[0].equals("vault"))BookMenu.banking(p,null,0);
                else {
                    require(a.length==3,"/marches wire имя сумма");
                    var recipient=p.server.getPlayerList().getPlayerByName(a[1]);
                    require(recipient!=null&&recipient!=p,"Выберите другого игрока в сети.");
                    BookMenu.banking(p,recipient,number(a,2,1,100000));
                }
            }
            case "inn" -> WaysideInn.command(p,r,a);
            case "journal","book" -> {
                if(a.length==3&&a[1].equals("invite"))BookMenu.invite(p,a[2]);
                else if(a[0].equals("journal"))BookMenu.resume(p);else BookMenu.open(p);
            }
            case "notes" -> {
                say(p,"Алая книга · "+c.coins+" серебра · торговый опыт "+c.skill);
                link(p,"Первые шаги · текущее поручение и владение","/marches first");
                c.journal.forEach(s->say(p,s));
                for(Contract k:c.contracts) say(p,"№"+k.id+" · "+r.towns.get(k.town).name+" · "+k.good.label+" ×"+k.quantity+" · следующая поставка в час "+k.next+" · срывы "+k.missed);
                if(!c.companion.isEmpty()) say(p,"Спутник — "+c.companion);
            }
            case "news" -> { say(p,"Трактирные вести"); r.news.stream().skip(Math.max(0,r.news.size()-7)).forEach(s->say(p,s)); }
            case "routes" -> {
                for(Trip j:r.trips) inspectTrip(p,r,j);
                if(r.trips.isEmpty()) say(p,"Обозы готовятся к отправлению.");
                if(here(p,r)) {
                    Town town=r.nearest(p.getBlockX(),p.getBlockZ());
                    for(var route:Moria.values())if(route.inside(p)&&r.towns.containsKey(route.id))town=r.towns.get(route.id);
                    Town v=town;
                    if(v.distance(p.getBlockX(),p.getBlockZ())<=64 || (Moria.of(v.id)!=null&&Moria.of(v.id).inside(p))) for(Town to:r.towns.values()) if(to!=v && r.relations(to.ruler,v.ruler)>=0)
                        if(v.riverside && to.riverside) row(p,to.name,"Обоз с зерном","send "+to.id+" grain 4 road","Баржа с лесом","send "+to.id+" wood 4 river");
                        else row(p,to.name,"Везти 4 зерна","send "+to.id+" grain 4 road");
                }
            }
            case "escort" -> enroll(p,r,c,a);
            case "scout" -> { require(here(p,r),"Перейдите в Средиземье."); scout(p,r,c); }
            default -> act(p,r,local(p,r),c,uuid,a);
        }
        d.setDirty(); return 1;
    }
    static void inspectTrip(ServerPlayer p,Realm r,Trip j) {
        if(RiverPorts.crossing(r,j)&&!RiverPorts.atPier(j,r.hour+(p.server.overworld().getGameTime()-r.lastTick)/1000d)){
            say(p,"Баржа №"+j.id+" · "+j.good.label+" ×"+j.load+" · между пристанями · до прибытия "+(j.end-r.hour)+" ч.");
            return;
        }
        int[] at=Scenery.position(r,j,(p.server.overworld().getGameTime()-r.lastTick)/1000d);
        say(p,"№"+j.id+" "+j.driver+" · "+r.towns.get(j.from).name+" → "+r.towns.get(j.to).name+" · "+j.good.label+" ×"+j.load
            +" · позиция "+at[0]+", "+at[1]+(j.atCityGate?" · разгрузка у главных ворот":" · осталось "+(j.end-r.hour)+" ч."));
        if(j.kind==Passage.ROAD || j.kind==Passage.RIVER) link(p,"Сопровождать рейс №"+j.id,"/marches escort "+j.id);
        if(j.owner.equals(p.getStringUUID())) link(p,"Нанять охранника за 5 серебра","/marches guards "+j.id);
    }

    private static void act(ServerPlayer p,Realm r,Town t,Citizen c,String uuid,String[] a) {
        require(c.law.seconds==0,"Вы отбываете срок · "+c.law.seconds+" с");
        switch(a[0]) {
            case "market" -> {
                say(p,t.name+" · склад и прилавки. Малый остаток повышает цену.");
                for(Good g:Good.values())if(RiverTrade.market(t,g)) row(p,g.label+" · "+t.get(g),
                        "купить "+t.retail(g,c,r.hour),"buy "+g+" 1","продать "+t.quote(g,c.skill,false,r.hour),"sell "+g+" 1");
                say(p,"Кошельки: мельник "+t.wallets.get("miller")+", кузнец "+t.wallets.get("smith")+", трактирщик "+t.wallets.get("innkeeper")+".");
                link(p,"Банк и торги","/marches vault");
                row(p,"Почтовый двор","Получить почту","mail","Рейсы","coach","Тракты","roads");
                row(p,"Лавка","Вложить 30 серебра","invest","Кредит","loan","Вернуть долг","repay","Внести монету","bank 1","Забрать монету","mint 1");
                if(t.fairUntil>r.hour) link(p,"Ярмарочный мастер · купить за 12 серебра","/marches fair");
                if(t.floodUntil>r.hour) link(p,"Починить мост · 6 брёвен","/marches repair");
                if(t.id.equals("watch") && t.restoration<3) link(p,"Восстановить заставу · этап "+(t.restoration+1),"/marches restore");
            }
            case "fair" -> {
                require(t.fairUntil>r.hour && t.fairStock>0,"Мастер уже свернул прилавок.");
                Item item=Marches.item(t.culture.equals("shire")?"lotr:hobbit_pipe":"lotr:dwarf_steel_ingot");
                if(item==Items.AIR) item=Items.EMERALD;
                spend(c,12); t.wallets.merge("innkeeper",12,Integer::sum); t.fairStock--; give(p,item,1); say(p,"Покупка на ярмарке завершена.");
            }
            case "restore" -> {
                require(t.id.equals("watch") && t.restoration<3,"Здесь нет незавершённой заставы.");
                if(t.restoration==0) { remove(p,Items.OAK_LOG,6); t.projects++; t.wallets.merge("innkeeper",30,Integer::sum); }
                if(t.restoration==1) {
                    remove(p,Items.IRON_INGOT,4);
                    t.residents.add(new Resident("r"+(++r.serial),"Берен","smith",t.residents.size()));
                }
                if(t.restoration==2) { require(!c.companion.isEmpty(),"Для командования нужен нанятый спутник."); t.guards+=2; t.garrisonBonus+=2;
                    t.residents.add(new Resident("r"+(++r.serial),c.companion,"captain",t.residents.size())); c.companion=""; }
                t.restoration++; c.credit(t,2); c.note("Восстановление заставы · этап "+t.restoration+" из 3."); say(p,c.journal.getLast());
            }
            case "buy","sell" -> trade(p,r,t,c,kind(Good.class,a,1),number(a,2,1,64),a[0].equals("buy"));
            case "bank","mint" -> {
                int n=number(a,1,1,64); Item coin=Marches.item("lotr:silver_coin");
                require(coin!=Items.AIR,"Для обмена физических монет нужен LOTR DL.");
                if(a[0].equals("bank")) { remove(p,coin,n); c.coins+=n; }
                else { spend(c,n); give(p,coin,n); }
                say(p,"Баланс — "+c.coins+" серебра.");
            }
            case "invest" -> {
                int shares=c.investments.getOrDefault(t.id,0); require(shares<5,"Вы приобрели все доступные доли.");
                spend(c,30); c.investments.put(t.id,shares+1); t.wallets.merge("innkeeper",30,Integer::sum);
                say(p,"Куплена доля трактира. Выплата приходит после продажи еды жителям.");
            }
            case "loan" -> {
                require(c.account.loan==null && c.trust.getOrDefault(t.id,0)>=4 && c.debts.getOrDefault(t.id,0)==0,"Для кредита нужно 4 доверия и погашенный долг.");
                require(t.treasury>=30,"В казне мало серебра."); t.treasury-=30; c.coins+=30; c.debts.put(t.id,33);
                c.note("Заём в "+t.name+" — вернуть 33 серебра."); say(p,"Вы получили 30 серебра.");
            }
            case "repay" -> {
                int debt=c.debts.getOrDefault(t.id,0); require(debt>0,"Здесь нет долга.");
                spend(c,debt); t.treasury+=debt; c.debts.remove(t.id); c.credit(t,1); say(p,"Долг погашен.");
            }
            case "land","claim","open","hire","manage","work","deposit","take","contract" -> Estates.act(p,r,t,c,a);
            case "send" -> {
                Town dest=destination(r,a,1); Good g=kind(Good.class,a,2); int n=number(a,3,1,48);
                Passage mode=kind(Passage.class,a,4);
                require(!g.west()||WestRoad.town(t.id)&&WestRoad.town(dest.id),"Местные товары возят между Хоббитоном и Бри.");
                require(!g.riverGoods()||RiverTrade.pair(t,dest),"Речные товары отправляются между двумя пристанями.");
                require(mode==Passage.ROAD || mode==Passage.RIVER,"Выберите ROAD или RIVER.");
                require(count(p,Marches.item(g.item))>=n,"Возьмите груз с собой.");
                Plot manifest=new Plot(); manifest.add(g,n);
                Trip trip=WorldEconomy.dispatch(r,t,dest,g,n,mode,uuid,manifest);
                remove(p,Marches.item(g.item),n); say(p,"Нанят возница "+trip.driver+". Рейс №"+trip.id+" · сбор "+trip.toll+".");
            }
            case "guards" -> {
                Trip j=findTrip(r,a); require(uuid.equals(j.owner)&&j.from.equals(t.id)&&j.guards<4 && t.guards>2,"Нельзя назначить стражу.");
                spend(c,5); t.guards--; j.guards++; say(p,"Боец присоединился к обозу.");
            }
            case "factions" -> {
                say(p,t.name+" · народ "+t.culture+" · власть "+t.ruler+" · гарнизон "+t.guards+" · лошади "+t.mounts+" · пошлина "+t.tax+" · недовольство "+t.unrest);
                say(p,"Служба "+(allegiance(p,c).isEmpty()?"свободен":allegiance(p,c))+" · доверие "+c.trust.getOrDefault(t.id,0)+" · репутация "+standing(p,c,t));
                row(p,"Служба","Снабжение","aid","Огонь Гондора","beacon","Нанять спутника","companion");
                for(Town v:r.towns.values()) if(v!=t && !v.ruler.equals(t.ruler))
                    row(p,v.name+" · отношения "+r.relations(t.ruler,v.ruler),"Посольство","treaty "+v.id);
                for(Town other:r.towns.values()) if(other!=t && r.relations(t.ruler,other.ruler)<0) link(p,"Поход на "+other.name,"/marches war "+other.id);
            }
            case "oath" -> say(p,c.origin.isEmpty()?"Выберите фракцию в окне /marches start.":"Верность фракции определена при выборе происхождения.");
            case "aid" -> { remove(p,Items.BREAD,4); t.add(Good.BREAD,4); t.localSupport=Math.min(6,t.localSupport+1); c.credit(t,3); say(p,"Дозор получил провиант. Доверие выросло."); }
            case "war" -> {
                require(allegiance(p,c).equals(t.ruler) && standing(p,c,t)>=6,"Нужны присяга и 6 репутации.");
                WorldEconomy.muster(r,t,destination(r,a,1),false); say(p,"Гарнизон выступил.");
            }
            case "treaty","armistice" -> {
                Town other=destination(r,a,1); require(!t.ruler.equals(other.ruler),"Выберите другую фракцию.");
                require(c.trust.getOrDefault(t.id,0)>=4 && allegiance(p,c).equals(t.ruler),"Послу нужны местное доверие 4 и присяга.");
                r.campaign.embassy(r,c,t,other,a[0].equals("armistice"));say(p,r.news.getLast());
            }
            case "evacuate" -> {
                Town dest=destination(r,a,1); require(t!=dest && dest.residents.size()<dest.housing,"В принимающем поселении нужно жильё.");
                require(t.unrest>0 || r.trips.stream().anyMatch(j->j.kind==Passage.ARMY && j.to.equals(t.id)),"Поселение сейчас в безопасности.");
                Resident v=t.residents.stream().filter(Lineage::canMove).findFirst().orElseThrow(()->new IllegalArgumentException("Нет свободных переселенцев."));
                remove(p,Items.BREAD,3); t.residents.remove(v); v.relocate(t); t.linked=dest.linked=false; v.home=dest.residents.size(); dest.residents.add(v); c.credit(t,2);
                c.note(v.name+" получил кров в "+dest.name+"."); say(p,c.journal.getLast());
            }
            case "beacon" -> { WorldEconomy.signal(r,t); say(p,"На огонь ответила союзная застава."); }
            case "repair" -> { require(t.floodUntil>r.hour,"Переправа открыта."); remove(p,Items.OAK_LOG,6); t.floodUntil=r.hour; c.credit(t,4); say(p,"Мост восстановлен. Новые обозы идут прямой дорогой."); }
            case "companion" -> {
                require(c.companion.isEmpty(),"Спутник уже в вашем отряде."); require(t.guards>=2,"Нет свободного бойца.");
                spend(c,18); t.guards--; c.companion=t.culture.equals("dwarves")?"Орри":"Следопыт Алвин";
                c.note(c.companion+" присоединился в "+t.name+"."); say(p,c.companion+" теперь сопровождает вас. /marches scout — разведка.");
            }
            default -> throw new IllegalArgumentException("Откройте /marches для выбора действия.");
        }
    }
    static final Map<String,String> PEOPLES=Map.ofEntries(
        Map.entry("gondor","GONDOR"),Map.entry("bree","BREE"),Map.entry("shire","HOBBIT"),
        Map.entry("dwarves","BLUE_MOUNTAINS"),Map.entry("mordor","MORDOR"),Map.entry("rohan","ROHAN"),
        Map.entry("east","RHUDEL"),Map.entry("harad","NEAR_HARAD"),Map.entry("erebor","DURINS_FOLK"),
        Map.entry("elven","HIGH_ELF"),Map.entry("wood_elves","WOOD_ELF"),Map.entry("isengard","ISENGARD"));
    static String allegiance(ServerPlayer p,Citizen c) {
        if(!c.origin.isEmpty()) return c.oath;
        String nativeOath=p.getPersistentData().getCompound("lotr_reputation").getString("pledge");
        if(nativeOath.isEmpty()) return c.oath;
        return PEOPLES.entrySet().stream().filter(e->e.getValue().equalsIgnoreCase(nativeOath)).map(Map.Entry::getKey).findFirst().orElse(nativeOath);
    }
    static int standing(ServerPlayer p,Citizen c,Town t) {
        return c.standing.getOrDefault(t.ruler,0)+(int)p.getPersistentData().getCompound("lotr_reputation").getFloat(PEOPLES.getOrDefault(t.ruler,t.ruler));
    }
    static void scout(ServerPlayer p,Realm r,Citizen c) {
        require(!c.companion.isEmpty(),"Нужен спутник.");
        Town t=r.nearest(p.getBlockX(),p.getBlockZ());
        if(c.companion.equals("Орри")) {
            var origin=p.blockPosition();
            for(var pos:BlockPos.betweenClosed(origin.offset(-6,-8,-6),origin.offset(6,0,6)))
                if(p.level().getBlockState(pos).is(net.minecraft.tags.BlockTags.IRON_ORES)) { say(p,"Орри распознал рудную жилу у "+pos.toShortString()+"."); return; }
            say(p,"Орри осмотрел кладку. Железа поблизости не видно.");
        } else {
            Trip best=null; double distance=Double.MAX_VALUE;
            for(Trip j:r.trips) { int[] pos=Scenery.position(r,j,0); double n=Math.hypot(pos[0]-p.getX(),pos[1]-p.getZ()); if(n<distance){best=j;distance=n;} }
            if(best==null) say(p,"Следов свежего обоза у "+t.name+" нет."); else inspectTrip(p,r,best);
        }
    }
    static void enroll(ServerPlayer p,Realm r,Citizen c,String[] a) {
        Trip j=findTrip(r,a);
        require(j.kind==Passage.ROAD || j.kind==Passage.RIVER,"Здесь нет торгового обоза.");
        require(c.escort.isEmpty() && j.escort.isEmpty(),"Охрана уже назначена.");
        require(!RiverPorts.crossing(r,j)||RiverPorts.atPier(j,r.hour+(p.server.overworld().getGameTime()-r.lastTick)/1000d),
            "Дождитесь баржи у одной из пристаней.");
        int[] pos=Scenery.position(r,j,(p.server.overworld().getGameTime()-r.lastTick)/1000d);
        require(here(p,r) && Math.hypot(pos[0]-p.getX(),pos[1]-p.getZ())<72,"Доберитесь до обоза.");
        c.escort=""+j.id; j.escort=p.getStringUUID(); say(p,"Вы в охране. Для выплаты встретьте обоз на последнем участке пути.");
    }
    static Trip findTrip(Realm r,String[] a) {
        int id=number(a,1,1,Integer.MAX_VALUE);
        return r.trips.stream().filter(j->j.id==id).findFirst().orElseThrow(()->new IllegalArgumentException("Рейс завершён или неизвестен."));
    }
    static int count(ServerPlayer p,Item item) {
        return p.getInventory().items.stream().filter(s->s.is(item)&&s.getComponentsPatch().isEmpty()).mapToInt(ItemStack::getCount).sum();
    }
    static void remove(ServerPlayer p,Item item,int n) {
        require(count(p,item)>=n,"В инвентаре нужно "+n+" обычных предметов.");
        int left=n;
        for(ItemStack s:p.getInventory().items) if(s.is(item)&&s.getComponentsPatch().isEmpty()) {
            int take=Math.min(left,s.getCount()); s.shrink(take); left-=take; if(left==0) break;
        }
        p.getInventory().setChanged();
    }
    static void give(ServerPlayer p,Item item,int n) {
        ItemStack stack=new ItemStack(item,n);
        if(!p.getInventory().add(stack)) p.drop(stack,false);
    }
    static void trade(ServerPlayer p,Realm r,Town t,Citizen c,Good g,int n,boolean buying) {
        require(RiverTrade.market(t,g),"Здесь нет такого товара.");
        Item item=Marches.item(g.item); String shop=t.merchant(g);
        require(!buying || t.get(g)>=n,"На прилавке мало товара.");
        require(buying || count(p,item)>=n,"Возьмите товар с собой.");
        boolean discounted=false;
        int total=0,initial=t.get(g);
        // Quote each marginal unit so splitting a stack yields the same price.
        for(int i=0;i<n;i++) { total+=buying?t.retail(g,c,r.hour):t.quote(g,c.skill,false,r.hour); t.add(g,buying?-1:1); }
        t.goods.put(g,initial);
        if(buying) {
            int cost=n==1?FateMenu.purchase(p,c,t,g,r.hour):total;
            spend(c,cost);
            if(cost<total){discounted=true;c.dealPercent=0;c.dealUntil=0;c.dealTown="";}
            total=cost;
            t.wallets.merge(shop,total,Integer::sum); t.add(g,-n); give(p,item,n);
        } else {
            require(t.wallets.get(shop)>=total,"У этого купца закончились деньги.");
            remove(p,item,n); t.add(g,n); t.wallets.merge(shop,-total,Integer::sum); c.coins+=total;
        }
        HeroProgress.trade(p,c,discounted);
        c.skill=Math.min(60,c.skill+1); say(p,(buying?"Куплено":"Продано")+" — "+g.label+" ×"+n+" за "+total+". Баланс "+c.coins+".");
    }
}
