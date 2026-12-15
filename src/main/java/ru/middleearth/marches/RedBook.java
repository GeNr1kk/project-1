package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Realm.Good.*;

/** Persistent quest state. The world clock is monotonic game time, independent of sleep. */
final class RedBook {
    static final long DAY=24000;
    static final int RESERVE=12;
    static final List<Good> SUPPLIES=List.of(GRAIN,BREAD,WOOD,STONE,ORE,TOOLS,WOOL,LEATHER);
    static final List<Good> WORK=List.of(WOOD,STONE,BREAD);
    static final int[] QUOTA={12,16,8};
    enum Task {
        ROADS("Чернила картографа","Картограф просит сверить дорожные знаки. Откройте два новых места в Средиземье.",2,65,95),
        TRADE("Верные весы","Караванщик ищет опытного приказчика. Проведите три сделки с торговым опытом с интервалом в минуту.",3,38,75),
        MAGIC("Свет в тумане","Хранитель переправы записывает приметы колдовства. Успешно примените четыре заклинания.",4,44,90),
        HUNT("Ночная стража","Караульные не успевают сменить дозор. Победите пять враждебных существ в Средиземье.",5,60,105);
        final String title,details;
        final int goal,pay,xp;
        Task(String title,String details,int goal,int pay,int xp){
            this.title=title;this.details=details;this.goal=goal;this.pay=pay;this.xp=xp;
        }
    }
    static final class Pages {
        Map<Task,Integer> tasks=new EnumMap<>(Task.class);
        Set<Task> paid=new HashSet<>();
        void start(Citizen c,Task task){
            require(tasks.putIfAbsent(task,0)==null,"Поручение уже записано.");
            log(c,task.title+" · Принимаю поручение.");
        }
        boolean event(Citizen c,Task task){
            int n=tasks.getOrDefault(task,-1);
            if(n<0||n>=task.goal)return false;
            tasks.put(task,n+1);
            if(n+1==task.goal)log(c,task.title+" · Пора вернуться на рынок.");
            return true;
        }
        void collect(Citizen c,Task task){
            require(tasks.getOrDefault(task,-1)==task.goal&&!paid.contains(task),"Проверка условий не пройдена.");
            c.coins=Math.addExact(c.coins,task.pay);
            paid.add(task);
            log(c,task.title+" · Получено "+task.pay+" серебра.");
        }
        long journey,invite;
        String pin="";
        Order order;
        int deliveries;
        List<String> history=new ArrayList<>();
        void log(Citizen c,String text){
            append(history,text,64);
            c.note(text);
        }
    }
    record Order(String town,Good good,int count) {
        int pay(){return count*(good.base+3);}
    }
    record Site(int x,int y,int z){
        boolean near(double a,double b,double d){
            return Math.hypot(a-x-.5,d-z-.5)<=6&&Math.abs(b-y)<=5;
        }
        String address(){return "X "+x+"   Y "+y+"   Z "+z;}
    }
    enum Stage { TRAIL, WRECK, CHOICE, RETURN, CLOSED, FAILED }
    static final class Journey {
        long id,deadline;
        String town,leader;
        Site trail,wreck;
        Stage stage=Stage.TRAIL;
        Map<String,String> members=new LinkedHashMap<>();
        Set<String> helped=new HashSet<>(),paid=new HashSet<>();
        boolean mercy,secret;
        Site target(){return stage==Stage.TRAIL?trail:stage==Stage.WRECK||stage==Stage.CHOICE?wreck:null;}
        boolean active(){return stage!=Stage.CLOSED&&stage!=Stage.FAILED;}
        int silver(){return (mercy?55:95)+(secret?15:0);}
        int xp(){return mercy?165:120;}
        String ending(){return mercy?"Хлеб для беженцев":"Печать торгового дома";}
    }
    static final class Project {
        int step,progress;
        Map<String,Integer> contributions=new HashMap<>();
        Set<String> paid=new HashSet<>();
        boolean done(){return step==WORK.size();}
        int remaining(){return QUOTA[step]-progress;}
        int pay(String id){return 25+contributions.getOrDefault(id,0)*2;}
    }
    long serial;
    Map<Long,Journey> journeys=new HashMap<>();
    Map<String,Project> projects=new LinkedHashMap<>();
    Map<String,Long> restock=new HashMap<>();
    private transient TreeMap<Long,List<Long>> deadlines;

