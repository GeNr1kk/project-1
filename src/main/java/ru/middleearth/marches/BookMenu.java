package ru.middleearth.marches;

import java.util.*;
import static net.minecraft.world.effect.MobEffects.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.RedBook.*;
import static ru.middleearth.marches.Wards.time;

/** Server owns the pages, the addresses, and all item and currency transactions. */
final class BookMenu extends ChestMenu {
    private final ServerPlayer p;
    private final Realm r;
    private final Citizen c;
    private final RedBook book;
    private final Pages pages;
    private final String id;
    private final SimpleContainer data;
    private final Runnable[] actions=new Runnable[23];
    private int tab,index;
    private String message="";
    private int choice=-1;
    private WaysideInn.Site inn;
    static void inn(ServerPlayer p,WaysideInn.Site inn){
        open(p);
        if(p.containerMenu instanceof BookMenu menu){
            menu.inn=inn;menu.tab=0;menu.index=0;menu.draw();menu.sendAllDataToRemote();
        }
    }
    private List<WaysideInn.Site> rooms(){
        return r.inns.values().stream().filter(i->i.host.equals(inn.host))
            .sorted(Comparator.<WaysideInn.Site>comparingInt(i->BlockPos.of(r.justice.rooms.get(i.room).door).getY())
                .thenComparingInt(i->-BlockPos.of(r.justice.rooms.get(i.room).door).getX())).toList();
    }
    private void lodging(WaysideInn.Site inn,int number,int count){
        var a=r.justice.rooms.get(inn.room);
        long now=time(p);
        long end=a.rent.values().stream().mapToLong(Long::longValue).max().orElse(0);
        boolean mine=a.rent.getOrDefault(id,0L)>now;
        String state=end<=now?"Свободно":mine?"Моя комната":"Занято";
        entry(count==1?inn.name:"Комната "+number,state,()->{
            String where=count==1?"За дальней дверью":(number<=3?"Второй этаж":"Верхняя галерея")+
                switch(number%3){case 1->" слева";case 2->" по центру";default->" справа";};
            page(inn.keeper+"   ·   хозяин трактира",where+". В комнате есть кровать и личный сундук.",
                state+(end>now?"   ·   "+clock(end-now):""),"Доска поручений   ·   "+net.minecraft.core.BlockPos.of(inn.board).toShortString(),
                a.price()+" серебра   ·   20 минут   ·   возрождение","После выезда заберите вещи у хозяина");
            if(end<=now)action(18,"Снять номер",()->{WaysideInn.book(inn,p,r,c);message="Комната оплачена";});
            action(19,"Слухи",()->index=count);
            if(!mine&&c.guest.parcels.containsKey(inn.room))
                action(20,"Мои вещи",()->{WaysideInn.near(inn,p,r);WaysideInn.luggage(p,c,a,true);});
        });
    }
    private Town local;
    private record Entry(String title,String label,Runnable render){}
    private final List<Entry> entries=new ArrayList<>();

