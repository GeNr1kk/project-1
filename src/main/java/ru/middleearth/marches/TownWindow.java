package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import static ru.middleearth.marches.Realm.*;

/** A server-owned, read-only inventory window. Every selectable icon is a server action. */
final class TownWindow extends ChestMenu {
    enum Page {
        CITY_COUNCIL("Зал совета"), CITY_ARCHIVE("Архив цитадели"), CITY_REGISTRY("Палата семей"),
        CITY_SCHOOL("Школа ремёсел"), CITY_SUPPLY("Палата снабжения"),
        LORDS("Владения"), BUILD("Строительный двор"), RULE("Совет поселения"), RIGHTS("Права на владение"),
        HOME("Путеводитель"), FIRST("Первые шаги"), ORIGIN("Выбор происхождения"), TRADE("Торговые ряды"),
        TRIPS("Караваны"), SHIP("Отправка груза"), FOUND("Основать поселение"),
        PEOPLE("Семьи и знакомства"), WORK("Мастера и ремёсла"), COUNCIL("Совет наместника"), ADDRESSES("Адресная книга"), DISTRICTS("Кварталы Белого города"), COURTS("Ремесленные дворы"), WEST("Шир и Бри · ярмарки"), RIVER("Лесная река · пристани"), NORTH("Дейл и Эребор · торговый путь"), DEPTHS("Кхазад-дум · подъёмник"), GARRISON("Гарнизон Хорнбурга"), HEARTHS("Очаги Эдораса"), TALK("Разговор"), DISCOVERY("Открытые места");
        final String title;
        Page(String title){this.title=title;}
    }
    private static final List<String> SAYINGS=List.of("Доброго пути, странник.","К полудню на рынке людно.",
            "Слыхали колокольчик? Скоро прибудет обоз.","Если ищете работу, загляните на площадь.","Пора домой, пока светло.");
    private static final List<String> WATCH=List.of("На стене смена на рассвете.","У ворот держите дорогу свободной.",
            "Ночью мы ходим дозором по двое.","С башни обоз видно раньше, чем слышно.","За этой площадью начинается мой обход.");
    private static final List<String> WORKSHOP=List.of("У горна сегодня жарко.","Доброе железо зря не трачу.",
            "К вечеру закончу заказ.","Обоз привёз новые инструменты.","Мастерская открыта с рассвета.");
    private List<String> lines=SAYINGS;
    final ServerPlayer player;
    final SimpleContainer icons;
    final Map<Integer,Runnable> actions=new HashMap<>();
    Page page;
    int offset, quantity=1;
    Good cargo=Good.GRAIN;
    boolean river;
    String speaker="",speech="",feedback="";
    static void open(ServerPlayer p,Page page) { show(p,page,"",""); }
    private Entity guide;
    private int talkingTo=-1;
    private Town speakerTown;
    private Resident worker;
    static void talk(ServerPlayer p,Entity npc) {
        if(npc instanceof net.minecraft.world.entity.LivingEntity living&&living.isSleeping()){
            p.displayClientMessage(Component.literal(npc.getName().getString()+" спит. Приходите утром."),true);
            return;
        }
        if(npc.getTags().stream().anyMatch(tag->tag.startsWith("mar_guide_"))){
            show(p,Page.TALK,npc.getName().getString(),"Проведу вас через гору. Решайте, когда идти.");
            if(p.containerMenu instanceof TownWindow window){
                window.talkingTo=npc.getId();window.guide=npc;window.draw();window.sendAllDataToRemote();
            }
            return;
        }
        Town speakerTown=null;
        Resident worker=null;
        String name=npc.getName().getString();
        var pool=name.contains("Дозор") || name.contains("Стража") || name.contains("комендант")?WATCH:
                name.contains("Ремесленник") || name.contains("кузнец")?WORKSHOP:SAYINGS;
        var realm=Marches.ledger(p.server).realm;
        for(String tag:npc.getTags())if(tag.startsWith("marches_town_")){
            var town=realm.towns.get(tag.substring("marches_town_".length()));
            if(town==null)continue;
            for(var resident:town.residents)if(npc.getTags().contains("mar_local_"+resident.id)){
                speakerTown=town;worker=resident;
                pool=residentLines(town,resident,Routine.clock(realm.hour,p.serverLevel().getDayTime()),pool);
                if(resident.trait!=null){
                    pool=new ArrayList<>(pool);
                    pool.add(resident.trait.line);
                    for(var other:town.residents)if(other!=resident){
                        int score=Society.affinity(resident,other);
                        if(score<=-25)pool.add(other.name+" и я опять разошлись во мнениях.");
                        else if(score>=65)pool.add(other.name+" всегда выручит меня в трудную минуту.");
                        else if(Society.kin(resident,other))pool.add(other.name+" и я из одного рода.");
                    }
                }
                if(npc.getTags().contains("marches_inn")&&!resident.job.equals("innkeeper"))
                    pool=List.of("Присаживайтесь, у нас ещё есть место.","После смены хорошо посидеть у огня.",
                            "Расскажите, что слышно на тракте.","Кто нынче запоёт первым?","Скоро домой, утром снова за работу.");
                break;
            }
        }
        show(p,Page.TALK,name,pool.get(p.getRandom().nextInt(pool.size())));
        if(p.containerMenu instanceof TownWindow menu){
            menu.talkingTo=npc.getId();menu.lines=pool;menu.speakerTown=speakerTown;menu.worker=worker;menu.draw();
        }
    }
    static List<String> residentLines(Town t,Resident person,int hour,List<String> fallback){
        String evening=hour%24>=19||hour%24<6?"Работа подождёт до рассвета.":"Загляните на рынок до заката.";
        if(person.minor())return List.of("Покажете дорогу на площадь?","Я помогаю дома.","Когда вырасту, тоже освою ремесло.","Слушаю рассказы путников.","К вечеру мне пора домой.");
        var job=Profession.of(t,person);
        if(job==null)return fallback;
        if(job==Profession.SMITH)return WORKSHOP;
        if(job==Profession.MINER)return List.of("С утра спускаюсь за рудой.","В запасе руды осталось "+t.get(Good.ORE)+".",
            "В глубине слушай, как дышит камень.","Светильник береги как зеницу ока.","Отнесу лучшую руду кузнецу.");
        if(job==Profession.MASON)return List.of("Кладку проверяю по отвесу.","На складе камня осталось "+t.get(Good.STONE)+".",
            "У каждой глыбы свой излом.","Эти своды ещё простоят века.","Не спеши, когда режешь камень.");
        if(job==Profession.COOK||job==Profession.BAKER)return List.of("Сегодня хлеб с тмином.","К столу успеем.",
            "Корка должна хрустеть.","Хлеба на рынке осталось "+t.get(Good.BREAD)+".","Принеси мешок зерна, если идёшь к нам.");
        return switch(person.job){
            case "builder" -> List.of(t.fixedCity?"Камни старых стен трогать не велено.":t.villageProject==null?
                    "Жду нового заказа от совета.":"На стройке отработано смен: "+t.villageProject.worked+" из 3.",
                    "На складе брёвен: "+t.get(Good.WOOD)+".","Камня в запасе: "+t.get(Good.STONE)+".",
                    "Для крепкой крыши нужны сухие балки.",evening);
            case "farmer" -> List.of("Зерна на рынке: "+t.get(Good.GRAIN)+".",
                    t.granaryOperating?"Теперь есть где хранить урожай.":"Сырость для зерна хуже мороза.",
                    "Поутру дорога ещё в росе.","К хлебу хорошо бы свежего сыра.",evening);
            case "miller" -> List.of(t.grows()&&!t.millOperating?"Всё жду, когда поставят мельницу.":"С утра проверяю запасы муки.",
                    "Муки на рынке: "+t.get(Good.FLOUR)+".","Хлеба на продажу: "+t.get(Good.BREAD)+".",
                    "Не всякое зерно годится для помола.",evening);
            case "innkeeper" -> List.of("Путникам у нас всегда рады.","У очага ещё есть место.",
                    "В округе живёт семей всё больше.","Свежего хлеба ищите у купца.",evening);
            default -> fallback;
        };
    }
    private static void show(ServerPlayer p,Page page,String speaker,String speech) {
        p.openMenu(new SimpleMenuProvider((id,inventory,viewer)->new TownWindow(id,p,page,new SimpleContainer(54),speaker,speech),
                page==Page.TALK ? Component.translatableWithFallback("marches.screen.talk",page.title) : page==Page.ORIGIN ? Component.translatableWithFallback("marches.screen.origin",page.title) : Component.literal(page.title)));
    }
    private TownWindow(int id,ServerPlayer p,Page page,SimpleContainer icons,String speaker,String speech) {
        super(MenuType.GENERIC_9x6,id,p.getInventory(),icons,6);
        this.icons=icons; this.player=p; this.page=page; this.speaker=speaker; this.speech=speech; draw();
    }
    void icon(int slot,Item item,String text,Runnable action) {
        ItemStack stack=new ItemStack(item); stack.set(DataComponents.CUSTOM_NAME,Component.literal(text));
        icons.setItem(slot,stack); if(action!=null) actions.put(slot,action);
    }
    void navigate(Page next) { open(player,next); }
    void link(int slot,Page next,Item item){icon(slot,item,next.title,()->navigate(next));}
    void command(String args) {
        MarketCommands.runChecked(player,args);
        feedback="Готово.";
    }
    @Override public ItemStack quickMoveStack(Player p,int slot) {return ItemStack.EMPTY;}
    @Override public void clicked(int slot,int button,ClickType type,Player p) {
        if(p!=player || p.containerMenu!=this) return;
        Runnable action=actions.get(slot);
        if(type==ClickType.PICKUP && button==0 && action!=null) {
            feedback="";
            try { action.run(); } catch(IllegalArgumentException e){feedback=e.getMessage();}
        }
        if(p.containerMenu==this){draw();sendAllDataToRemote();}
    }
    @Override public void broadcastChanges() {
        if(player!=null && player.tickCount%20==0 && (page==Page.WORK || page==Page.TALK || page==Page.TRADE || page==Page.COUNCIL || page==Page.DISTRICTS || page==Page.WEST || page==Page.RIVER || page==Page.NORTH || page==Page.DEPTHS || page==Page.GARRISON || page==Page.HEARTHS || page==Page.TRIPS)) draw();
        super.broadcastChanges();
    }
    private void firstSteps(Realm r,Citizen c){
        var step=FirstSteps.step(c);
        icon(4,Items.GOLD_NUGGET,c.coins+" серебра · уровень "+c.hero.level,null);
        switch(step){
            case ORIGIN -> link(22,Page.ORIGIN,Items.COMPASS);
            case OFFER -> {
                icon(11,Items.BREAD,"Хлеб для путников · принести "+FirstSteps.WHEAT+" пшеницы",null);
                icon(15,Items.EXPERIENCE_BOTTLE,"Награда · "+FirstSteps.SILVER+" серебра и "+c.errandXp(FirstSteps.XP)+" опыта до предела уровня",null);
                var town=MarketCommands.local(player,r);
                icon(22,Items.PAPER,"Взять поручение · "+town.name,()->command("first accept"));
            }
            case DELIVERY -> {
                var town=r.towns.get(c.firstTown);
                require(town!=null,"Поселение пока недоступно.");
                icon(11,Items.COMPASS,town.name+" · X "+town.x+" · Z "+town.z,null);
                icon(15,Items.WHEAT,"Обычная пшеница · "+MarketCommands.count(player,Items.WHEAT)+" / "+FirstSteps.WHEAT,null);
                icon(22,Items.BREAD,"Сдать зерно · "+town.name,()->command("first deliver"));
                link(31,Page.TRADE,Items.EMERALD);
            }
            case TRAINING -> icon(22,Items.WRITABLE_BOOK,"Распределить хотя бы одно очко характеристики",()->HeroMenu.open(player));
            case LAND -> {
                icon(11,Items.OAK_SIGN,"Отойдите на 18–54 блока от центра рынка",null);
                var town=MarketCommands.local(player,r);
                int x=player.getBlockX(),z=player.getBlockZ();
                icon(15,Items.COMPASS,town.name+" · X "+town.x+" · Z "+town.z+" · до центра "+town.distance(x,z),null);
                icon(22,Items.OAK_FENCE,"Купить 13 × 13 за 45 серебра · X "+x+" · Z "+z,()->{
                    require(player.getBlockX()==x&&player.getBlockZ()==z&&MarketCommands.local(player,r)==town,
                            "Место изменилось. Проверьте координаты.");
                    command("claim");
                });
            }
            case DONE -> {
                var land=c.plots.getFirst();
                var town=r.towns.get(land.town);
                icon(13,Items.BELL,"Первые шаги завершены · "+(town==null?land.town:town.name),null);
                icon(22,Items.OAK_DOOR,"Мой участок · X "+land.x+" · Z "+land.z,()->{
                    require(MarketCommands.local(player,r)==town,"Вернитесь к своему участку.");
                    command("land");player.closeContainer();
                });
                icon(31,Items.WRITABLE_BOOK,"Книга героя",()->HeroMenu.open(player));
            }
        }
    }
    void draw() {
        icons.clearContent(); actions.clear();
        var realm=Marches.ledger(player.server).realm;
        var citizen=realm.citizen(player.getStringUUID());
        try {
            switch(page) {
                case LORDS, BUILD, RULE, RIGHTS -> Lords.draw(this,player,realm,citizen,page);
                case FIRST -> firstSteps(realm,citizen);
                case HOME -> {
                    icon(29,Items.TRIPWIRE_HOOK,"Печати и правосудие",()->CourtMenu.open(player,null,null));
                    icon(28,Items.FEATHER,"История героя · достижения и титулы",()->HistoryMenu.open(player));
                    link(24,Page.LORDS,Items.GOLDEN_HELMET);
                    icon(26,Items.BOOK,"Алая книга · журнал приключений",()->BookMenu.open(player));
                    link(20,Page.FIRST,Items.WRITTEN_BOOK);
                    link(10,Page.TRADE,Items.EMERALD);link(12,Page.TRIPS,Items.LEAD);
                    link(14,Page.FOUND,Items.OAK_DOOR);link(16,Page.DISCOVERY,Items.MAP);
                    link(33,Page.PEOPLE,Items.PLAYER_HEAD);
                    if(net.neoforged.fml.ModList.get().isLoaded("millenaire"))link(34,Page.ADDRESSES,Items.OAK_SIGN);
                    link(32,Page.WORK,Items.SMITHING_TABLE);
                    icon(30,Items.WRITABLE_BOOK,"Книга героя · характеристики",()->HeroMenu.open(player));
                    icon(31,Items.ENCHANTED_BOOK,"Книга искусств · Древо магии",()->LoreMenu.open(player));
                    if(citizen.origin.isEmpty())link(22,Page.ORIGIN,Items.COMPASS);
                }
                case ORIGIN -> {
                    require(citizen.origin.isEmpty(),"Родина уже выбрана.");
                    for(int i=0;i<Origins.ALL.size();i++) {
                        var choice=Origins.ALL.get(i);
                        icon(i,Items.COMPASS,choice.race()+" · "+choice.label(),()->Origins.start(player,choice));
                        var site=SettlementAtlas.index().byId().get(choice.waypoint());
                        if(site!=null) icons.getItem(i).set(DataComponents.LORE,new net.minecraft.world.item.component.ItemLore(List.of(Component.literal(site.name()))));
                    }
                }
                case TRADE -> {
                    Town town=MarketCommands.local(player,realm);
                    for(Good good:Good.values()) {
                        if(good.specialty())continue;
                        int i=good.ordinal(); Item item=Marches.item(good.item);
                        icon(i,item,"Купить "+good.label+" · "+FateMenu.purchase(player,citizen,town,good,realm.hour)+" серебра · в наличии "+town.get(good),
                            ()->transact(realm,good,true));
                        icon(i+18,item,"Продать "+good.label+" · "+town.quote(good,citizen.skill,false,realm.hour)+" серебра",
                            ()->transact(realm,good,false));
                    }
                    if(NorthTrade.DALE.equals(town.id)){
                        var fish=Good.FISH;
                        icon(10,Items.COD,"Купить рыбу · "+FateMenu.purchase(player,citizen,town,fish,realm.hour)+" · запас "+town.get(fish),()->transact(realm,fish,true));
                        icon(16,Items.COD,"Продать рыбу · "+town.quote(fish,citizen.skill,false,realm.hour),()->transact(realm,fish,false));
                    }
                    if(WestRoad.town(town.id))link(37,Page.WEST,Items.BARREL);
                    if(RiverTrade.port(town.id))link(37,Page.RIVER,Items.OAK_BOAT);
                    if(NorthTrade.city(town.id))link(37,Page.NORTH,Items.CHEST_MINECART);
                    icon(39,Items.AMETHYST_SHARD,"Торг · бросить D20",()->FateMenu.haggle(player,town.id));
                    icon(40,Items.GOLD_NUGGET,town.name+" · кошелёк: "+citizen.coins,null);
                    link(43,Page.SHIP,Items.CHEST_MINECART);
                    icon(28,Items.GOLD_INGOT,"Внести серебряную монету",()->command("bank 1"));
                    icon(29,Items.GOLD_NUGGET,"Получить серебряную монету",()->command("mint 1"));
                    link(33,Page.PEOPLE,Items.PLAYER_HEAD);
                    if(net.neoforged.fml.ModList.get().isLoaded("millenaire"))link(34,Page.ADDRESSES,Items.OAK_SIGN);
                    link(32,Page.WORK,Items.SMITHING_TABLE);
                    icon(30,Items.WRITABLE_BOOK,"Взять кредит",()->command("loan"));
                    icon(31,Items.BOOK,"Вернуть долг",()->command("repay"));
                    icon(32,Items.SUNFLOWER,"Купить долю трактира · 30 серебра",()->command("invest"));
                    if(town.fairUntil>realm.hour)icon(33,Items.EMERALD,"Товар ярмарки · 12 серебра",()->command("fair"));
                    if(town.floodUntil>realm.hour)icon(34,Items.OAK_LOG,"Починить мост · 6 брёвен",()->command("repair"));
                    if(town.id.equals("watch") && town.restoration<3)icon(35,Items.STONE_BRICKS,"Восстановить заставу",()->command("restore"));
                }
                case TRIPS -> {
                    var trips=List.copyOf(realm.trips);
                    int start=pageStart(trips.size(),18);
                    for(int i=start;i<Math.min(start+18,trips.size());i++) {
                        Trip t=trips.get(i); int slot=i-start;
                        String summary="№"+t.id+" "+realm.towns.get(t.from).name+" → "+realm.towns.get(t.to).name+" · "+t.good.label+" ×"+t.load;
                        icon(slot,Items.LEAD,summary+" · сопровождать",()->command("escort "+t.id));
                        if(player.getStringUUID().equals(t.owner)) icon(slot+18,Items.SHIELD,"Охрана №"+t.id+" · 5 серебра",()->command("guards "+t.id));
                    }
                    if(trips.isEmpty()) icon(4,Items.CLOCK,"Обозы готовятся к отправлению",null);
                    link(41,Page.SHIP,Items.CHEST_MINECART);
                }
                case SHIP -> {
                    Town from=MarketCommands.local(player,realm);
                    for(Good good:Good.values())if(RiverTrade.market(from,good))icon(good.specialty()?good.ordinal()+4:good.ordinal(),Marches.item(good.item),
                            (good==cargo?"✓ ":"")+good.label,()->cargo=good);
                    icon(10,Items.BUNDLE,"Груз ×"+quantity+" · изменить",()->quantity=switch(quantity) {
                        case 1 -> 4;
                        case 4 -> 16;
                        case 16 -> 32;
                        default -> 1;
                    });
                    icon(12,river?Items.OAK_BOAT:Items.SADDLE,river?"Баржа · сменить":"Обоз · сменить",()->{river=!river;offset=0;});
                    var towns=realm.towns.values().stream().filter(t->(!cargo.west()||WestRoad.town(t.id))&&(!cargo.riverGoods()||RiverTrade.pair(from,t))&&t!=from && (!river || t.riverside && from.riverside)
                            && realm.relations(from.ruler,t.ruler)>=0).toList();
                    int start=pageStart(towns.size(),18);
                    for(int i=start;i<Math.min(start+18,towns.size());i++) {
                        Town to=towns.get(i);
                        icon(18+i-start,Items.MAP,"Отправить "+cargo.label+" ×"+quantity+" → "+to.name,
                                ()->command("send "+to.id+" "+cargo+" "+quantity+(river?" river":" road")));
                    }
                    link(42,Page.TRIPS,Items.LEAD);
                }
                case FOUND -> {
                    link(31,Page.LORDS,Items.GOLDEN_HELMET);
                    if(citizen.founded.isEmpty()) {
                        icon(12,Items.OAK_SIGN,"Оставьте 300 блоков до стен города и 256 до соседней деревни",null);
                        icon(22,Items.BELL,"Основать здесь управляемую норманнскую деревню Millénaire",()->{Origins.found(player);feedback="Деревня основана.";});
                    } else icon(22,Items.BELL,"Ваше поселение · "+citizen.founded,null);
                }
                case PEOPLE -> {
                    var t=MarketCommands.local(player,realm);
                    var people=Society.people(t);
                    int first=pageStart(people.size(),9);
                    for(int i=first;i<Math.min(people.size(),first+9);i++){
                        var person=people.get(i);
                        Item sign=switch(person.trait){
                            case WARM -> Items.SUNFLOWER;case PROUD -> Items.GOLD_NUGGET;
                            case QUIET -> Items.FEATHER;case CURIOUS -> Items.SPYGLASS;
                            case GENEROUS -> Items.BREAD;case BLUNT -> Items.FLINT;
                        };
                        icon(i-first,sign,person.name+" · "+person.surname+" · "+person.trait.title,()->worker=person);
                    }
                    icon(47,Items.MAP,t.name+" · "+Society.label(t.culture),null);
                    if(people.isEmpty())break;
                    if(Society.seed(t))Marches.ledger(player.server).setDirty();
                    if(worker==null||!people.contains(worker))worker=people.get(first);
                    icon(13,Items.WRITABLE_BOOK,worker.name+" · "+worker.surname+" · "+worker.trait.title,null);
                    icon(22,Items.PAPER,worker.trait.line,null);
                    if(t.fixedCity&&!t.external){
                        var custom=CivicDay.custom(t.culture);
                        icon(10,Items.BELL,custom.meeting()+" · "+custom.gathering()+":00",null);
                        icon(11,Items.EMERALD,"Рынок · "+custom.fair()+":00–"+(custom.fair()+2)+":00",null);
                        icon(19,Items.COMPASS,worker.activity==null||player.serverLevel().getGameTime()-worker.activeAt>60?"Вне поля зрения":worker.activity,null);
                        if(worker.lastCompanion!=null&&!worker.lastCompanion.isEmpty()){
                            for(var partner:people)if(partner.id.equals(worker.lastCompanion)){
                                icon(24,Items.SPRUCE_SIGN,"Последняя встреча · "+partner.name+" · "
                                     +Society.relation(Society.affinity(worker,partner)),()->worker=partner);
                                break;
                            }
                        }
                    }
                    if(!t.external)icon(15,worker.minor()?Items.OAK_SAPLING:Items.CLOCK,Lineage.stage(worker,realm.hour/24),null);
                    var others=new ArrayList<>(people);others.remove(worker);
                    others.sort(Comparator.comparingInt((Resident v)->Society.kin(worker,v)?200:Society.affinity(worker,v)).reversed());
                    for(int i=0;i<Math.min(18,others.size());i++){
                        var person=others.get(i);
                        int n=Society.affinity(worker,person);
                        boolean kin=Society.kin(worker,person);
                        icon(27+i,kin?Items.OAK_SAPLING:n<0?Items.FLINT:Items.POPPY,
                             person.name+" · "+(kin?Society.familyRole(worker,person)+" · ":"")+Society.relation(n)+" ("+n+")",()->worker=person);
                    }
                }
                case WORK -> {
                    link(46,Page.PEOPLE,Items.PLAYER_HEAD);
                    var t=MarketCommands.local(player,realm);
                    var roster=t.residents.stream().filter(v->Profession.of(t,v)!=null).toList();
                    int start=pageStart(roster.size(),9);
                    int local=Routine.clock(realm.hour,player.serverLevel().getDayTime());
                    icon(48,Items.CLOCK,t.name+" · "+local%24+":00 · мастеров "+roster.size(),null);
                    icon(47,Items.BARREL,t.inn==null?"Трактир не найден":"Трактир · "+address(t.inn)+" · ужин 18–21",null);
                    icon(50,Items.CHEST,t.warehouseY==Integer.MIN_VALUE?"Склад рынка":"Склад · "+t.warehouseX+" "+t.warehouseY+" "+t.warehouseZ,null);
                    for(int i=start;i<Math.min(start+9,roster.size());i++)
                        showJob(t,roster.get(i),local,i-start);
                }
                case WEST -> WestMarkets.draw(this,player,MarketCommands.local(player,realm),realm);
                case RIVER -> RiverPorts.draw(this,player,MarketCommands.local(player,realm),realm);
                case NORTH -> NorthMarkets.draw(this,MarketCommands.local(player,realm),realm);
                case DEPTHS -> DeepHalls.draw(this,player,realm);
                case GARRISON -> Hornburg.draw(this,player,MarketCommands.local(player,realm),realm);
                case HEARTHS -> Edoras.draw(this,player,MarketCommands.local(player,realm));
                case COURTS -> {
                    var t=MarketCommands.local(player,realm);
                    var plan=CityCourts.of(t.id);
                    require(plan!=null,"Доберитесь до Минас Тирита или Эдораса.");
                    plan.draw(this,t);
                }
                case CITY_ARCHIVE,CITY_COUNCIL,CITY_REGISTRY,CITY_SCHOOL,CITY_SUPPLY ->
                    Citadel.draw(this,realm.towns.get(MinasBakery.CITY),realm.hour/24);
                case DISTRICTS -> MinasDistricts.draw(this,player,MarketCommands.local(player,realm),realm.hour);
                case ADDRESSES -> {
                    var t=Residences.local(player,realm);
                    var homes=new ArrayList<>(Residences.houses(t.id));
                    homes.replaceAll(h->Residences.current(t,h));
                    for(var bed:t.villageBeds){
                        var p=Workplaces.pos(bed);
                        homes.add(new Residences.House(t.id,p,p,List.of(p)));
                    }
                    int pending=(int)homes.stream().filter(h->Residences.issue(h)!=null).count();
                    if(reviewOnly)homes.removeIf(h->Residences.issue(h)==null);
                    icon(7,reviewOnly?Items.BOOK:Items.GRAY_BED,
                        reviewOnly?"Показать все адреса":"Нужна проверка · "+pending,()->{reviewOnly=!reviewOnly;offset=0;});
                    var visitor=player.blockPosition();
                    homes.sort(Comparator.comparingDouble(h->h.anchor().distSqr(visitor)));
                    int start=pageStart(homes.size(),36);
                    icon(4,Items.WRITABLE_BOOK,t.name+" · адресов "+homes.size()+" · от ближайшего",null);
                    if(homes.isEmpty())icon(22,Items.PAPER,reviewOnly?"В этом списке нет спорных адресов":"Нет отдельных адресов · проверьте кварталы и мастерские",null);
                    var occupants=new HashMap<net.minecraft.core.BlockPos,String>();
                    for(var resident:t.residents)if(resident.lodging!=null&&resident.lodging.bed())
                        occupants.put(Workplaces.pos(resident.lodging.rest()),resident.name);
                    for(int i=start;i<Math.min(start+36,homes.size());i++){
                        var h=homes.get(i);
                        var names=h.beds().stream().map(occupants::get).filter(Objects::nonNull).toList();
                        String issue=Residences.issue(h);
                        String title=issue!=null?issue:h.beds().isEmpty()?"Помещение":"Дом · мест "+h.beds().size();
                        String where=h.entrance().toShortString();
                        icon(9+i-start,issue!=null?Items.GRAY_BED:h.beds().isEmpty()?Items.OAK_DOOR:names.isEmpty()?Items.WHITE_BED:Items.RED_BED,
                            title+" · "+where+(names.isEmpty()?"":" · "+String.join(", ",names)),null);
                    }
                    link(47,Page.WORK,Items.SMITHING_TABLE);
                    link(50,Page.PEOPLE,Items.PLAYER_HEAD);
                }
                case COUNCIL -> {
                    if(net.neoforged.fml.ModList.get().isLoaded("millenaire"))link(14,Page.ADDRESSES,Items.OAK_SIGN);
                    link(33,Page.WORK,Items.SMITHING_TABLE);
                    var t=MarketCommands.local(player,realm);
                    icon(4,Items.WHITE_BANNER,t.name+" · гарнизон "+t.guards,null);
                    if(WestRoad.town(t.id))link(13,Page.WEST,Items.BARREL);
                    if(RiverTrade.port(t.id))link(13,Page.RIVER,Items.OAK_BOAT);
                    if(NorthTrade.city(t.id))link(13,Page.NORTH,Items.CHEST_MINECART);
                    if(Delving.CITY.equals(t.id))link(13,Page.DEPTHS,Items.MINECART);
                    if(t.id.equals(FortSupply.CITY)&&net.neoforged.fml.ModList.get().isLoaded("millenaire"))link(13,Page.GARRISON,Items.SHIELD);
                    if(t.id.equals(Edoras.CITY)&&net.neoforged.fml.ModList.get().isLoaded("millenaire"))link(13,Page.HEARTHS,Items.FURNACE);
                    if(t.id.equals(MinasBakery.CITY)){
                        icon(3,Items.OAK_SIGN,"Главные ворота · приём груза · 78320, 68, 66240",null);
                        if(t.linked)link(13,Page.DISTRICTS,Items.MAP);
                    }

                    for(Good good:Good.values())if(!good.west()&&RiverTrade.market(t,good))
                        icon(18+good.ordinal(),Marches.item(good.item),good.label+" · на складе "+t.get(good),null);
                    if(t.lastDelivery!=null) {
                        Delivery receipt=t.lastDelivery;
                        icon(30,Items.WRITTEN_BOOK,"Рейс №"+receipt.tripId()+" из "+realm.towns.get(receipt.from()).name+
                                " · "+receipt.good().label+" ×"+receipt.quantity()+" · при разгрузке "+
                                receipt.stockBefore()+" → "+receipt.stockAfter(),null);
                    }
                    if(t.linked && t.fixedCity)
                        icon(5,Items.BOOK,"Постоянный город · жителей в реестре: "+t.residents.size()+" · застройка сохранена",null);
                    if(t.grows()) {
                        icon(5,Items.OAK_DOOR,"Жителей "+t.residents.size()+" · свободных мест "+(t.housing-t.residents.size()),null);
                        VillageProject project=t.villageProject;
                        if(project!=null) {
                            String purpose=switch(project.use) {
                                case HOUSE -> "Дом для новых жителей";
                                case MILL -> "Мельница для зерна";
                                case GRANARY -> "Амбар для излишков";
                            };
                            icon(6,Items.CRAFTING_TABLE,purpose+" · смен "+project.worked+"/3",null);
                            icon(7,Items.OAK_LOG,"На склад "+t.name+" ещё: брёвна ×"+Math.max(0,12-project.wood-t.get(Good.WOOD))+
                                    ", камень ×"+Math.max(0,8-project.stone-t.get(Good.STONE))+
                                    ", хлеб ×"+Math.max(0,4-project.bread-t.get(Good.BREAD)),null);
                        }
                    }
                    if(t.lastBatch!=null) {
                        Batch batch=t.lastBatch;
                        icon(31,Items.FURNACE,"Пекарня · час "+batch.hour()+" · с городского склада "+batch.drawn()+
                                " зерна · в печь "+batch.consumed()+" · на рынок "+batch.loaves()+" хлеба",null);
                    }
                    int incoming=0;
                    for(Trip trip:realm.trips) {
                        if(trip.to.equals(t.id) && (trip.kind==Passage.ROAD || trip.kind==Passage.RIVER)) incoming++;
                    }
                    icon(32,Items.CHEST_MINECART,"Поставок в пути: "+incoming,()->navigate(Page.TRIPS));
                    icon(14,Items.BREAD,"Передать четыре хлеба",()->command("aid"));
                }
                case TALK -> {
                    icon(4,Items.NAME_TAG,speaker,null);
                    if(talkingTo>=0)icon(48,Items.PAPER,Integer.toString(talkingTo),null);
                    if(guide!=null){
                        boolean into=guide.getTags().stream().anyMatch(tag->tag.startsWith("mar_guide_in_"));
                        icon(20,Items.PAPER,speech,null);
                        if(!into&&net.neoforged.fml.ModList.get().isLoaded("millenaire"))
                            icon(22,Items.MINECART,"В центральные залы Кхазад-дума",()->DeepHalls.enter(player,guide));
                        icon(24,Items.LANTERN,into?"Пройти к подземному рынку":"Вернуться к выходу на поверхность",()->Moria.travel(player,guide));
                        break;
                    }
                    if(worker!=null&&worker.trait!=null){
                        if(worker.minor())icon(10,Items.OAK_SAPLING,Lineage.stage(worker,realm.hour/24),null);
                        else if(Profession.of(speakerTown,worker)!=null)showJob(speakerTown,worker,Routine.clock(realm.hour,player.serverLevel().getDayTime()),1);
                        if(worker.trait!=null){
                            icon(12,Items.PLAYER_HEAD,worker.surname+" · "+worker.trait.title,null);
                            icon(14,Items.PAPER,worker.trait.line,null);
                            icon(33,Items.BOOK,"Семья и знакомые",()->{
                                var who=worker;navigate(Page.PEOPLE);
                                if(player.containerMenu instanceof TownWindow next){next.worker=who;next.draw();next.sendAllDataToRemote();}
                            });
                        }
                        link(34,Page.WORK,Items.SMITHING_TABLE);
                    }
                    icon(25,Items.BOOK,"Слухи и поручения",()->BookMenu.open(player));
                    icon(24,Items.MAP,"Расспросить о дороге · D20",()->FateMenu.rumor(player));
                    icon(22,Items.PAPER,speech,()->speech=lines.get(player.getRandom().nextInt(lines.size())));
                }
                case DISCOVERY -> {
                    var known=new ArrayList<>(citizen.discovered);
                    int start=pageStart(known.size(),36);
                    for(int i=start;i<Math.min(start+36,known.size());i++) {
                        var s=SettlementAtlas.index().byId().get(known.get(i));
                        if(s!=null) icon(i-start,Items.FILLED_MAP,s.name()+" · X "+s.x()+" Z "+s.z(),null);
                    }
                }
            }
        } catch(IllegalArgumentException e) {feedback=e.getMessage();}
        if(page!=Page.HOME && page!=Page.ORIGIN)link(49,Page.HOME,Items.BOOK);
        if(!feedback.isEmpty())icon(53,Items.PAPER,feedback,null);
    }
    void transact(Realm realm,Good good,boolean buy) {
        var d=Marches.ledger(player.server);
        MarketCommands.trade(player,realm,MarketCommands.local(player,realm),realm.citizen(player.getStringUUID()),good,1,buy);
        d.setDirty(); feedback=(buy?"Куплено: ":"Продано: ")+good.label;
    }
    private String address(Place p){return p.x()+" "+p.y()+" "+p.z();}
    private void showJob(Town town,Resident person,int hour,int col){
        var job=Profession.of(town,person);
        Item symbol=switch(job){
            case BREWER -> Items.BREWING_STAND;
            case GROWER -> Items.COMPOSTER;
            case FARMER -> Items.WHEAT;
            case MINER -> Items.RAW_IRON;
            case BUILDER -> Items.OAK_PLANKS;
            case MASON -> Items.STONECUTTER;
            case SMITH,TOOLMAKER -> Items.ANVIL;
            case CARPENTER -> Items.CRAFTING_TABLE;
            case MILLHAND -> Items.WHEAT_SEEDS;
            case OVENKEEPER -> Items.FURNACE;
            case SADDLER -> Items.LEATHER;
            case MILLER -> Items.GRINDSTONE;
            case COOK -> Items.CAMPFIRE;
            case BAKER -> Items.BREAD;
            case INNKEEPER -> Items.BARREL;
        };
        icon(col,symbol,person.name+" · "+job.title,null);
        var home=person.lodging;
        icon(col+36,home==null?Items.OAK_DOOR:home.bed()?Items.RED_BED:Items.WHITE_CARPET,
                home==null?"Ищет ночлег":(home.bed()?"Кровать":"Ночлег")+" · "+address(home.rest())+" · сон 22–6",null);
        if(!person.employer.isEmpty()){
            icon(col+9,Items.EMERALD,job.status(town,person,hour),null);
            return;
        }
        var site=person.workplace;
        String where=site==null?"": " · "+site.x()+" "+site.y()+" "+site.z();
        if(job==Profession.BAKER)where=" · "+MinasBakery.STATION.toShortString();
        String kind=site!=null&&person.fixture==null?" · площадка":"";
        icon(col+9,Items.COMPASS,job.station+kind+where,null);
        icon(col+18,Items.CLOCK,job.time()+" · "+job.status(town,person,hour),null);
        if(NorthTrade.city(town.id)){
            icon(col+27,Items.PAPER,NorthMarkets.task(town,job),null);
            return;
        }
        if(Delving.CITY.equals(town.id)){
            String recipe=switch(job){
                case MINER -> "2 руды за смену · инструмент на день";
                case SMITH -> "2 руды и бревно → 1 инструмент";
                case MASON -> "2 камня в полдень";
                default -> "2 муки → 3 хлеба";
            };
            icon(col+27,Items.PAPER,recipe,null);
            return;
        }
        icon(col+27,Items.PAPER,(job==Profession.BAKER?"Выпечка":"Заказ на день")+" · "+job.recipe(),null);
    }
    private boolean reviewOnly;
    int pageStart(int size,int step) {
        offset=Math.min(offset,Math.max(0,(size-1)/step*step));
        if(offset>0)icon(45,Items.ARROW,"Назад",()->offset-=step);
        if(offset+step<size)icon(51,Items.ARROW,"Далее",()->offset+=step);
        return offset;
    }
}