    Journey of(Citizen c){return journeys.get(c.pages.journey);}
    private void schedule(Journey j){
        deadlines.computeIfAbsent(j.deadline,k->new ArrayList<>()).add(j.id);
    }
    boolean expire(Realm r,long now){
        if(deadlines==null){
            deadlines=new TreeMap<>();
            for(var j:journeys.values())if(j.active())schedule(j);
        }
        boolean changed=false;
        while(!deadlines.isEmpty()&&deadlines.firstKey()<=now){
            for(long id:deadlines.pollFirstEntry().getValue()){
                var j=journeys.get(id);
                if(j==null||!j.active())continue;
                j.stage=Stage.FAILED;
                var t=r.towns.get(j.town);
                for(String uuid:j.members.keySet()){
                    var c=r.citizen(uuid);
                    if(c.pages.pin.equals("story"))c.pages.pin="";
                    c.credit(t,-2);
                    c.pages.log(c,t.name+" · Срок истёк. Обоз ушёл без нас. Доверие снизилось.");
                }
                r.report(t.name+" · Поиски обоза прекращены.");
                changed=true;
            }
        }
        return changed;
    }
    private void enroll(Citizen c,Journey j,String id,String name){
        var old=of(c);
        require(old==null||old.stage==Stage.FAILED,"У вас уже есть история об обозе.");
        if(old!=null){
            old.members.remove(id);
            if(old.members.isEmpty())journeys.remove(old.id);
        }
        c.pages.journey=j.id;
        c.pages.invite=0;
        c.pages.pin="story";
        j.members.put(id,name);
        c.pages.log(c,"Пропавший обоз · Принимаю поручение возницы.");
    }
    Journey begin(Realm r,String id,String name,Town town,long now,Site a,Site b){
        expire(r,now);
        var j=new Journey();
        j.id=serial+1;j.town=town.id;j.leader=id;j.deadline=now+DAY;
        j.trail=a;j.wreck=b;
        enroll(r.citizen(id),j,id,name);
        serial=j.id;journeys.put(j.id,j);schedule(j);
        return j;
    }
    void invite(Citizen from,String leader,Citizen other){
        var j=of(from);
        require(j!=null&&leader.equals(j.leader)&&j.stage==Stage.TRAIL,"Приглашает ведущий до первого следа.");
        require(of(other)==null||of(other).stage==Stage.FAILED,"Этот герой уже взял поручение.");
        other.pages.invite=j.id;
    }
    void join(Realm r,String id,String name,Town t,long expected,long now){
        expire(r,now);
        var c=r.citizen(id);
        var j=journeys.get(c.pages.invite);
        require(j!=null&&j.id==expected&&j.stage==Stage.TRAIL&&j.town.equals(t.id),"Встреча недоступна. Проверьте рынок и этап.");
        require(j.members.size()<15,"В отряде уже 15 путников.");
        enroll(c,j,id,name);
    }
    static boolean insight(Citizen c){
        return c.hero.score(c.race,Hero.Stat.WISDOM)>=12||
            c.history.title==Chronicle.Title.EXPLORER&&c.history.unlocked(Chronicle.Title.EXPLORER);
    }
    private void announce(Realm r,Journey j,String text){
        for(String id:j.members.keySet()){
            var c=r.citizen(id);
            c.pages.log(c,text);
        }
    }
    void assist(Realm r,Journey j,String id,long now,double x,double y,double z){
        expire(r,now);
        require(j.target()!=null&&j.target().near(x,y,z),"Подойдите к месту поисков.");
        require(j.members.containsKey(id)&&j.helped.add(id),"Участие уже отмечено.");
        var c=r.citizen(id);
        c.pages.log(c,"Обоз · Я обследовал обочину вместе с отрядом.");
    }
    void inspect(Realm r,Journey j,String id,Stage expected,long now,double x,double y,double z,boolean special){
        expire(r,now);
        require(j.stage==expected&&j.target()!=null&&j.members.containsKey(id),"Этап изменился. Обновите страницу.");
        require(j.target().near(x,y,z),"Подойдите ближе к отметке.");
        switch(expected){
            case TRAIL -> {
                j.stage=Stage.WRECK;
                announce(r,j,"На колее видны следы волока. Возница свернул с дороги.");
            }
            case WRECK -> {
                require(!special||insight(r.citizen(id)),"Нужна Мудрость 12 или титул «Землепроходец».");
                j.secret=special;j.stage=Stage.CHOICE;
                announce(r,j,special?"Нашли под сиденьем долговую расписку. Купец обещал доплату.":"Печать цела, но за телегой укрылись голодные семьи.");
            }
            case CHOICE -> {
                j.mercy=special;j.stage=Stage.RETURN;
                announce(r,j,j.ending()+" · Решение принято. Нужно вернуться на рынок.");
            }
            default -> throw new IllegalArgumentException("Поиски окончены.");
        }
        j.helped.add(id);
    }
    void conclude(Realm r,Journey j,String id,Town t,long now){
        expire(r,now);
        require(j.stage==Stage.RETURN&&j.members.containsKey(id)&&j.town.equals(t.id),"Вернитесь к заказчику.");
        if(j.mercy)t.guards+=1;
        else t.add(BREAD,16);
        j.helped.add(id);
        j.stage=Stage.CLOSED;
        String news=t.name+" · "+(j.mercy?"Семьи спасены. Возница вступил в дозор.":"На склад доставлено 16 хлебов.");
        r.report(news);announce(r,j,news);
    }
    void claim(Citizen c,String id,Town t){
        var j=of(c);
        require(j!=null&&j.stage==Stage.CLOSED&&j.town.equals(t.id)&&j.helped.contains(id)&&!j.paid.contains(id),
            "Награда уже получена или нет личного вклада.");
        c.coins=Math.addExact(c.coins,j.silver());
        j.paid.add(id);c.credit(t,j.mercy?6:2);
        c.pages.log(c,j.ending()+" · Выплачено "+j.silver()+" серебра.");
        if(c.pages.pin.equals("story"))c.pages.pin="";
    }
    long ready(Town t,Good g){return restock.getOrDefault(t.id+"/"+g,0L);}
    Order offer(Town t,Good g,long now){
        int need=RESERVE-t.get(g);
        return !SUPPLIES.contains(g)||need<=0||now<ready(t,g)?null:new Order(t.id,g,Math.min(6,need));
    }
    void accept(Citizen c,Town t,Order o,long now){
        require(c.pages.order==null&&o.equals(offer(t,o.good,now)),"Список изменился или уже есть заказ.");
        c.pages.order=o;c.pages.pin="order";
        c.pages.log(c,t.name+" · Заказ на поставку. "+o.good.label+" × "+o.count);
    }
    void supply(Citizen c,Town t,Order o,long now,Runnable take){
        require(o.equals(c.pages.order)&&o.equals(offer(t,o.good,now)),"Потребность изменилась. Снимите заказ и проверьте доску.");
        int coins=Math.addExact(c.coins,o.pay());
        take.run();
        t.add(o.good,o.count);
        restock.put(t.id+"/"+o.good,now+DAY);
        c.coins=coins;c.credit(t,1);c.pages.deliveries++;c.pages.order=null;
        if(c.guild.member)c.guild.reputation++;
        if(c.pages.pin.equals("order"))c.pages.pin="";
        c.pages.log(c,t.name+" · "+o.good.label+" × "+o.count+" доставлено. Получено "+o.pay()+" серебра.");
    }
    void contribute(Realm r,Town t,String id,int step,int amount,Runnable take){
        var w=projects.getOrDefault(t.id,new Project());
        require(!w.done()&&step==w.step&&amount>0&&amount<=w.remaining(),"Община уже получила эти припасы.");
        take.run();
        projects.put(t.id,w);
        w.progress+=amount;w.contributions.merge(id,amount,Integer::sum);
        var c=r.citizen(id);
        c.pages.log(c,t.name+" · Передано на заставу. "+WORK.get(step).label+" × "+amount);
        if(w.remaining()==0){
            w.step++;w.progress=0;
            if(w.done()){
                t.guards+=2;
                r.report(t.name+" · Снаряжён дорожный дозор. На службу вышли два стража.");
            }
        }
    }
    void settle(Citizen c,Town t,String id){
        var w=projects.get(t.id);
        require(w!=null&&w.done()&&w.contributions.containsKey(id)&&!w.paid.contains(id),"Нет выплаты за дозор.");
        c.coins=Math.addExact(c.coins,w.pay(id));w.paid.add(id);c.credit(t,3);
        c.pages.log(c,t.name+" · Дозор. Получено "+w.pay(id)+" серебра.");
    }
}
