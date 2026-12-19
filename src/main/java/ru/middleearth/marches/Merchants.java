package ru.middleearth.marches;

import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Realm.Good.*;

final class Merchants {
    boolean member;
    String trial="";
    int reputation;
    int rank(){return !member?0:reputation>=6?3:reputation>=3?2:1;}
    String title(){return switch(rank()){
        case 3 -> "Старшина";case 2 -> "Купец";case 1 -> "Ученик";
        default -> trial.isEmpty()?"Вне гильдии":"Испытание";
    };}
    int discount(Citizen c,Town t){
        return member&&c.trust.getOrDefault(t.id,0)>=0?rank():0;
    }
    void apply(Citizen c,Town t){
        require(!member&&trial.isEmpty(),"Испытание уже начато.");
        trial=t.id;c.note("Торговый дом · "+t.name+" ждёт четыре кожи для переплётов.");
    }
    void enter(Citizen c,Town t,Runnable take){
        require(!member&&t.id.equals(trial),"Вернитесь на рынок выдачи.");
        Math.addExact(t.get(LEATHER),4);
        take.run();t.add(LEATHER,4);
        member=true;trial="";
        c.note("Гильдия торговцев · "+title()+".");
    }
    void leave(Citizen c){
        require(member,"Вы не состоите в гильдии.");
        member=false;c.note("Я покинул торговый дом. Скидки отозваны.");
    }
    record Request(String town,int day,int number,int amount,int pay){}
    Request offer(Citizen c,Town t,int hour){
        int day=hour/24;
        int n=t.guildDay==day?t.guildCount:0;
        int stock=t.get(GRAIN);
        int trust=c.trust.getOrDefault(t.id,0);
        if(hour<t.guildClosedUntil||!member||trust<0||stock>=24||n>=2||t.harvest>=0&&stock>=12)return null;
        if(n==1&&trust<2)return null;
        int amount=Math.min(24-stock,trust>=5?12:8);
        return new Request(t.id,day,n,amount,amount*(8+rank()));
    }
    void deliver(Citizen c,Town t,int hour,Request q,Runnable take){
        require(q!=null&&q.equals(offer(c,t,hour)),"Потребность изменилась. Обновите список.");
        int coins=Math.addExact(c.coins,q.pay);
        take.run();
        t.add(GRAIN,q.amount);
        t.guildDay=q.day;t.guildCount=q.number+1;
        c.coins=coins;c.credit(t,2);reputation+=2;
        c.note("Зерновой резерв · "+t.name+" получил "+q.amount+" пшеницы. "+title()+" · "+q.pay+" серебра.");
    }
}
