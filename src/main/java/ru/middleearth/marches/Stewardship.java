package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Realm.*;

/** One settlement ledger per founded village. Dates use the economy clock, including unloaded chunks. */
final class Stewardship {
    enum Project {
        FIELDS("Общинные поля",90,3,"Собирайте до 3 зерна в день. Нужен управляющий."),
        GRANARY("Зернохранилище",75,2,"Амбар вмещает 90 зерна. Заготовка полей растёт до 4 в день."),
        WATCH("Сторожевой пост",120,4,"Дружина принимает ещё двух стражей. Дозор снижает волнения."),
        HALL("Дом собраний",150,5,"Управляющий берётся за вторую мастерскую в день.");
        final String title,benefit;final int price,days;
        Project(String title,int price,int days,String benefit){
            this.title=title;this.price=price;this.days=days;this.benefit=benefit;
        }
    }
    /** Sites belong to the existing settlement ledger. Positions use block coordinates. */
    static final class Site {
        int x,y,z,turn,phase,worked=-1,lastYield,visits;
        String lastWorker="",issue="";
        transient long retry;
        transient String assigned="";
        transient long lease;
        Site(int x,int y,int z,int turn){this.x=x;this.y=y;this.z=z;this.turn=turn;}
        boolean overlaps(int cx,int cz,int margin){
            return Math.abs(x-cx)<=margin&&Math.abs(z-cz)<=margin;
        }
    }
    Map<Project,Site> sites=new EnumMap<>(Project.class);
    // -1 until Millénaire has reconciled an older settlement.
    int mouths=-1;
    int rations(Town t){
        int people=mouths<0?t.visitors.size():mouths;
        return people==0&&mouths==0?0:Math.clamp((people+5)/6,1,2);
    }
    int inspected=-1,recovered=-1;
    String inspector="";
    transient long nextInspection;
    transient boolean attended;
    boolean served(Project job,int day){
        var site=sites.get(job);
        return site==null||!attended||site.worked==day;
    }
    boolean supervised(int day){
        return !attended||sites.isEmpty()||inspected==day&&inspector.equals(steward);
    }
    boolean reserved(int x,int z,int radius){
        for(var site:sites.values())if(site.overlaps(x,z,radius+5))return true;
        return false;
    }
    boolean readyForNextPhase(){
        if(project==null)return false;
        var site=sites.get(project);
        return site==null||site.phase>project.days-remaining;
    }
    record Day(int date,int tax,int purchases,int wages,int harvest,int shifts,int bread,int treasury,int sales,int served,int need){}
    Set<Project> built=EnumSet.noneOf(Project.class);
    List<Day> history=new ArrayList<>();
    Project project;
    int remaining,cursor;
    String steward="",report="Выберите жителя для управления хозяйством";
    boolean shifts,sell,importFood;
    int salesToday;
    static final int WALLET_RESERVE=10, UNSOLD_LIMIT=4;
    int marketReserve(){
        // Once development starts, avoid spending the remaining building budget on buybacks.
        int reserve=Domain.RESERVE+14;
        if(project!=null||!built.isEmpty())for(var next:Project.values())
            if(next!=project&&!built.contains(next))reserve+=next.price;
        return reserve;
    }
    int capacity(){return built.contains(Project.GRANARY)?90:60;}
    int guardLimit(){return built.contains(Project.WATCH)?6:4;}
    String rank(){return switch(built.size()){case 0->"Деревня";case 1,2->"Село";case 3->"Посад";default->"Городок";};}
    static boolean eligible(Resident a){return a.councilAdult&&!a.minor()&&a.employer.isEmpty()&&!a.id.isBlank();}
    Resident officer(Town t){
        if(steward.isEmpty())return null;
        for(var a:t.visitors)if(steward.equals(a.id)&&eligible(a))return a;
        return null;
    }
    void appoint(Realm r,Citizen owner,String id){
        var t=Domain.seat(r,owner);
        require(this==t.estate,"Владение сменилось.");
        if(!id.isEmpty())require(t.visitors.stream().anyMatch(a->a.id.equals(id)&&eligible(a)),"Житель недоступен. Обновите список.");
        steward=id;inspected=-1;nextInspection=0;shifts=false;sell=false;
        report=id.isEmpty()?"Дела переданы основателю":"Приступит при следующем сборе";
        owner.note(t.name+" · "+(id.isEmpty()?report:"Управляющий · "+officer(t).name));
    }
    String blocked(Town t,Project next){
        if(built.contains(next))return "Уже построено";
        if(project!=null)return "Завершите работы · "+project.title;
        if(next==Project.GRANARY&&!built.contains(Project.FIELDS))return "Сначала разбейте поля";
        if(next==Project.HALL&&built.size()<2)return "Нужны две другие постройки";
        int missing=next.price+Domain.RESERVE-t.treasury;
        return missing>0?"В казну нужно ещё "+missing:"";
    }
    void start(Realm r,Citizen owner,Project next){
        var t=Domain.seat(r,owner);require(this==t.estate,"Владение сменилось.");
        var reason=blocked(t,next);require(reason.isEmpty(),reason);
        t.treasury-=next.price;project=next;remaining=next.days;
        owner.note(t.name+" · "+next.title+" · выделено "+next.price+" серебра.");
    }
    int work(Town t,Citizen c){
        if(!shifts||c.coins<=WALLET_RESERVE||c.plots.isEmpty())return 0;
        int n=c.plots.size(),done=0,limit=built.contains(Project.HALL)&&served(Project.HALL,t.levyDay)?2:1;
        for(int i=0;i<n&&done<limit&&c.coins>WALLET_RESERVE;i++){
            var lot=c.plots.get(Math.floorMod(cursor++,n));
            if(!t.id.equals(lot.town)||lot.trade==null||lot.trade.output==null||lot.manager||!lot.worker.isEmpty())continue;
            Good output=lot.trade.output;
            int before=lot.get(output);
            int batch=lot.trade==Trade.MILL&&lot.watermill?3:2;
            int estimate=t.quote(output,0,false,t.levyDay*24)*batch;
            int reserve=marketReserve();
            if(output!=Good.BREAD&&t.publicGrain<6&&t.get(Good.BREAD)<2*rations(t))reserve+=30;
            boolean buyer=sell&&t.get(output)<16&&t.treasury>=reserve+1+estimate
                &&c.coins<=Integer.MAX_VALUE-estimate;
            if(sell&&!buyer&&before+batch>UNSOLD_LIMIT)continue;
            if(before+batch>60||!WorldEconomy.produce(c,lot,t))continue;
            done++;
            // Only today's output can be delivered, never old stock reserved for a contract.
            if(!buyer)continue;
            int units=lot.get(output)-before;
            int price=t.quote(output,0,false,t.levyDay*24)*units;
            if(t.treasury<reserve+1+price||c.coins>Integer.MAX_VALUE-price)continue;
            lot.add(output,-units);t.add(output,units);
            c.coins+=price;t.treasury-=price;salesToday+=price;
        }
        return done;
    }
    void dawn(Town t,Citizen c,int day){
        if(readyForNextPhase()&&--remaining<=0){
            built.add(project);c.note(t.name+" · завершено · "+project.title);project=null;remaining=0;
        }
        int harvest=0,done=0,wage=0,need=0,served=0;
        salesToday=0;
        var officer=officer(t);
        if(officer==null){
            if(!steward.isEmpty()){steward="";shifts=false;sell=false;c.note(t.name+" · нужен новый управляющий");}
            report="Нет управляющего";
        }else if(!supervised(day))report="Управляющий не дошёл до места обхода";
        else if(t.treasury<=Domain.RESERVE)report="Работа приостановлена · пополните казну";
        else{
            if(built.contains(Project.FIELDS)&&served(Project.FIELDS,day)){
                int collected=built.contains(Project.GRANARY)&&served(Project.GRANARY,day)?4:3;
                if(attended&&sites.containsKey(Project.FIELDS))collected=Math.min(collected,sites.get(Project.FIELDS).lastYield);
                harvest=Math.clamp(capacity()-t.publicGrain,0,collected);
            }
            t.publicGrain+=harvest;
            done=work(t,c);
            if(harvest+done>0){
                wage=1;t.treasury--;report=officer.name+" · зерно +"+harvest+" · смен "+done;
            }else report=shifts?"Проверьте запасы и кошелёк":"Нет работы · жалованье не списано";
        }
        if(built.contains(Project.WATCH)&&served(Project.WATCH,day)&&t.civicGuard>0)t.unrest=Math.max(0,t.unrest-1);
        Domain.budget(t);
        int baked=0;
        int portions=rations(t);
        if((!built.contains(Project.GRANARY)||served(Project.GRANARY,day))&&t.publicGrain>=3&&t.get(Good.BREAD)<=58
                &&(built.isEmpty()||portions>0)){
            // Replenish a depleted pantry after an interruption. Both batches consume real grain.
            int batches=built.contains(Project.GRANARY)&&t.get(Good.BREAD)<2*portions&&t.publicGrain>=6?2:1;
            t.publicGrain-=3*batches;baked=2*batches;t.add(Good.BREAD,baked);t.unrest=Math.max(0,t.unrest-1);
        }
        // Only developed villages support a daily communal meal; older towns retain their stock.
        if(!built.isEmpty()){
            need=portions;
            served=Math.min(need,t.get(Good.BREAD));
            t.add(Good.BREAD,-served);
            if(served<need)t.unrest=Math.min(100,t.unrest+1);
        }
        history.addFirst(new Day(day,t.lastLevy,t.lastCouncilSpend,wage,harvest,done,baked,t.treasury,salesToday,served,need));
        if(history.size()>28)history.removeLast();
    }
}
