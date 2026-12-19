package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Craft.*;
import static ru.middleearth.marches.Realm.*;

final class Cellar {
    enum Drink {
        ALE("Эль Зелёного Дракона","Сытость",0,13,25,goods(Good.GRAIN,4),goods(Good.FLOUR,1)),
        CIDER("Сидр Бри","Скорость",0,10,28,part("apple","яблоко",4),part("sugar","сахар",1)),
        MEAD("Мёд Беорнингов","Восстановление",1,19,42,part("honeycomb","соты",3),part("sweet_berries","ягоды",3)),
        WINE("Вино Дорвиниона","Ночное зрение",1,21,48,part("sweet_berries","ягоды",8),part("sugar","сахар",2)),
        STOUT("Портер Эребора","Спешка",2,27,58,goods(Good.GRAIN,6),part("cocoa_beans","какао",2),goods(Good.BREAD,1)),
        CORDIAL("Наливка Итилиэна","Сопротивление",2,32,66,part("glow_berries","светящиеся ягоды",5),part("apple","яблоко",3),part("honeycomb","соты",2));
        final String label,benefit;
        final int rank,strength,seconds;
        final List<Part> ingredients;
        Drink(String label,String benefit,int rank,int strength,int seconds,Part... ingredients){
            this.label=label;this.benefit=benefit;this.rank=rank;this.strength=strength;this.seconds=seconds;
            this.ingredients=List.of(ingredients);
        }
        String id(){return "vintage_"+name().toLowerCase(Locale.ROOT);}
        int duration(int grade){return (this==ALE?1:this==MEAD?4:this==CORDIAL?10:25)*(100+grade*25)/100;}
    }
    record Cask(Drink drink,int x,int y,int z,long ready,long mature,long reserve,int bonus,int amount){
        int grade(long now){return now<ready?-1:Math.min(2,bonus+(now>=reserve?2:now>=mature?1:0));}
        long next(long now){return now<ready?ready:grade(now)==2?0:now<mature?mature:reserve;}
    }
    List<Cask> batches=new ArrayList<>();
    int bottled,load;
    long lastDrink,hangover;
    int rank(){return bottled>=6?2:bottled>=2?1:0;}
    String style="";
    void choose(String choice){
        require(rank()==2&&batches.isEmpty(),"Освободите погреб мастера.");
        require(choice.equals("Дегустатор")||choice.equals("Бочар"),"Неизвестная школа.");
        style=choice;
    }
    Cask plan(Drink drink,int x,int y,int z,long now){
        require(drink.rank<=rank(),"Нужен ранг · "+ranks[drink.rank]);
        require(batches.size()<3,"В погребе нет места.");
        require(batches.stream().noneMatch(c->c.x==x&&c.y==y&&c.z==z),"Бочка уже занята.");
        long period=drink.seconds*20L;
        return new Cask(drink,x,y,z,now+period,now+period*2,now+period*4,style.equals("Дегустатор")?1:0,style.equals("Бочар")?4:3);
    }
    int finish(Cask c,long now){
        int grade=c.grade(now);
        require(grade>=0,"Брожение ещё идёт.");
        require(batches.remove(c),"Уже разлито.");
        bottled++;return grade;
    }
    int level(long now){return Math.max(0,load-(int)Math.min(load,Math.max(0,now-lastDrink)/40));}
    int sip(Drink d,long now){
        load=Math.min(100,level(now)+d.strength);lastDrink=now;
        if(load>=60)hangover=Math.max(hangover,now+load*40L+600);
        return load;
    }
    String state(long now){
        int n=level(now);
        return n>=80?"Тяжёлое опьянение":n>=60?"Шаткая походка":n>=35?"Навеселе":n>0?"Лёгкий хмель":hangover>now?"Похмелье":"Трезвость";
    }
}