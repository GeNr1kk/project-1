package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Realm.*;

/** Saved in the world ledger. Times are game ticks, except detention which only counts online seconds. */
final class Justice {
    enum Offence {
        TAMPER("Попытка взлома",6,1), ENTRY("Проникновение",12,2),
        THEFT("Кража из сундука",18,3), POCKET("Карманная кража",14,2), RAID("Налёт на караван",32,5);
        final String name;
        final int price,loss;
        Offence(String name,int price,int loss){this.name=name;this.price=price;this.loss=loss;}
    }
    record Incident(long time,String town,String faction,String detail,List<String> witnesses,int fine,int loss){}
    record Attempt(long number,int angle,int target,int face,int bonus,int dc,int wear,long retry,long until){
        Check result(){return new Check(face,bonus,dc);}
        boolean access(long now){return result().passed()&&now<until;}
    }
    static final class Record {
        Map<String,Integer> fines=new LinkedHashMap<>();
        List<Incident> events=new ArrayList<>();
        int picks,seconds;
        double x,y,z;
        String court="";
        long nextTheft;
        long selected;
        int debt(String town){return fines.getOrDefault(town,0);}
        int total(){return fines.values().stream().mapToInt(Integer::intValue).sum();}
        String status(String town){
            int f=debt(town);
            return f==0?"Нет розыска":f<20?"Подозрение":f<50?"Розыск":"Особый розыск";
        }
    }
    static final class Room {
        long id,door,chest,second,bed;
        String owner="",town="",doorType="",chestType="",bedType="";
        String token=UUID.randomUUID().toString();
        int tier;
        long sequence;
        Map<String,Long> rent=new HashMap<>();
        Map<String,Attempt> attempts=new HashMap<>();
        boolean civic(){return owner.isEmpty();}
        int price(){return 4+tier*4;}
        int dc(){return 8+4*tier;}
        void rotate(){
            token=UUID.randomUUID().toString();
            attempts.clear();
            sequence++;
        }
        boolean allowed(String actor,Domain.Use use,Plot lot,boolean key,long now){
            if(!civic()&&actor.equals(owner))return true;
            if(use==Domain.Use.DOOR&&key)return true;
            if(civic())return use!=Domain.Use.BUILD&&use!=Domain.Use.STORAGE&&rent.getOrDefault(actor,0L)>now;
            return lot!=null&&Domain.permits(lot,actor,use);
        }
        void lease(Citizen c,String actor,Town t,long now){
            require(civic()&&door!=0&&town.equals(t.id),"Сдаётся только городская комната.");
            require(rent.getOrDefault(actor,0L)<=now,"Аренда уже оплачена.");
            require(c.coins>=price(),"Недостаточно серебра.");
            rent.entrySet().removeIf(e->e.getValue()<=now);
            require(rent.isEmpty(),"Здесь уже живёт другой постоялец.");
            c.coins-=price();t.treasury+=price();rent.put(actor,now+24000);
        }
        int target(){return Math.floorMod(Objects.hash(token,sequence),12);}
        int accuracy(int angle){
            int d=Math.abs(angle-target());
            return switch(Math.min(d,12-d)){case 0->4;case 1->2;case 2->0;default->-3;};
        }
        Attempt turn(Citizen c,String actor,long now,int angle,int face,long expected){
            require(civic()&&expected==sequence,"Замок изменился. Осмотрите его заново.");
            require(angle>=0&&angle<12&&face>=1&&face<=20,"Недопустимый ход.");
            var last=attempts.get(actor);
            require(last==null||!last.access(now),"Печать уже снята.");
            require(c.pickAgain<=now,"Дождитесь следующей попытки.");
            int wear=angle==target()?1:2;
            require(c.law.picks>=wear,"Отмычка изношена. Купите набор в суде.");
            int mod=c.fateBonus(Paths.Effect.LOCK)+accuracy(angle);
            c.law.picks-=wear;
            c.pickAgain=now+Math.max(20,100+20*c.hero.paths.points(Paths.Effect.LOCK_TIME));
            var a=new Attempt(sequence+1,angle,target(),face,mod,dc(),wear,c.pickAgain,now+600);
            sequence++;
            attempts.put(actor,a);
            return a;
        }
    }
    long serial;
    Map<Long,Room> rooms=new HashMap<>();
    Map<Long,Long> index=new HashMap<>();
    Map<Long,Long> closing=new HashMap<>();
    Map<String,Long> emptyPockets=new HashMap<>();
    Room at(long pos){return rooms.get(index.get(pos));}
    void attach(Room room,long... coords){
        for(long pos:coords)require(pos!=0&&!index.containsKey(pos),"Место уже зарегистрировано.");
        if(room.id==0){room.id=++serial;rooms.put(room.id,room);}
        for(long pos:coords)index.put(pos,room.id);
    }
    void release(Room room){
        index.values().removeIf(v->v==room.id);
        rooms.remove(room.id);
        closing.remove(room.id);
        room.rotate();
    }
    static void buyKit(Citizen c,Town t){
        require(c.coins>=6&&c.law.picks<=16,"Нужно 6 серебра и место для 8 делений.");
        c.coins-=6;t.treasury+=6;c.law.picks+=8;
    }
    static void record(Citizen c,Town t,Offence type,String detail,List<String> seen,long now){
        int fine=seen.isEmpty()?0:type.price,loss=seen.isEmpty()?0:type.loss;
        if(fine>0){
            c.law.fines.merge(t.id,fine,(a,b)->Math.min(1000000,a+b));
            c.credit(t,-loss);
        }
        String text=type.name+(detail.isEmpty()?"":" · "+detail);
        append(c.law.events,new Incident(now,t.id,t.ruler,text,List.copyOf(seen),fine,loss),32);
        c.note(t.name+" · "+text+(fine==0?" · без свидетелей":" · штраф "+fine));
    }
    static void pay(Citizen c,Town t){
        int n=c.law.debt(t.id);
        require(n>0&&c.law.seconds==0,"Нет неоплаченного дела.");
        require(c.coins>=n,"Недостаточно серебра. Можно отбыть срок.");
        c.coins-=n;t.treasury+=n;c.law.fines.remove(t.id);
        c.note("Штраф уплачен · "+t.name+" · "+n);
    }
    static int sentence(int debt){return Math.clamp(debt*2,20,120);}
    static void surrender(Citizen c,Town t,double x,double y,double z){
        var law=c.law;
        require(law.seconds==0&&law.debt(t.id)>0,"Нет дела для суда.");
        law.seconds=sentence(law.debt(t.id));law.court=t.id;
        law.x=x;law.y=y;law.z=z;
        law.fines.remove(t.id);
        c.note("Принят приговор · "+t.name+" · "+law.seconds+" с");
    }
    static boolean serve(Record r){
        if(r.seconds<=0||--r.seconds!=0)return false;
        r.court="";return true;
    }
}
