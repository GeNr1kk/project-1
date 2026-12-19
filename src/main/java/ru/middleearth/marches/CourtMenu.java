package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Justice.*;
import static ru.middleearth.marches.Court.*;
import static ru.middleearth.marches.Wards.time;

final class CourtMenu extends ChestMenu {
    private final ServerPlayer p;
    private final Realm realm;
    private final Citizen c;
    private final Town town;
    private final Room room;
    private final BlockPos at;
    private final Entity actor;
    private final SimpleContainer data;
    private final Runnable[] actions=new Runnable[6];
    private int page,angle,slot,entry;
    private String note="";
    private boolean retry,confirm,passed;
    private int face;
    private static final int HALL=0,LOCK=1,VAULT=2,CASE=3,TARGET=4,CELL=5,GUIDE=6;
    static void open(ServerPlayer p,BlockPos at,Entity actor){
        if(p.isSpectator()||!p.isAlive())return;
        var realm=Marches.ledger(p.server).realm;
        if(!MarketCommands.here(p,realm)){MarketCommands.say(p,"Суд работает в Средиземье.");return;}
        p.openMenu(new SimpleMenuProvider((id,inv,who)->new CourtMenu(id,p,realm,at,actor,new SimpleContainer(27)),
            Component.translatableWithFallback("marches.justice","Печати и правосудие")));
    }
    private CourtMenu(int id,ServerPlayer player,Realm r,BlockPos pos,Entity mob,SimpleContainer data){
        super(MenuType.GENERIC_9x3,id,player.getInventory(),data,3);
        p=player;realm=r;at=pos;actor=mob;this.data=data;
        c=r.citizen(p.getStringUUID());
        room=at==null?null:r.justice.at(at.asLong());
        var trip=actor==null?null:convoy(r,actor);
        Town place=room!=null?r.towns.get(room.town):trip!=null?r.towns.get(trip.from):
            mob==null?null:r.towns.get(tag(actor,"marches_town_"));
        town=place==null?district(p,r):place;
        page=c.law.seconds>0?CELL:room!=null?LOCK:actor!=null?TARGET:HALL;
        draw();
    }
    private void field(int i,String s){
        var item=new ItemStack(Items.PAPER);
        item.set(DataComponents.CUSTOM_NAME,Component.literal(s));
        data.setItem(i,item);
    }
    private void action(int id,String label,Runnable callback){
        field(8+id,label);actions[id]=callback;
    }
    private void heading(String name,String kind){
        field(0,name);field(1,town.name+"   ·   "+kind);
        field(17,c.coins+" серебра    ·    Отмычка "+c.law.picks+"/24");
    }
    private void draw(){
        data.clearContent();Arrays.fill(actions,null);
        var law=c.law;
        if(law.seconds>0)page=CELL;
        field(2,String.valueOf(page));
        try{
            switch(page){
                case CELL -> {
                    heading("Под стражей","Исполнение приговора");
                    field(3,"До освобождения · "+law.seconds+" с");
                    field(4,"Оставайтесь в пределах поста.");
                    field(5,"Срок идёт только в игре.");
                    field(6,"После освобождения штраф погашен.");
                }
                case HALL -> {
                    heading("Печати и правосудие","Городская управа");
                    int debt=law.debt(town.id);
                    field(3,law.status(town.id)+"   ·   Штраф "+debt);
                    field(4,"Доверие "+c.trust.getOrDefault(town.id,0)+"   ·   Фракция "+c.standing.getOrDefault(town.ruler,0));
                    field(5,"Всего долгов по розыску · "+law.total());
                    boolean near=market(p,realm,town);
                    field(6,near?"Приёмная открыта":"Для расчётов подойдите к рынку");
                    action(0,"Журнал дел",()->{entry=0;page=CASE;});
                    action(1,"Как играть",()->page=GUIDE);
                    if(near){
                        action(2,"Набор +8 · 6 серебра",()->{local();buyKit(c,town);note="Отмычка пополнена";});
                        if(debt>0){
                            action(3,"Заплатить "+debt,()->{local();pay(c,town);confirm=false;note="Дело закрыто";});
                            action(4,(confirm?"Подтвердить":"Сдаться")+" · "+sentence(debt)+" с",()->{
                                local();if(!confirm){confirm=true;note="Подтвердите заключение на посту";return;}
                                surrender(c,town,p.getX(),p.getY(),p.getZ());
                            });
                        }
                        var stack=p.getMainHandItem().copy();
                        if(!source(stack).isEmpty()){
                            field(6,"Краденое · "+stack.getHoverName().getString()+" ×"+stack.getCount());
                            action(5,"Скупщик · +"+value(stack)*stack.getCount(),()->note="Получено серебра · "+fence(p,c,realm,town,stack));
                        }
                    }
                }
                case GUIDE -> {
                    heading("Городские правила","Справочник");
                    field(3,"ПКМ по печати · повернуть диск к звезде");
                    field(4,"Shift + ПКМ без предмета · карман или обоз");
                    field(5,"Краденое в руке · скупщик у рынка");
                    field(6,"Своя дверь · /marches justice claim");
                    back();
                }
                case CASE -> {
                    heading("Журнал дел","Последние события");
                    int size=law.events.size();
                    if(size==0)field(3,"В книге пока нет записей");
                    else{
                        var record=law.events.get(size-1-entry);
                        var t=realm.towns.get(record.town());
                        field(3,(t==null?record.town():t.name)+"   ·   День "+(1+record.time()/24000));
                        field(4,record.detail());
                        var names=record.witnesses();
                        field(5,names.isEmpty()?"Без свидетелей":"Свидетели · "+names.getFirst()+(names.size()>1?" и ещё "+(names.size()-1):""));
                        field(6,"Начислено "+record.fine()+"   ·   Отношение −"+record.loss()+"   ·   Долг "+law.debt(record.town()));
                        if(entry+1<size)action(0,"Ранее",()->entry++);
                        if(entry>0)action(1,"Позже",()->entry--);
                        field(18,(entry+1)+" / "+size);
                    }
                    back();
                }
                case LOCK -> lock();
                case VAULT -> vault();
                case TARGET -> {
                    boolean raid=!tag(actor,"marches_trip_").isEmpty();
                    heading(raid?"Обоз в пути":"Ловкость рук",raid?"Налёт":"Карманная кража");
                    var trip=convoy(realm,actor);
                    field(3,actor.getName().getString());
                    field(4,raid&&trip!=null&&trip.good!=null?"Груз · "+trip.good.label+" ×"+trip.load+"   ·   Стража "+trip.guards:"Чужое имущество");
                    field(5,"d20 +"+stealth(c)+"   ·   Сложность "+difficulty(trip));
                    field(6,"При свидетелях · штраф "+(raid?Offence.RAID.price:Offence.POCKET.price));
                    if(face>0){field(16,String.valueOf(face));field(19,passed?"1":"0");}
                    else if(raid&&!cargo(trip)||actor.getTags().contains("marches_young"))field(6,"Охраняется · недоступно");
                    else action(0,raid?"Взять груз":"Украсть",()->{
                        var roll=steal(p,c,town,realm,actor);
                        face=roll.face();passed=roll.passed();note=roll.sum()+" · "+roll.outcome();
                    });
                    action(1,"Уйти",p::closeContainer);
                }
            }
        }catch(IllegalArgumentException ex){note=ex.getMessage();}
        field(7,note);
    }
    private void back(){action(5,"В управу",()->{page=HALL;confirm=false;});}
    private void local(){require(market(p,realm,town),"Подойдите к рынку.");}
    private void lock(){
        var use=Wards.use(p.level(),room,at);
        boolean door=use==Domain.Use.DOOR;
        var who=p.getStringUUID();
        var roll=room.attempts.get(who);
        boolean show=roll!=null&&!retry;
        long now=time(p);
        heading(door?"Печать комнаты":"Печать сундука","Уровень "+room.tier+"   ·   №"+room.id);
        field(14,String.valueOf(show?roll.angle():angle));
        field(15,String.valueOf(show?roll.target():room.target()));
        field(3,"Сложность "+room.dc()+"   ·   Ловкость и путь +"+c.fateBonus(Paths.Effect.LOCK));
        if(show){
            field(16,Integer.toString(roll.face()));field(19,roll.result().passed()?"1":"0");
            field(4,"Попытка "+roll.number()+"   ·   Износ −"+roll.wear());
            field(5,roll.result().sum()+"   ·   "+roll.result().outcome());
            if(roll.access(now)){
                field(6,"Печать снята · "+((roll.until()-now+19)/20)+" с");
                action(0,door?"Пройти":"Осмотреть",()->{
                    require(roll.access(time(p))&&room.attempts.get(who)==roll,"Время истекло.");
                    if(door){
                        var state=p.level().getBlockState(BlockPos.of(room.door));
                        if(!state.getValue(net.minecraft.world.level.block.DoorBlock.OPEN))
                            crime(p,c,town,Offence.ENTRY,"№"+room.id,null);
                        Wards.toggle(p,room);p.closeContainer();
                    }else page=VAULT;
                });
            }else{
                field(6,roll.result().passed()?"Печать восстановлена":"Результат записан");
                action(0,"Новая попытка",()->{
                    require(c.pickAgain<=time(p),"Подождите ещё "+((c.pickAgain-time(p)+19)/20)+" с");
                    retry=true;angle=0;
                });
            }
        }else{
            long sequence=room.sequence;
            field(4,"Совместите стрелку с золотой звездой");
            int mod=room.accuracy(angle);
            field(5,"Поворот "+angle*30+"°   ·   Бонус "+(mod>=0?"+":"")+mod);
            field(6,"Износ "+(angle==room.target()?1:2)+"   ·   При свидетелях штраф "+Offence.TAMPER.price);
            action(0,"− 30°",()->angle=(angle+11)%12);
            action(1,"+ 30°",()->angle=(angle+1)%12);
            action(2,"Повернуть · d20",()->{
                room.turn(c,who,time(p),angle,p.getRandom().nextInt(20)+1,sequence);
                retry=false;crime(p,c,town,Offence.TAMPER,"№"+room.id,null);
            });
        }
        if(door)action(3,"Снять на сутки · "+room.price(),()->{
            room.lease(c,who,town,time(p));p.closeContainer();
            MarketCommands.say(p,"Аренда на сутки · дверь и кровать доступны.");
        });
        action(5,"Уйти",p::closeContainer);
    }
    private void vault(){
        heading("Городской сундук","Чужое имущество");
        authorize();
        var inv=storage(p,room);
        slot=next(inv,Math.max(0,slot));
        if(slot<0)field(3,"Сундук пуст");
        else{
            var stack=inv.getItem(slot).copy();int k=slot;
            field(3,stack.getHoverName().getString()+" ×"+stack.getCount());
            field(4,"Ячейка "+(slot+1)+" из "+inv.getContainerSize());
            field(5,"Вещь получит отметку города");
            field(6,"При свидетелях · штраф "+Offence.THEFT.price);
            data.setItem(20,stack);
            action(0,"Следующая вещь",()->slot=next(inv,k+1));
            action(1,"Украсть одну",()->{
                authorize();take(p,c,town,storage(p,room),k,stack);
                note="Взято · "+stack.getHoverName().getString();
            });
        }
        action(5,"Закрыть",p::closeContainer);
    }
    private void authorize(){
        var result=room.attempts.get(p.getStringUUID());
        require(result!=null&&result.access(time(p)),"Срок доступа истёк.");
    }
    @Override public boolean stillValid(Player player){
        return player==p&&p.isAlive()&&!p.isSpectator()&&MarketCommands.here(p,realm)
            &&(at==null||at.distToCenterSqr(p.position())<=36&&realm.justice.at(at.asLong())==room&&room.civic())
            &&(actor==null||actor.isAlive()&&actor.level()==p.level()&&actor.distanceToSqr(p)<=25&&p.hasLineOfSight(actor));
    }
    @Override public void broadcastChanges(){
        if(p!=null&&p.tickCount%20==0&&(page==CELL||page==LOCK||page==VAULT))draw();
        super.broadcastChanges();
    }
    @Override public boolean clickMenuButton(Player player,int button){
        if(!stillValid(player)||p.containerMenu!=this||c.law.seconds>0||button<0||button>=actions.length||actions[button]==null)return false;
        note="";
        try{
            if(at!=null)Wards.use(p.level(),room,at);
            actions[button].run();
            Marches.ledger(p.server).setDirty();
        }catch(IllegalArgumentException ex){note=ex.getMessage();}
        if(p.containerMenu==this){draw();sendAllDataToRemote();}
        return true;
    }
    @Override public ItemStack quickMoveStack(Player p,int n){return ItemStack.EMPTY;}
    @Override public void clicked(int n,int b,ClickType type,Player p){}
}