    static void open(ServerPlayer p){
        if(p.isSpectator()||!p.isAlive())return;
        p.openMenu(new SimpleMenuProvider((id,inv,who)->new BookMenu(id,p,new SimpleContainer(54)),
            Component.translatableWithFallback("marches.red_book","Алая книга")));
    }
    static void invite(ServerPlayer p,String name){
        var other=p.server.getPlayerList().getPlayerByName(name);
        require(other!=null&&other!=p,"Укажите имя другого игрока в мире.");
        var ledger=Marches.ledger(p.server);
        var r=ledger.realm;
        r.book.expire(r,time(p));
        var c=r.citizen(p.getStringUUID());
        r.book.invite(c,p.getStringUUID(),r.citizen(other.getStringUUID()));
        ledger.setDirty();
        MarketCommands.link(other,p.getScoreboardName()+" зовёт искать обоз · "+r.towns.get(r.book.of(c).town).name,"/marches book");
        MarketCommands.say(p,"Приглашение отправлено.");
    }
    static void event(ServerPlayer p,Task task){
        if(p.isCreative()||p.isSpectator())return;
        var d=Marches.ledger(p.server);
        var c=d.realm.citizen(p.getStringUUID());
        if(c.pages.event(c,task)){
            d.setDirty();
            p.sendSystemMessage(Component.literal(task.title+"   ·   "+c.pages.tasks.get(task)+" / "+task.goal));
        }
    }
    static void track(ServerPlayer p,Realm r,Citizen c,long now){
        if(p.containerMenu!=p.inventoryMenu||c.law.seconds>0||!MarketCommands.here(p,r))return;
        var j=r.book.of(c);
        String text;
        if(c.pages.pin.startsWith("legend/")&&c.pages.pin.length()==8){
            int n=c.pages.pin.charAt(7)-'0';
            if(n<0||n>=10)return;
            int step=c.legends.step(Bell.SITES.get(n).id());
            if(step>=3)return;
            var point=trace(n,step);
            text=Legends.TALES.get(n).title()+" · "+point.toShortString()+" · "+(int)Math.sqrt(p.blockPosition().distSqr(point))+" м";
        }else if(c.pages.pin.equals("story")&&j!=null&&j.active()){
            Site site=j.target();
            if(site==null)text="Обоз · Вернитесь на рынок · "+address(r.towns.get(j.town));
            else{
                boolean near=site.near(p.getX(),p.getY(),p.getZ());
                text=(near?"Откройте книгу [O]":"След обоза")+" · "+site.address();
                if(p.serverLevel().hasChunkAt(new BlockPos(site.x(),site.y(),site.z())))
                    p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,site.x()+.5,site.y()+1,site.z()+.5,12,.28,.6,.28,.015);
            }
            text+="   ·   "+clock(j.deadline-now);
        }else if(c.pages.pin.equals("order")&&c.pages.order!=null){
            Order o=c.pages.order;text=address(r.towns.get(o.town()))+" · "+supplyLine(p,o.good(),o.count());
        }else if(c.pages.pin.equals("bread")&&!c.firstPaid&&!c.firstTown.isEmpty())
            text=address(r.towns.get(c.firstTown))+" · "+supplyLine(p,Good.GRAIN,3);
        else return;
        p.displayClientMessage(Component.literal(text),true);
    }
    private static String clock(long ticks){
        long s=Math.max(0,(ticks+19)/20);
        return s/60+" мин "+s%60+" с";
    }
    private static String address(Town t){return t==null?"Любой рынок":t.name+"   ·   X "+t.x+"   Z "+t.z;}
    private static String supplyLine(ServerPlayer p,Good g,int need){
        var item=Marches.item(g.item);
        return switch(g){
            case GRAIN -> "Пшеница";case WOOD -> "Дубовое бревно";case STONE -> "Булыжник";
            case ORE -> "Необработанное железо";case TOOLS -> "Железный слиток";case WOOL -> "Белая шерсть";
            default -> g.label;
        }+"   "+MarketCommands.count(p,item)+" / "+need;
    }
    private BookMenu(int containerId,ServerPlayer owner,SimpleContainer data){
        super(MenuType.GENERIC_9x6,containerId,owner.getInventory(),data,6);
        p=owner;this.data=data;id=p.getStringUUID();r=Marches.ledger(p.server).realm;
        c=r.citizen(id);pages=c.pages;book=r.book;
        if(pages.pin.equals("bread")&&!c.firstPaid)index=1;
        if(pages.pin.equals("order")&&pages.order!=null)tab=1;
        draw();
    }
    private void field(int i,String s){
        if(s.isEmpty())return;
        var stack=new ItemStack(Items.PAPER);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal(s));
        data.setItem(i,stack);
    }
    private void action(int i,String s,Runnable run){field(i,s);actions[i]=run;}
    private void entry(String name,String status,Runnable draw){entries.add(new Entry(name,status,draw));}
    private void page(String type,String story,String step,String goal,String pay,String hint){
        field(26,type);field(27,story);field(28,step);field(29,goal);field(30,pay);field(31,hint);
    }
    private void pin(String key){
        action(20,pages.pin.equals(key)?"Снять метку":"Отслеживать",()->pages.pin=pages.pin.equals(key)?"":key);
    }
    private Town nearby(){
        return local!=null?local:MarketCommands.here(p,r)?r.nearest(p.getBlockX(),p.getBlockZ()):null;
    }
    private Town market(){return MarketCommands.local(p,r);}
    private Town at(Town t){
        require(market()==t,"Вернитесь на рынок · "+address(t));return t;
    }
    private void reward(int xp){
        HeroProgress.reward(p,Chronicle.Source.ERRAND,xp);
        message="Награда получена   ·   "+c.coins+" серебра в кошельке";
    }
    private String xp(int base){return c.hero.level==Hero.CAP?"предел уровня":c.errandXp(base)+" опыта";}
    private void take(Good g,int n){MarketCommands.remove(p,Marches.item(g.item),n);}
    private void draw(){
        if(book.expire(r,time(p)))Marches.ledger(p.server).setDirty();
        data.clearContent();entries.clear();Arrays.fill(actions,null);
        try{local=market();}catch(IllegalArgumentException ex){local=null;}
        String[] names={"Истории","Заказы","Община","Летопись"};
        for(int i=0;i<4;i++){
            int n=i;action(i,names[i],()->{tab=n;index=0;banking=false;recipient=null;service=0;draft=null;});
        }
        switch(tab){
            case 0 -> stories();
            case 1 -> {if(service==1)postOffice();else if(service==2)coaches();else if(service==3)council();else if(service==4)rings();else if(service==5)lair();else if(service==6)bestiary();else if(service==7)moon();else if(service==8)legends();else if(service==9)councilMagic();else if(service>=10)sanctum(service-10);else if(banking)accounts();else board();}
            case 2 -> projects();
            case 3 -> archive();
        }
        index=Math.clamp(index,0,entries.size()-1);
        int start=index/7*7;
        for(int i=start;i<Math.min(start+7,entries.size());i++){
            int n=i;
            action(4+i-start,entries.get(i).title,()->index=n);
            field(11+i-start,entries.get(i).label);
        }
        if(start>0)action(21,"Назад",()->index=start-7);
        if(start+7<entries.size())action(22,"Далее",()->index=start+7);
        field(23,""+tab);field(24,""+index%7);field(25,entries.get(index).title);
        field(32,(local==null?"В пути":local.name)+"   ·   "+c.coins+" серебра");
        field(33,(start/7+1)+"  /  "+((entries.size()+6)/7));
        entries.get(index).render.run();
        if(service==4&&tab==1)field(36,""+((index+1)*10000+c.rings.corruption*10+(index<3?c.rings.page(Rings.Legend.values()[index]).scraps:3)));
        field(34,message);
    }
    private void stories(){
        if(inn!=null){
            var list=rooms();
            for(int n=0;n<list.size();n++)lodging(list.get(n),n+1,list.size());
        }
        var j=book.of(c);
        String status=j==null?"Слух":switch(j.stage){
            case FAILED -> "Срок истёк";case CLOSED -> j.paid.contains(id)?"Получено":j.helped.contains(id)?"Награда":"Завершено";
            default -> "Глава "+(1+j.stage.ordinal())+" из 4";};
        entry("Пропавший обоз",status,()->story(j));
        entry("Хлеб для путников",c.firstPaid?"Завершено":c.firstTown.isEmpty()?"Поручение":"Доставка",this::bread);
        entry("Старое обещание",c.history.fulfilled?"Исполнено":"Прошлое",this::promise);
        entry("Кольца власти",c.rings.complete()+" / 3",()->{
            page("Древности","В пыли дорог остались три разорванные карты. Каждая хранит имена, которые кто-то хотел забыть.","Начало поисков","Бри · Синие горы · Переправа","/marches rings","Выберите рукопись");
            action(18,"Открыть",()->{service=4;tab=1;index=0;});
        });
        entry("Последний звон",c.bell.paid?"Завершено":"Логово",()->{
            page("Первое логово","У Амон Сул до сих пор слышен звон из-под земли. Найдите пропавший список дозорных.","Северные земли","Амон Сул","/marches lair","Следуйте за звуком");
            action(18,"К следам",()->{service=5;tab=1;index=0;});
        });
        for(Task task:Task.values()){
            int n=pages.tasks.getOrDefault(task,-1);
            entry(task.title,pages.paid.contains(task)?"Завершено":n<0?"Личное":n+" / "+task.goal,()->{
                boolean done=pages.paid.contains(task);
                page("Личное поручение",task.details,done?"Запись закрыта":n<0?"Запись на полях":"Выполнено   "+n+" из "+task.goal,
                    done?"Вы сдержали слово.":n<0?"Возьмите поручение на любом рынке.":n<task.goal?"Учитываются события после принятия.":"Получите награду на любом рынке.",
                    task.pay+" серебра   ·   "+xp(task.xp),"Без ограничения времени");
                if(n<0)action(18,"Принять",()->{market();pages.start(c,task);});
                if(!done&&n==task.goal)action(18,"Получить",()->{market();pages.collect(c,task);reward(task.xp);});
            });
        }
        entry("Белый Совет","Шесть школ",()->{
            page("Книга искусств","Средоточие возвращается по 2 в секунду. Неудачный бросок расходует силу. Без подходящей цели расхода нет. Предмет школы держите в левой руке.",
                "Средоточие "+c.reserve.available(p.server.overworld().getGameTime())+" / 100","Порча "+c.rings.corruption+" / 100","Гибрид берёт лучший результат","Бонусы пересчитываются при смене вещей");
            action(18,"Школы",()->{tab=1;service=9;index=0;});
            action(19,"Древо",()->LoreMenu.open(p));
        });
        entry("Десять легенд",c.legends.kept.size()+" / 10",()->{
            page("Следы экспедиций","В каждом месте отыщите три улики. Если хранитель уже пал, завершите историю по записям первого отряда.",
                "Летопись "+c.legends.kept.size()+" / 10","Архив +"+c.legends.bonus(Legends.Keeping.ARCHIVE)+" · Купцы +"+c.legends.bonus(Legends.Keeping.ROAD),"Опыт за поручения и торговлю","Выбор хранителя записи окончателен");
            action(18,"Читать",()->{tab=1;service=8;index=0;});
        });
    }
    private void bread(){
        var t=c.firstTown.isEmpty()?nearby():r.towns.get(c.firstTown);
        page("Личное поручение","«Мельница встанет к закату. Принеси три снопа пшеницы, и мы успеем испечь хлеб к приходу путников».",
            c.firstPaid?"Зерно доставлено":c.firstTown.isEmpty()?"Найдите пекаря на рынке":supplyLine(p,Good.GRAIN,3),
            address(t),FirstSteps.SILVER+" серебра   ·   "+xp(FirstSteps.XP),c.firstPaid?"Выплата уже записана":"Обычная пшеница без меток");
        if(c.firstPaid)return;
        if(c.firstTown.isEmpty())action(18,"Взять заказ",()->{FirstSteps.accept(c,market());pages.pin="bread";});
        else{
            action(18,"Сдать зерно",()->{
                FirstSteps.deliver(c,market(),()->take(Good.GRAIN,FirstSteps.WHEAT));
                if(pages.pin.equals("bread"))pages.pin="";
                reward(FirstSteps.XP);
            });
            pin("bread");
        }
    }
    private void promise(){
        var h=c.history;
        if(h.past==null){
            page("История героя","За каждым путником тянется своя история. Вспомните, кто открыл вам дверь в трудную зиму.",
                "Выберите предысторию","У каждого прошлого своё обещание.","Очко навыков   ·   "+xp(60),"Выбор прошлого сохраняется");
            action(18,"Книга героя",()->HistoryMenu.open(p));return;
        }
        var past=h.past;
        page(past.label,past.story,past.promise,h.fulfilled?"Долг возвращён.":supplyLine(p,past.due,past.need),
            "Очко навыков   ·   "+xp(60),"Сдать на любом рынке");
        if(!h.fulfilled)action(18,"Исполнить",()->{h.fulfill(c,market(),()->take(past.due,past.need));reward(60);});
    }
    private void story(Journey j){
        if(j==null||j.stage==Stage.FAILED){
            boolean lost=j!=null;
            var invite=book.journeys.get(pages.invite);
            boolean invited=invite!=null&&invite.stage==Stage.TRAIL;
            page(lost?"Запись о неудаче":"Слух у дороги",lost?
                "Срок истёк. Колея затянулась грязью, обоз ушёл. Доверие снизилось. На рынке уже собирают новую партию.":
                "«На рассвете из города вышли три телеги. К ночи вернулись две. У третьей на борту белела ветка ясеня. Найдёшь её?»",
                invited?"Вас зовёт "+invite.members.get(invite.leader):"Начните поиски на рынке",
                address(invited?r.towns.get(invite.town):nearby()),
                "55–110 серебра   ·   опыт и доверие","20 минут на поиски   ·   одному или с отрядом");
            action(18,lost?"Повторить":"Начать поиск",()->{
                var town=market();
                Site[] sites=BookTrail.find(p);
                book.begin(r,id,p.getScoreboardName(),town,time(p),sites[0],sites[1]);
            });
            if(invited)action(19,"В отряд",()->book.join(r,id,p.getScoreboardName(),market(),invite.id,time(p)));
            return;
        }
        var t=r.towns.get(j.town);
        String info="Отряд   "+j.members.size()+"   ·   вклад   "+j.helped.size();
        String pay=j.silver()+" серебра   ·   "+xp(j.xp());
        var stage=j.stage;
        switch(stage){
            case TRAIL -> page("I    Следы на дороге","Конюх вспомнил скрип колеса у самой развилки. Ищи бледные искры над дорогой. Подойди и осмотри колею.",
                "Найдите след телеги",j.trail.address(),"Два исхода   ·   "+info,"Пригласить до осмотра   /marches book invite Имя");
            case WRECK -> page("II    У сломанной оси","«Ось треснула. Я перевязал её ремнём. Только не тронь печать!» Возница то и дело косится на сиденье.",
                "Догоните возницу",j.wreck.address(),"Расписка принесёт ещё 15 серебра",insight(c)?"Замечена потайная щель":"Расписка · Мудрость 12 или титул «Землепроходец»");
            case CHOICE -> page("III    Печать и хлеб",(j.secret?"Расписка найдена. ":"")+"Из-за телеги выходят голодные семьи. «Если сорвёшь печать, купец заплатит меньше. Дай мне слово, кому везти хлеб?»",
                "Выбор всего отряда необратим","Купцу — 16 хлебов на склад. Семьям — новый страж.",
                "Купцу   "+(95+(j.secret?15:0))+"   ·   Семьям   "+(55+(j.secret?15:0))+" серебра","Помощь семьям даст больше опыта и доверия");
            case RETURN -> {
                page("IV    Возвращение",j.mercy?"Впервые за много дней дети засыпают сытыми. Возница готов служить в дозоре. Передайте старосте его имя.":
                    "Белая ветка снова видна над телегой. Проверьте печать в последний раз и сдайте груз купцу на рынке.",
                    j.ending(),address(t),pay,info);
                action(18,"Доложить",()->book.conclude(r,j,id,at(t),time(p)));
            }
            case CLOSED -> {
                boolean earned=j.helped.contains(id),paid=j.paid.contains(id);
                page("Эпилог",j.mercy?"Город принял семьи. Возница каждую ночь зажигает фонарь у ворот. Дозор вырос на одного стража.":
                    "Купец сдержал слово. Пекарям хватит муки до весны. На городской склад привезли шестнадцать хлебов.",
                    j.ending(),address(t),earned?pay:"Личного вклада нет",paid?"Выплата записана":info);
                if(earned&&!paid)action(18,"Получить",()->{book.claim(c,id,at(t));reward(j.xp());});
                return;
            }
            default -> throw new IllegalStateException();
        }
        field(35,clock(j.deadline-time(p)));
        if(stage==Stage.CHOICE){
            if(choice<0){
                action(18,"Купцу",()->choice=0);
                action(19,"Семьям",()->choice=1);
            }else{
                message=choice==1?"Подтвердить помощь семьям?":"Подтвердить возврат купцу?";
                action(18,"Назад",()->choice=-1);
                action(20,"Подтвердить",()->{boolean mercy=choice==1;choice=-1;inspect(j,stage,mercy);});
            }
            return;
        }
        if(j.target()!=null){
            action(18,stage==Stage.TRAIL?"Осмотреть":"Выслушать",()->inspect(j,stage,false));
            if(stage==Stage.WRECK)action(19,"Расписка",()->inspect(j,stage,true));
            if(stage==Stage.TRAIL&&j.members.size()>1&&!j.helped.contains(id))
                action(19,"Помочь",()->{
                    require(MarketCommands.here(p,r),"Вернитесь в Средиземье.");
                    book.assist(r,j,id,time(p),p.getX(),p.getY(),p.getZ());
                });
        }
        pin("story");
    }
    private void inspect(Journey j,Stage stage,boolean special){
        require(MarketCommands.here(p,r),"Вернитесь в Средиземье.");
        book.inspect(r,j,id,stage,time(p),p.getX(),p.getY(),p.getZ(),special);
    }
    private boolean quitting;
    static void guild(ServerPlayer p){
        open(p);
        if(p.containerMenu instanceof BookMenu m){
            m.tab=1;m.index=0;m.draw();m.sendAllDataToRemote();
        }
    }
    private void guildPage(){
        var guild=c.guild;
        if(!guild.member){
            boolean trial=!guild.trial.isEmpty();
            var t=trial?r.towns.get(guild.trial):local;
            page("Торговый дом","«За долгую зиму наши книги растрепались. Принеси четыре кожи для переплётов. Тогда и твоё имя впишем в реестр».",
                trial?supplyLine(p,Good.LEATHER,4):"Вступительное поручение",address(t),
                "Членство   ·   скидки на рынке","Ранг зависит от поставок и репутации");
            if(trial){
                action(18,"Вступить",()->guild.enter(c,at(t),()->take(Good.LEATHER,4)));
                action(19,"Отказаться",()->guild.trial="");
            }else action(18,"Взять заказ",()->guild.apply(c,market()));
            return;
        }
        page("Гильдия торговцев","Обычная поставка даёт одно очко репутации, зерновая — два. Для ранга купца нужны три очка, для старшины — шесть.",
            guild.title()+"   ·   репутация "+guild.reputation,
            local==null?"Посетите рынок":"Доверие "+c.trust.getOrDefault(local.id,0)+"   ·   скидка до "+guild.discount(c,local)+" серебра",
            "Дефицит зерна   ·   до двух партий в день",
            quitting?"После выхода скидки исчезнут":"При отрицательном доверии льготы не действуют");
        if(quitting){
            action(18,"Остаться",()->quitting=false);
            action(19,"Покинуть",()->{guild.leave(c);quitting=false;});
        }else action(19,"Выйти",()->quitting=true);
    }
    private int service;
    private Post.Draft draft;

    static void post(ServerPlayer who,int service,Post.Draft draft){
        open(who);
        if(who.containerMenu instanceof BookMenu m){
            m.service=service;m.draft=draft;m.index=0;m.tab=1;
            m.draw();m.sendAllDataToRemote();
        }
    }
    private void postOffice(){
        var box=c.post;
        if(draft!=null){
            var pending=draft;
            entry(pending.kind().label,"К отправке",()->{
                page("Почтовая контора",pending.text(),"Кому   "+pending.address(),
                    "От кого   "+box.address,"Пересылка бесплатно","Проверьте адрес и содержимое");
                action(20,"Отправить",()->{
                    PostOffice.send(p,r,pending);draft=null;index=0;message="Принято на почте";
                });
                action(18,"Отмена",()->{draft=null;index=0;});
            });
            return;
        }
        entry("Почтовая сумка","Входящих "+box.inbox.size(),()->{
            page("Королевская почта","Получайте отправления у любого рынка. Для отправки используйте команду из нужного раздела. Можно отправить и себе.",
                "Ваш адрес   "+box.address,"Мест занято   "+box.inbox.size()+" / 32","Письма остаются в архиве","Адресат должен хотя бы раз войти в мир");
            action(18,"Извозчик",()->{service=2;index=0;});
        });
        for(var item:List.copyOf(box.inbox)){
            var body=item.body();
            entry("№"+item.number()+" · "+body.kind().label,item.name(),()->{
                page("Почтовая контора",body.text(),"Отправитель   "+item.name(),
                    "Принято   "+Exchange.stamp(item.hour()),"Квитанция №"+item.number(),
                    body.kind()==Post.Kind.PARCEL?"Освободите ячейку в инвентаре":"Вручение только адресату");
                action(18,"Получить",()->{
                    PostOffice.receive(p,r,item);index=0;message="Получено №"+item.number();
                });
            });
        }
        entry("Как отправить","Справка",()->page("Бланки","Начните команду с /marches mail и допишите вид отправления, имя героя и при необходимости текст или сумму.",
            "letter имя текст","parcel имя   ·   предмет в руке","silver имя сумма","Перед отправкой появится бланк"));
        for(String s:box.letters){
            int split=s.indexOf('\n');
            entry("Письмо",s.substring(0,split),()->page("Архив",s.substring(split+1),s.substring(0,split),"","","Хранятся последние 32 письма"));
        }
        for(String s:box.receipts)entry("Квитанция",s.split(" · ")[0],()->page("Книга квитанций",s,"","","","Хранятся последние 32 записи"));
    }
    static void guide(ServerPlayer p,Realm r,Citizen c){
        if(p.containerMenu!=p.inventoryMenu||!MarketCommands.here(p,r))return;
        var k=c.rings.tracking;
        var t=r.towns.get(k.town);
        if(t==null)return;
        int n=c.rings.page(k).stage(),x=k.x(t,n),z=k.z(t,n);
        int d=(int)Math.ceil(Math.hypot(p.getBlockX()-x,p.getBlockZ()-z));
        if(d<40){
            int y=k.y(n);
            p.serverLevel().sendParticles(p,ParticleTypes.END_ROD,true,x+.5,y+1,z+.5,16,.25,.8,.25,.01);
            if(n>=3&&d<22){
                for(int i=0;i<16;i++){
                    double angle=i*Math.PI/8;
                    p.serverLevel().sendParticles(p,ParticleTypes.ENCHANT,true,x+.5+Math.cos(angle),y+.1,z+.5+Math.sin(angle),1,0,.15,0,.04);
                }
            }
        }
        p.displayClientMessage(Component.literal(k.title+"   ·   X "+x+"   Y "+k.y(n)+"   Z "+z+"   ·   "+d+" м"+(d<=6?"   /marches rings":"")),true);
    }
    private void moon(){
        var m=r.moon;
        int n=m.stage;
        entry("Ночная пряха",m.fallen?"Тишина":n+" / 3",()->{
            var b=MoonRite.STONES[Math.min(n,2)];
            page("Лихолесье · поляна",m.fallen?"Роса на траве хранит узор её крыльев. Снимите оттиск у южной нити.":
                n==3?"Следите за лунной пылью. Уйдите с линии взмаха, покиньте шёлковый крест и найдите просвет в пыльце.":
                "Ночью под открытым небом вплетите по одной нити на западе, востоке и юге поляны. Третий знак призовёт Пряху.",
                m.fallen?"Паутина снята":n==3?"Пряха над поляной":"Нити   "+n+" / 3",
                "X "+b.getX()+"   Y "+b.getY()+"   Z "+b.getZ(),m.fallen?!r.eligible(7,id)?"Бестиарий → Следы":m.paid.contains(id)?"Получено":EncounterBalance.of(7).silver()+" серебра":"Подойдите на четыре блока","Один призыв на мир");
            if(n<3)action(18,"Вплести",()->MoonRite.offer(p,n,m));
            if(m.fallen&&r.eligible(7,id)&&!m.paid.contains(id))action(18,"Записать",()->{MoonRite.claim(p,r);reward(EncounterBalance.of(7).experience());});
            action(20,"Бестиарий",()->{service=6;index=7;});
        });
    }
    private void councilMagic(){
        for(int s=0;s<6;s++){
            int i=s;
            var school=Lore.SCHOOLS.get(i);
            var v=Spellcraft.profile(p,c,i);
            int mastery=Lore.mastery(c.lore,i);
            int score=v.total()+mastery;
            entry(school.title(),"D20 "+(score<0?"":"+")+score,()->{
                String tip=switch(i){
                    case 0->"Подсветите уже раненого хранителя, пока на нём нет метки.";
                    case 1->"Верните союзнику в бою с хранителем хотя бы 2 здоровья за одно исцеление.";
                    case 2->"Руны дают стойкость и помогают пройти через огонь.";
                    case 3->"Корни задерживают обычных врагов. Хранители могут продолжить погоню.";
                    case 4->"Ветер смягчает падение и помогает выйти из опасной области.";
                    default->"При порче 35 и 75 растут сила Ангмара и расход средоточия.";
                };
                page(school.subtitle(),tip+" Путь · "+Council.TALENTS[i]+". Левая рука · "+Council.FOCUS[i]+".",
                    "Основа "+v.base()+" · Мастерство "+mastery,"Черта "+v.past()+" · Путь "+v.path()+" · Предмет "+v.gear(),
                    "Порча "+v.taint()+" · Итого "+score,"Итог до рун конкретных чар");
                action(18,"Древо",()->LoreMenu.open(p));
                action(19,"Истории",()->{service=0;tab=0;index=0;});
            });
        }
    }
    private static BlockPos trace(int n,int step){
        if(n==0)return step<2?Keeper.surface(step):BellVault.altar(1);
        if(n==7)return MoonRite.STONES[step];
        return step==0?Sanctum.rite(n).gate():Sanctum.stone(n,step==1?0:2);
    }
    private boolean fallen(int n){
        return n==0?r.bell.state==Bell.State.SILENT:n==7?r.moon.fallen:Sanctum.progress(r,n).fallen;
    }
    private boolean paid(int n){
        return n==0?c.bell.paid:(n==7?r.moon.paid:Sanctum.progress(r,n).paid).contains(id);
    }
    private void keep(int n,String key,Legends.Keeping mode){
        c.legends.preserve(key,mode,fallen(n)&&(paid(n)||c.legends.readers.contains(key)));
        c.note(Legends.TALES.get(n).title()+" · "+(mode==Legends.Keeping.ARCHIVE?"Рукопись в архиве":"Копия у купцов"));
        message="В летописи "+c.legends.kept.size()+" из 10";
    }
    private void legends(){
        var j=c.legends;
        for(int i=0;i<10;i++){
            int n=i;
            var tale=Legends.TALES.get(n);
            String key=Bell.SITES.get(n).id();
            int step=j.step(key);
            var mode=j.kept.get(key);
            boolean ended=fallen(n);
            boolean participant=n==0?c.bell.witnessed:r.eligible(n,id);
            boolean settled=paid(n)||j.readers.contains(key);
            boolean late=ended&&!participant;
            boolean choose=step==3&&settled&&mode==null;
            entry(tale.title(),mode!=null?"В летописи":step<3?"След "+(step+1)+" / 3":ended?"Развязка":"Бой",()->{
                var point=trace(n,Math.min(step,2));
                String where=step<3?"XYZ "+point.toShortString():ended?participant?"Участник победы":"По следам отряда":"Откройте страницу ритуала";
                var balance=EncounterBalance.of(n);
                int silver=late?(n==0?25:Legends.silver(n)):balance.silver();
                int exp=late?(n==0?40:Legends.xp(n)):balance.experience();
                String pay=(settled?"Получено ":"")+silver+" серебра · "+exp+" опыта";
                String status=step<3?"Улика "+(step+1)+" из 3":!ended?"Хранитель жив":!settled?"Последняя печать":
                    mode==null?"Кому доверить запись?":mode==Legends.Keeping.ARCHIVE?"Архив · +1 опыта за поручение":"Купцы · +1 опыта за торговлю";
                page(Bell.LEGENDS.get(n).land()+" · "+(ended?"После битвы":"Поиск"),tale.text(step,ended),status,where,pay,
                    choose?"Навсегда +1 опыта за поручение или торговлю":step==3?"Летопись "+j.kept.size()+" / 10 · "+Bell.LEGENDS.get(n).name():
                    n!=7&&step>=(n==0?2:1)?"Вход через ритуал · до 4 блоков":"Подойдите на четыре блока");
                if(step<3){
                    action(18,"Осмотреть",()->{
                        Keeper.at(p,point);
                        if(n==0&&step<2&&c.bell.clues==step)r.bell.clue(c,step);
                        j.inspect(key,step);
                        c.note(tale.title()+" · улика "+(step+1)+" из 3");
                        if(step==2&&pages.pin.equals("legend/"+n))pages.pin="";
                    });
                    pin("legend/"+n);
                }else if(choose){
                    action(18,"Архив",()->keep(n,key,Legends.Keeping.ARCHIVE));
                    action(20,"Купцы",()->keep(n,key,Legends.Keeping.ROAD));
                }else if(late&&!settled&&n!=0){
                    action(18,"Записать",()->{Keeper.at(p,point);Legends.read(r,c,id,n);reward(exp);});
                }else if(mode!=null)action(18,"Бестиарий",()->{service=6;index=n;});
                action(19,n==0?"К логову":"Ритуал",()->{service=n==0?5:n==7?7:10+n;index=0;});
            });
        }
    }
    private void bestiary(){
        for(int i=0;i<Bell.LEGENDS.size();i++){
            int n=i;
            var a=Bell.LEGENDS.get(i);
            entry(a.name(),a.land(),()->{
                field(37,""+(n+1));
                action(20,"Следы",()->{service=8;index=n;});
                page(a.land(),a.tale(),"","",Resonance.ARTS.get(3*n).name()+" · "+Resonance.ARTS.get(3*n+1).name(),Resonance.ARTS.get(3*n+2).name()+"   ·   "+(n+1)+" / 10");
                if(Sanctum.SLOTS.contains(n))action(18,"Ритуал",()->{service=10+n;index=0;});
                if(n==7)action(18,"Ритуал",()->{service=7;index=0;});
                if(n==0)action(18,"К логову",()->{service=5;index=0;});
                if(c.bell.paid&&Keeper.inside(p))action(19,"Отголосок",()->Echo.begin(p,n));
            });
        }
    }
    private void sanctum(int n){
        var rite=Sanctum.rite(n);
        var v=Sanctum.progress(r,n);
        boolean in=Sanctum.inside(n,p);
        int stage=v.stage;
        var point=in?Sanctum.stone(n,Math.min(2,stage)):rite.gate();
        var balance=EncounterBalance.of(n);
        int sum=balance.silver();
        entry(rite.title(),Bell.LEGENDS.get(n).land(),()->{
            String hint=!in?(balance.late()?"Поздняя игра. Нужны лучшие доспехи и зелья. ":"Подойдите к порогу и выберите спуск. ")+"Три дара · "+rite.cost():
                v.fallen?"У последней печати запишите победу в летопись.":stage<3?"Подойдите к печати по координатам. Оставьте дар · "+rite.cost():
                "Хранитель преследует вас. Покиньте огни до удара. Для выхода откройте ритуал в книге.";
            page(rite.title(),hint,v.fallen?"Зал освобождён":stage==3?"Хранитель пробудился":"Печати   "+stage+" / 3",
                "X "+point.getX()+"   Y "+point.getY()+"   Z "+point.getZ(),
                v.fallen&&!r.eligible(n,id)?"Бестиарий → Следы":v.paid.contains(id)?"Награда получена":sum+" серебра · "+balance.experience()+" опыта",in?"Выход через книгу":"Порог под открытым небом");
            if(!in)action(18,"Спуститься",()->Sanctum.enter(p,n,v));
            else{
                if(stage<3)action(18,"Поднести",()->Sanctum.offer(p,n,v,stage));
                else if(v.fallen&&r.eligible(n,id)&&!v.paid.contains(id))action(18,"Записать",()->{
                    Keeper.at(p,point);
                    require(r.eligible(n,id)&&v.paid.add(id),"Награда выдана.");
                    c.coins+=sum;c.note(rite.title()+" · "+Bell.LEGENDS.get(n).name());reward(balance.experience());
                });
                action(20,"Выйти",()->{require(Sanctum.inside(n,p),"Вы уже снаружи.");Keeper.move(p,rite.gate());p.closeContainer();});
            }
            action(19,"Бестиарий",()->{service=6;index=n;});
        });
    }
    private void lair(){
        var v=r.bell;
        var h=c.bell;
        boolean in=Keeper.inside(p);
        entry("Последний звон",h.paid?"Записано":v.state==Bell.State.SILENT?"Архив":"Амон Сул",()->{
            if(v.state==Bell.State.OCCUPIED||v.state==Bell.State.UNSEEN){
                page("Закрытая земля","Не удалось подтвердить сохранность породы. Строительство остановлено.","Зал закрыт","","","Постройки мира сохранены");
                return;
            }
            if(in)action(20,"Выйти",()->{
                require(Keeper.inside(p),"Вы уже снаружи.");
                Keeper.move(p,Keeper.surface(2));p.closeContainer();
            });
            if(h.paid){
                if(in)action(19,"Испытания",()->{service=6;index=0;});
                else action(19,"Вернуться",()->{Keeper.at(p,Keeper.surface(2));Keeper.move(p,BellVault.pos(0,3,10));p.closeContainer();});
                page("Летопись Арнора",h.witnessed?"Звонарь отпустил имена павших. Над холмами снова слышен ветер.":"Я прочёл имена на своде. Колокол умолк до моего прихода.",
                    "День "+(1+v.hour/24)+"   ·   "+v.hour%24+" ч","Хранитель покоится","Награда получена","Легенда завершена");
                return;
            }
            if(!in){
                int n=h.clues;
                var b=Keeper.surface(n);
                page("Склон Амон Сул",switch(n){
                    case 0->"Среди трав у старой башни лежит межевой камень. На нём осталась одна звезда из семи. Снимите оттиск.";
                    case 1->"Луч звезды указывает на юг. В траве спрятана бронзовая пластина с именами последней смены.";
                    default->"На обороте высечено «От заката через полночь к рассвету». В центре круга произнесите имена дозорных.";},
                    n==2?"Порог под холмом":"След "+(n+1)+" из 2","X "+b.getX()+"   Y "+b.getY()+"   Z "+b.getZ(),
                    v.state==Bell.State.SILENT?"Экспедиция уже открыла архив":"Третья эпоха   ·   Северное королевство","Подойдите на четыре блока");
                action(18,n==2?"Спуститься":"Осмотреть",()->{
                    Keeper.at(p,b);
                    if(n<2)v.clue(c,n);
                    else{Keeper.move(p,BellVault.pos(0,3,10));p.closeContainer();}
                });
            }else if(v.state==Bell.State.SEALED){
                int i=v.seals;
                var b=BellVault.altar(i);
                page("Три печати","«Там, где гаснет солнце, начинается смена. Затем взгляни на северную звезду. Закончи там, где рождается свет».",
                    "Печати   "+i+" / 3","X "+b.getX()+"   Y "+b.getY()+"   Z "+b.getZ(),
                    "За третьим знаком проснётся Звонарь","Подойдите к тёмному камню");
                action(18,"Зажечь",()->Keeper.ring(p,r,c));
            }else if(v.state==Bell.State.AWAKE){
                page("Звонарь","Следите за огнями. Набат накрывает центр, раскол идёт крестом, полночный звон оставляет тихое место внутри кольца.",
                    "Переживите три перезвона","Звон усиливается вместе с трещинами","Победите хранителя","Выход ведёт на склон");
            }else{
                page("Архив под сводом","На полях книги остались имена дозорных. Снимите копию у северной печати, чтобы рассказать об их последней смене.",
                    "Северная печать","X 24496   Y 19   Z -538",h.witnessed?"105 серебра и 140 опыта":"25 серебра и 40 опыта","Один раз для каждого героя");
                action(18,"Записать",()->{Keeper.at(p,BellVault.altar(1));v.claim(c);reward(h.witnessed?EncounterBalance.of(0).experience():40);});
            }
        });
        entry("Бестиарий","10 преданий",()->{
            page("Хранители земель","Выберите хранителя и откройте ритуал. Книга покажет порог святилища и нужные дары.","От Арнора до Изенгарда","/marches bestiary","","");
            action(18,"Открыть",()->{service=6;index=0;});
        });
        entry("Песнь дозорных","Предание",()->page("Книга у подножия","Когда на холме погас последний огонь, каменный звонарь продолжил отсчитывать часы. С тех пор под землёй не наступает утро.",
            "Последняя смена","Арнор   ·   холмы к востоку от Бри","К западу от северной звезды","Сначала найдите межевой камень"));
    }
    private void rings(){
        var j=c.rings;
        for(var k:Rings.Legend.values())entry(k.title,j.page(k).status(),()->legend(k));
        entry("Свод реликвий",r.rings.collection.size()+" / 3",()->{
            page("Архив хранителей","Оригинал остаётся в своде мира. Первый хранитель владеет им, другие читают оттиск. Восстановление требует два золотых слитка и аметист.",
                "Открыто ключей   "+j.pages.values().stream().filter(v->v.key).count()+" / 3",
                "Принято решений   "+j.complete()+" / 3","Порча   "+j.corruption+" / 100","Тёмная сила прибавляет 5 порчи");
        });
        entry("Свиток Совета",j.ending?"Записано":j.complete()+" / 3",()->{
            page("Три свидетельства",j.ending?j.verdict:"Соберите показания трёх хранителей. Совет примет свиток с любой клятвой. После записи очиститься можно, изменить прошлое нельзя.",
                j.ending?"Свиток передан":"Решения   "+j.complete()+" / 3","Порча   "+j.corruption+" / 100","Свет и Тьма","Решение останется в летописи");
            if(j.complete()==3&&!j.ending)action(18,"Передать",()->{Rings.finish(c);reward(100);});
        });
        for(var k:Rings.Legend.values()){
            var item=r.rings.collection.get(k);
            if(item!=null)entry("След · "+k.title,item.keeper.equals(id)?"Ваше":"Архив",()->page("След экспедиции",k.origin,
                r.towns.get(k.town).name,"День "+(1+item.hour/24)+"   ·   "+item.hour%24+" ч",
                "Клятва хранителя   ·   "+switch(item.fate){case NONE->"не дана";case CLEAN->"очищена";case LIGHT->"Свет";case DARK->"Тьма";},
                item.keeper.equals(id)?"Вы храните оригинал":"Оттиск доступен по ключу"));
        }
    }
    private void checkSite(Rings.Legend k,int stage){
        require(MarketCommands.here(p,r),"Вернитесь в Средиземье.");
        Rings.near(k,c.rings.page(k),r.towns.get(k.town),p.getBlockX(),p.getBlockZ(),stage);
        require(Math.abs(k.y(stage)-p.getBlockY())<=4,"Найдите нужную высоту на карте.");
    }
    private void legend(Rings.Legend k){
        var j=c.rings;var a=j.page(k);var t=r.towns.get(k.town);
        if(t==null){page("Архив","Поселение пока не открыто.","","","","");return;}
        int n=a.stage();
        var item=r.rings.collection.get(k);
        String pos="X "+k.x(t,n)+"   ·   Y "+k.y(n)+"   ·   Z "+k.z(t,n);
        if(!a.restored){
            action(20,j.tracking==k?"Снять метку":"Метка",()->j.tracking=j.tracking==k?null:k);
            if(n<3){
                page("Обрывок "+(n+1)+" из 3   ·   "+k.language,k.rumor,t.name,pos,
                    "Карта   "+n+" / 3","Осмотрите поверхность в радиусе 6 м");
                action(18,"Осмотреть",()->{checkSite(k,n);Rings.search(c,k,n);message="Обрывок вшит в карту";});
            }else if(!a.study){
                page("Тайная библиотека","Листы совпали по разрывам. Под картой проступила печать читального зала. На месте перепишите словарь писца.",
                    t.name,pos,k.language,"Изучение снижает порчу на 3");
                action(18,"Изучить",()->{checkSite(k,n);Rings.study(c,k);});
            }else if(!a.key){
                int step=a.letters;
                page("Надпись   ·   "+k.language,k.riddle,k.gloss,"Верных знаков   "+step+" / 3",pos,"Выберите слова в порядке событий");
                for(int i=0;i<3;i++){
                    int v=i;
                    action(18+i,k.words[i],()->{
                        checkSite(k,n);
                        message=Rings.rune(c,k,v,step)?a.key?"Ключ найден":"Знак принят":"Ошибка. Начните заново.";
                    });
                }
            }else{
                boolean first=item==null;
                page("Ключ   ·   "+k.language,first?"Печать поддалась. В тайнике лежит сломанный обод. Восстановите его, чтобы узнать историю мастера.":k.origin,
                    "Тайник   ·   "+t.name,pos,first?"Золотой слиток × 2   ·   Осколок аметиста × 1":"Оригинал в своде. Оттиск бесплатен.","Ключ останется в вашей книге");
                action(18,first?"Восстановить":"Оттиск",()->{
                    checkSite(k,n);
                    r.rings.restore(r,id,k,first,()->{
                        require(MarketCommands.count(p,Items.GOLD_INGOT)>=2&&MarketCommands.count(p,Items.AMETHYST_SHARD)>=1,"Нужны два слитка золота и осколок аметиста.");
                        MarketCommands.remove(p,Items.GOLD_INGOT,2);
                        MarketCommands.remove(p,Items.AMETHYST_SHARD,1);
                    });
                    message=first?"Реликвия в своде":"Оттиск переписан";
                });
            }
            return;
        }
        String copy=item.keeper.equals(id)?"Оригинал":"Оттиск";
        if(a.path==Rings.Path.NONE){
            page(copy+"   ·   "+k.language,k.origin,"Открыть имена или скрыть их?",
                "Свет   ·   "+k.light+"   /   Тьма   ·   "+k.shadow,"Доверие +4 или −5   ·   Порча −5 или +25","Очистить тёмную клятву можно у тайника");
            action(18,"Свет",()->r.rings.oath(r,id,k,Rings.Path.LIGHT));
            action(19,"Тьма",()->r.rings.oath(r,id,k,Rings.Path.DARK));
            return;
        }
        boolean dark=a.path==Rings.Path.DARK;
        long wait=Math.max(0,j.ready-time(p));
        page(copy+"   ·   "+a.status(),dark?"Имена скрыты. Каждое призывание добавляет 5 порчи. С 50 порчи вместе с силой приходит голод.":"Имена сохранены. Клятва даёт силу путнику. Все три реликвии восстанавливаются одновременно.",
            dark?k.shadow:k.light,"Порча   "+j.corruption+" / 100   ·   Доверие "+c.trust.getOrDefault(t.id,0),
            wait>0?"До призыва   "+((wait+19)/20)+" с":dark?"Очищение у тайника   ·   20 серебра":"Клятва готова",dark?pos:"Новая сила через 120 секунд");
        action(18,"Призвать",()->{
            Rings.invoke(c,k,time(p));
            var power=switch(k){
                case ROAD->dark?INVISIBILITY:MOVEMENT_SPEED;
                case DEEP->dark?NIGHT_VISION:DIG_SPEED;
                case TIDE->dark?JUMP:WATER_BREATHING;
            };
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(power,dark?1200:900,dark?1:0));
            if(dark&&j.corruption>=50)p.addEffect(new net.minecraft.world.effect.MobEffectInstance(HUNGER,300,0));
            message="Клятва отозвалась";
        });
        if(dark){
            action(19,"Очистить",()->{checkSite(k,4);r.rings.oath(r,id,k,Rings.Path.CLEAN);if(j.tracking==k)j.tracking=null;});
            action(20,j.tracking==k?"Снять метку":"Метка",()->j.tracking=j.tracking==k?null:k);
        }
    }
    private void council(){
        var home=nearby();
        if(home==null){
            entry("Совет","В пути",()->page("Совет","Войдите в Средиземье.","","","",""));
            return;
        }
        var state=r.campaign;
        int reign=home.reign;
        entry("Военный совет",Campaign.name(home.ruler),()->{
            long lands=r.towns.values().stream().filter(t->t.ruler.equals(home.ruler)).count();
            String story=home.guildClosedUntil>r.hour?"Торговый дом сверяет печати новой власти. Приём заказов закрыт ещё на "+(home.guildClosedUntil-r.hour)+" ч.":
                "Под этой печатью земель: "+lands+". Участки, права аренды и вклады переживают смену наместника.";
            page("Печать · "+home.name,story,"Власть   "+Campaign.name(home.ruler)+"   ·   налог "+home.tax,
                "Гарнизон   "+home.guards+"   ·   хлеб "+home.get(Good.BREAD),
                "Поддержка   "+home.localSupport+"   ·   волнения "+home.unrest,
                home.truceUntil>r.hour?"Перемирие ещё "+(home.truceUntil-r.hour)+" ч":"Час совета   "+r.hour);
            action(18,"Обновить",()->{index=0;});
        });
        entry("Приказ дозора",c.writ==null?"Провиант":"Принят",()->{
            var w=c.writ;
            int n=w==null?(home.unrest>0?8:4):w.count();
            var dest=w==null?home:r.towns.get(w.town());
            page("Снабжение","Передайте хлеб на рынке заказчика. Если гарнизон уйдёт или сменится власть, приказ снимут без потери припасов.",
                dest==null?"Приказ отозван":dest.name,"Хлеб   "+MarketCommands.count(p,Items.BREAD)+" / "+n,
                "Награда   "+(n*3)+" серебра",w!=null?"Осталось "+(w.deadline()-r.hour)+" ч":c.nextWrit>r.hour?"До нового приказа "+(c.nextWrit-r.hour)+" ч":"Срок   24 часа");
            if(w==null)action(18,"Принять",()->{Campaign.accept(r,c,at(home),reign);message="Приказ принят";});
            else if(dest!=null)action(18,"Передать",()->{Campaign.supply(r,c,at(dest),w,()->take(Good.BREAD,n));message="Гарнизон получил хлеб";});
        });
        if(home.external)entry("Совет деревни","Дозор",()->{
            int present=Watch.present(p.serverLevel(),home);
            page("Сельский дозор",p.serverLevel().getGameTime()<home.settleUntil?
                "Первые 40 секунд жители под защитой совета. Затем каждый страж на посту уменьшает урон от существ на 15%.":"Дозор обходит улицы, перехватывает нападающих и возвращается. Каждый страж снижает урон жителям на 15%.",
                "Жители рядом   "+Watch.people(p.serverLevel(),home)+" / "+home.visitors.size(),
                "В строю   "+present+" / "+Watch.posts(home)+"   ·   защита "+15*present+"%",
                "Казна   "+home.treasury+"   ·   наём 60","По тревоге   "+Watch.responding(p.serverLevel(),home));
            if(home.id.equals(c.founded))action(18,"Нанять",()->{at(home);require(home.id.equals(c.founded),"Сменился основатель.");Domain.govern(r,c,"guard",0);message="Дозор назначен";});
            action(19,"Обновить",()->{});
        });
        for(var j:r.trips)if(j.owner.equals(id)||j.from.equals(home.id)||j.to.equals(home.id)){
            var a=r.towns.get(j.from);var b=r.towns.get(j.to);
            if(a==null||b==null)continue;
            entry("Рейс №"+j.id,j.driver,()->page("Путевая грамота",
                "При смене власти обычный торговый обоз возвращает груз. Вещи из рюкзака можно получить в банке. Сбор за выезд уже уплачен.",
                a.name+" → "+b.name,j.good.label+" × "+j.load+"   ·   сбор "+j.toll,
                "Сопровождение   "+j.guards+"   ·   до цели "+Math.max(0,j.end-r.hour)+" ч",
                state.stance(r,a.ruler,b.ruler)));
        }
        for(var h:state.history){
            var t=r.towns.get(h.town());if(t==null)continue;
            entry("Смена власти",t.name,()->page("Летопись земель","На сутки торговый дом закрывает новые заказы. Личные владения сохраняются.",
                t.name,Campaign.name(h.before())+" → "+Campaign.name(h.after()),"Новая ставка   "+h.tax(),Exchange.stamp(h.hour())));
        }
        for(String line:state.ledger)entry("Обозная книга","Запись",()->page("Итог рейса",line,"","","","Возврат с рук · /marches vault"));
        var envoys=new TreeMap<String,Town>();
        for(Town other:r.towns.values())if(!other.ruler.equals(home.ruler))
            envoys.merge(other.ruler,other,(a,b)->a.distance(home.x,home.z)<b.distance(home.x,home.z)?a:b);
        for(var other:envoys.values()){
            String target=other.ruler;
            entry(Campaign.name(target),state.stance(r,home.ruler,target),()->{
                page("Посольство","Нужны присяга и доверие 4. Посольство улучшает отношения на 25. Перемирие останавливает походы на 72 часа, но граница может оставаться закрытой.",
                    other.name,"Отношения   "+r.relations(home.ruler,target)+"   ·   сбор "+Campaign.toll(r,home,other,Passage.ROAD),
                    "Союз от 75   ·   запрет до −50",state.stance(r,home.ruler,target));
                action(18,"Посол · 20",()->diplomat(at(home),other,target,reign,false));
                if(r.relations(home.ruler,target)<0)action(19,"Мир · 12",()->diplomat(at(home),other,target,reign,true));
            });
        }
    }
    private void diplomat(Town a,Town b,String target,int reign,boolean peace){
        require(a.reign==reign&&b.ruler.equals(target),"Власть изменилась.");
        require(c.trust.getOrDefault(a.id,0)>=4&&MarketCommands.allegiance(p,c).equals(a.ruler),"Нужны присяга и доверие 4.");
        r.campaign.embassy(r,c,a,b,peace);message=r.campaign.stance(r,a.ruler,b.ruler);
    }
    private void coaches(){
        var ticket=c.post.ride;
        if(ticket!=null){
            var route=ticket.route();
            entry("Билет","Оплачен",()->{
                var dest=r.towns.get(route.to());
                page("Почтовая карета","Оставайтесь у рынка до отправления. При выходе из мира или отмене рейса плата возвращается.",
                    dest==null?"Рейс недоступен":dest.name,"Расстояние   "+route.distance()+" блоков",
                    "Уплачено   "+route.price(),"Дождитесь прибытия или отмените билет");
                action(19,"Отменить",()->{Post.finish(c,ticket,false);index=0;message="Плата возвращена";});
            });
            return;
        }
        var routes=new ArrayList<Post.Route>();
        if(local!=null)for(String key:c.discovered){
            var offer=Post.quote(c,local,r.towns.get(key));
            if(offer!=null&&r.relations(local.ruler,r.towns.get(key).ruler)>-50)routes.add(offer);
        }
        routes.sort(Comparator.comparingInt(Post.Route::distance).thenComparing(Post.Route::to));
        entry("Почтовый двор","Рейсов "+routes.size(),()->{
            page("Извозчики","Кареты ходят между открытыми городами с известной площадкой прибытия. На странице маршрута указаны стоимость и время.",
                local==null?"Подойдите к рынку":local.name,"Доступно рейсов   "+routes.size(),
                "Оплата из кошелька","Откройте другие города, чтобы расширить список");
            action(18,"Почта",()->{service=1;index=0;});
        });
        for(var route:routes){
            Town target=r.towns.get(route.to());
            entry(target.name,route.price()+" серебра",()->{
                page("Почтовая карета",Roads.summary(route)+" Спешьтесь и оставайтесь у рынка. При срыве рейса плата возвращается.",
                    "Откуда   "+local.name,"Куда   "+target.name,
                    route.distance()+" блоков   ·   "+route.seconds()+" с","Стоимость   "+route.price()+" серебра");
                action(18,"Оплатить",()->{
                    PostOffice.book(p,r,c,route);index=0;message="Билет оплачен";
                });
            });
        }
    }
    private boolean banking;
    private int amount=50,withdrawal,ask=30;
    private ServerPlayer recipient;
    private int transfer;

    static void banking(ServerPlayer player,ServerPlayer target,int sum){
        open(player);
        if(player.containerMenu instanceof BookMenu menu){
            menu.banking=true;menu.tab=1;menu.index=0;
            menu.recipient=target;menu.transfer=sum;
            menu.draw();menu.sendAllDataToRemote();
        }
    }
    private void issue(Item item,int count){
        int slot=p.getInventory().getFreeSlot();
        require(slot>=0,"Освободите ячейку. Вещи сохранены.");
        p.getInventory().setItem(slot,new ItemStack(item,count));
        p.getInventory().setChanged();
    }
    private void accounts(){
        var a=c.account;
        if(recipient!=null){
            var target=recipient;
            entry("Перевод","Проверка",()->{
                page("Платёжное поручение","Проверьте имя получателя и сумму. Серебро перейдёт со вклада на вклад.",
                    target.getGameProfile().getName(),"На вкладе   "+a.balance,"Отправить   "+transfer+" серебра","Комиссия 0");
                action(20,"Перевести",()->{
                    market();
                    require(p.server.getPlayerList().getPlayer(target.getUUID())==target,"Получатель вышел из игры.");
                    Exchange.wire(c,r.citizen(target.getStringUUID()),transfer,r.hour);
                    recipient=null;message="Перевод исполнен";index=0;
                });
                action(19,"Отмена",()->{recipient=null;index=0;});
            });
            return;
        }
        entry("Серебряный вклад",a.balance+" серебра",()->{
            if(withdrawal>0){
                int n=withdrawal;
                page("Расходный ордер","Кассир ждёт вашей подписи. После выдачи серебро окажется в кошельке.",
                    "На вкладе   "+a.balance,"К выдаче   "+n,"Комиссия 0","Подтвердите выдачу");
                action(20,"Подтвердить",()->{
                    market();Exchange.withdraw(c,n,r.hour);withdrawal=0;message="Выдано "+n+" серебра";
                });
                action(18,"Отмена",()->withdrawal=0);
            }else{
                page("Банковский дом","Серебро доступно во всех городах. Перевод другому герою можно оформить через /marches wire имя сумма.",
                    "На вкладе   "+a.balance,"Размер операции   "+amount,"Без процентов и комиссий","Кнопка суммы меняет размер операции");
                action(18,"Внести",()->{market();Exchange.deposit(c,amount,r.hour);message="Внесено "+amount+" серебра";});
                if(a.balance>0)action(19,"Снять",()->{market();withdrawal=Math.min(a.balance,amount);});
                action(20,"Сумма "+amount,()->amount=amount==50?100:amount==100?10:amount==10?1:50);
            }
        });
        entry("Залоговая ссуда",a.loan==null?"60 серебра":"Долг "+Exchange.price(a.loan,r.hour),()->{
            var loan=a.loan;
            if(loan==null){
                page("Дом заимодавца","Обычный алмаз останется у кассира до полного погашения. После срока добавляется разовый сбор в шесть серебряных.",
                    "Вы получите   60 серебра","Срок   "+Exchange.stamp(r.hour+72),"Вернуть 63   ·   после срока 69","Залог   1 алмаз");
                action(18,"Заложить",()->{
                    Exchange.borrow(c,market(),r.hour,()->MarketCommands.remove(p,Items.DIAMOND,1));
                    message="Алмаз принят на хранение";
                });
            }else{
                int due=Exchange.price(loan,r.hour);
                page("Закладная","Кассир вернёт залог после выплаты. Освободите для него ячейку в инвентаре.",
                    "Срок   "+Exchange.stamp(loan.due()),due==69?"Просрочка   +6 серебра":"Проценты   3 серебра",
                    "К оплате   "+due+" серебра","Залог   1 алмаз");
                action(19,"Погасить",()->{market();Exchange.repay(r,c,loan,due,()->issue(Items.DIAMOND,1));message="Алмаз возвращён";});
            }
        });
        entry("Выставить товар","48 ч",()->{
            var stack=p.getMainHandItem();
            var good=Arrays.stream(Good.values()).filter(g->stack.is(Marches.item(g.item))).findFirst().orElse(null);
            boolean valid=good!=null&&stack.getComponentsPatch().isEmpty();
            int count=stack.getCount(),price=ask;
            page("Торговый зал","Возьмите обычный рыночный товар в основную руку. Вся стопка уйдёт на хранение до продажи или отмены.",
                valid?good.label+" × "+count:"Выберите товар", "Цена партии   "+price+" серебра",
                "Продажа пополнит вклад","Один открытый лот на героя");
            if(valid)action(18,"Выставить",()->{
                var town=market();
                var held=p.getMainHandItem();
                require(held.is(Marches.item(good.item))&&held.getComponentsPatch().isEmpty()&&held.getCount()==count,"Предмет изменился.");
                var lot=r.exchange.post(r,id,town,new Exchange.Goods(good,count),price,()->{
                    held.shrink(count);p.getInventory().setChanged();
                });
                message="Принят лот №"+lot.id();
            });
            action(19,"Цена −5",()->ask=Math.max(5,price-5));
            action(20,"Цена +5",()->ask=Math.min(100000,price+5));
        });
        entry("Выдача товаров","Партий "+a.receipts.size(),()->{
            var g=a.receipts.isEmpty()?null:a.receipts.getFirst();
            page("Кладовая","Здесь хранятся покупки, возвраты обозов и снятые с продажи партии. Кассир выдаёт их в порядке поступления.",
                "В очереди   "+a.receipts.size(),g==null?"Вещей нет":g.kind().label+" × "+g.count(),"Хранение бесплатно","Нужна свободная ячейка");
            if(g!=null)action(18,"Забрать",()->{
                market();Exchange.collect(a,g,()->issue(Marches.item(g.kind().item),g.count()));message="Товар выдан";
            });
        });
        entry("Выписка","Записей "+a.history.size(),()->{
            page("Книга счетов",a.history.isEmpty()?"Движения по счёту ещё не было.":String.join("   /   ",a.history.stream().limit(3).toList()),
                "На вкладе   "+a.balance,"В кошельке   "+c.coins,"Последние операции","Полный список в конце раздела");
        });
        for(var lot:r.exchange.lots.values()){
            boolean mine=id.equals(lot.seller());
            if(!mine&&(local==null||!lot.town().equals(local.id)))continue;
            entry("Лот №"+lot.id()+" · "+lot.goods().kind().label,mine?"Мой лот":lot.price()+" серебра",()->{
                page("Торговый зал","После расчёта партия поступит в раздел выдачи. Покупку нельзя отменить.",
                    lot.goods().kind().label+" × "+lot.goods().count(),"До "+Exchange.stamp(lot.expires()),
                    "Цена   "+lot.price()+" серебра","Расчёт без комиссии");
                if(mine)action(19,"Снять лот",()->{market();r.exchange.cancel(r,id,lot);index=3;message="Товар на выдаче";});
                else action(18,"Купить",()->{r.exchange.buy(r,id,market(),lot);index=3;message="Покупка на выдаче";});
            });
        }
        for(String line:a.history)entry("Операция",line.split("   ")[0],()->page("Выписка",line,"Остаток сейчас","Вклад   "+a.balance,"Кошелёк   "+c.coins,"Хранятся 16 последних записей"));
    }
    private void board(){
        entry("Гильдия торговцев",c.guild.title(),this::guildPage);
        var place=local;
        if(place!=null&&c.guild.member){
            var q=c.guild.offer(c,place,r.hour);
            if(q!=null)entry("Зерновой резерв",q.pay()+" серебра",()->{
                page(place.harvest<0?"Последствия неурожая":"Помощь мельнице",
                    "«Осталось зерна на несколько помолов. Заполни закрома, пока пекарям есть чем топить печи».",
                    supplyLine(p,Good.GRAIN,q.amount()),place.name+"   ·   партия "+(q.number()+1)+" из 2",
                    q.pay()+" серебра   ·   "+xp(45),"Репутация +2   ·   вторая партия от 2 доверия");
                action(18,"Поставить",()->{
                    c.guild.deliver(c,at(place),r.hour,q,()->take(Good.GRAIN,q.amount()));
                    reward(45);index=0;
                });
            });
        }
        entry("Банк и торги",c.account.balance+" серебра",()->{
            page("Банковский дом","Вклад, залоговая ссуда и торговый зал доступны у городского рынка.",
                "На вкладе   "+c.account.balance,"Партий к выдаче   "+c.account.receipts.size(),"Выписки и платежи","/marches vault");
            action(18,"Открыть",()->{market();banking=true;index=0;});
        });
        if(pages.order!=null)order(pages.order,true);
        if(local!=null)for(var g:SUPPLIES){
            Order o=book.offer(local,g,time(p));
            if(o!=null&&(pages.order==null||!o.town().equals(pages.order.town())||g!=pages.order.good()))order(o,false);
        }
        entry("Вести со склада",pages.deliveries+" поставок",()->{
            long now=time(p);
            var next=local==null?OptionalLong.empty():SUPPLIES.stream().filter(g->local.get(g)<RESERVE)
                .mapToLong(g->book.ready(local,g)).filter(a->a>now).min();
            page("Рыночная доска","Смотритель вывешивает заказ, когда запас падает ниже двенадцати. После поставки тот же товар ждут снова через сутки.",
                local==null?"Посетите рынок":local.name,next.isPresent()?"Проверить снова через "+clock(next.getAsLong()-now):"Новые заказы появятся при нехватке товара.",
                "Плата зависит от груза","Можно взять один заказ одновременно");
        });
        entry("Военный совет","Земли и рейсы",()->{
            page("Военный совет","Приказы гарнизона, посольства и обозная книга.","/marches council","","","Откройте сводку");
            action(18,"К совету",()->{service=3;index=0;});
        });
        entry("Почта и извозчики","Входящих "+c.post.inbox.size(),()->{
            page("Почтовый двор","Здесь выдают письма, вещи и серебро. Извозчики отвезут в уже знакомые города.",
                "Почта   /marches mail","Кареты   /marches coach","Обслуживание у рынка","Выберите услугу");
            action(18,"Почта",()->{service=1;index=0;});
            action(19,"Извозчик",()->{service=2;index=0;});
        });
    }
    private void order(Order o,boolean accepted){
        var t=r.towns.get(o.town());
        boolean valid=o.equals(book.offer(t,o.good(),time(p)));
        entry("Поставка · "+o.good().label,accepted?valid?"В работе":"Отозван":o.pay()+" серебра",()->{
            page("Склад   ·   "+t.name,valid?"«На полках осталось мало товара. Отложи для нас партию, пока обоз в пути». Остаток на складе — "+t.get(o.good())+" из "+RESERVE+".":
                "Склад изменил заявку. Товар остаётся у вас. Снимите старое поручение и проверьте новые предложения.",
                supplyLine(p,o.good(),o.count()),address(t),o.pay()+" серебра   ·   "+xp(35),"Приёмка только обычных предметов");
            if(accepted){
                if(valid)action(18,"Сдать груз",()->{book.supply(c,at(t),o,time(p),()->take(o.good(),o.count()));reward(35);index=0;});
                action(19,"Отказаться",()->{pages.order=null;if(pages.pin.equals("order"))pages.pin="";index=0;});
                pin("order");
            }else if(pages.order==null)action(18,"Взять заказ",()->{book.accept(c,at(t),o,time(p));index=2+(c.guild.offer(c,t,r.hour)!=null?1:0);});
        });
    }
    private void projects(){
        if(local!=null)project(local);
        for(String key:book.projects.keySet()){
            var t=r.towns.get(key);
            if(t!=null&&t!=local)project(t);
        }
        if(entries.isEmpty())entry("Дорожный дозор","Община",()->page("Общее дело","По тракту снова ходят обозы. Поселениям нужны добровольцы, чтобы снарядить дорожный дозор.",
            "Доберитесь до рынка","В каждом поселении свой сбор.","Серебро и доверие","Засчитывается даже один предмет"));
    }
    private void project(Town t){
        var w=book.projects.getOrDefault(t.id,new Project());
        int n=w.contributions.getOrDefault(id,0);
        int step=w.step;
        boolean paid=w.paid.contains(id);
        entry(t.name,w.done()?paid?"Получено":"Завершено":"Сбор "+(step+1)+" / 3",()->{
            String pay="Вклад   "+n+"   ·   "+(n==0?"от 27":w.pay(id))+" серебра   ·   "+xp(80);
            if(w.done()){
                page("Дорожный дозор","Две новые смены вышли к заставе. Теперь путники видят огонь дозора ещё до того, как выйдут из леса.",
                    "Гарнизон усилен на два стража",address(t),n==0?"Участники уже завершили сбор.":pay,paid?"Выплата записана":"Участников   "+w.contributions.size());
                if(!paid&&n>0)action(18,"Получить",()->{book.settle(c,at(t),id);reward(80);});
                return;
            }
            Good g=WORK.get(step);
            page("Дорожный дозор   ·   "+(step+1)+" / 3",switch(step){
                case 0 -> "«Нужны крепкие брёвна для сигнального костра. Посильную ношу примем от каждого».";
                case 1 -> "«Теперь оградим кострище камнем. Ветер с перевала не должен унести искры к крышам».";
                default -> "«Осталось накормить смену. Принеси хлеба, и сегодня же двое дозорных выйдут на дорогу».";},
                "Собрано   "+w.progress+" из "+QUOTA[step]+"   ·   "+g.label,
                supplyLine(p,g,w.remaining()),pay,address(t));
            if(t==local){
                int amount=Math.min(w.remaining(),MarketCommands.count(p,Marches.item(g.item)));
                action(18,"Внести один",()->book.contribute(r,at(t),id,step,1,()->take(g,1)));
                if(amount>1)action(19,"Внести "+amount,()->book.contribute(r,at(t),id,step,amount,()->take(g,amount)));
            }
        });
    }
    private void archive(){
        var notes=new LinkedHashSet<String>();
        notes.addAll(c.journal.reversed());notes.addAll(pages.history.reversed());
        for(var k:c.contracts)notes.add("Договор №"+k.id+" · "+r.towns.get(k.town).name+" · "+k.good.label+" × "+k.quantity+". Следующая поставка в час "+k.next+". Срывы · "+k.missed);
        if(!c.companion.isEmpty())notes.add("Спутник · "+c.companion);
        if(notes.isEmpty())notes.add("Здесь останутся ваши решения и вести с дорог.");
        for(String s:notes)record("Личное",s);
        for(String s:r.news.reversed())record("Вести",s);
    }
    private void record(String kind,String s){
        String name=s.length()>24?s.substring(0,23)+"…":s;
        entry(name,kind,()->page("Летопись   ·   "+kind,s,"Путевой лист","Открыто мест   "+c.discovered.size()+"   ·   Торговый опыт   "+c.skill,
            "Доставок   "+pages.deliveries,"День "+(1+r.hour/24)+"   ·   "+r.hour%24+" ч"));
    }
    @Override public boolean stillValid(Player player){return player==p&&p.isAlive()&&!p.isSpectator()&&c.law.seconds==0;}
    @Override public void broadcastChanges(){
        if(p!=null&&p.tickCount%20==0&&tab==0&&index==(inn==null?0:rooms().size())){
            var j=book.of(c);
            if(j!=null&&j.active())field(35,clock(j.deadline-time(p)));
            else if(!data.getItem(35).isEmpty())draw();
        }
        super.broadcastChanges();
    }
    @Override public boolean clickMenuButton(Player player,int n){
        if(!stillValid(player)||p.containerMenu!=this||n<0||n>=actions.length||actions[n]==null)return false;
        message="";
        try{
            if(n>=18&&n<=20){
                require(!c.origin.isEmpty(),"Сначала выберите родину.");
                require(!p.isCreative(),"Для поручений перейдите в режим выживания.");
            }
            if(n<18||n==21||n==22){withdrawal=0;choice=-1;quitting=false;}
            actions[n].run();
        }catch(IllegalArgumentException ex){message=ex.getMessage();}
        Marches.ledger(p.server).setDirty();
        if(p.containerMenu==this){draw();sendAllDataToRemote();}
        return true;
    }
    @Override public ItemStack quickMoveStack(Player player,int n){return ItemStack.EMPTY;}
    @Override public void clicked(int n,int b,ClickType type,Player player){}
}
