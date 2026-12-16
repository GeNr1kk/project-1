package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Chronicle.Source.*;
import static ru.middleearth.marches.Paths.Effect.*;

/** Server and tree evaluate the same six school profiles. Nothing is added to saved attributes. */
final class Council {
    static final int CAP=100, PERIOD=10;
    static final Chronicle.Source[] CALLING={ROADS,Chronicle.Source.ERRAND,MARKET,ROADS,ROADS,HUNT};
    static final Paths.Effect[] PATH={RUMOR,Paths.Effect.ERRAND,MINE,DISCOVER,RUN,LOCK};
    static final String[] TALENTS={"слухи","опыт поручений","добыча","опыт открытий","бег","тайники"};
    static final String[] FOCUS={"Аметист","Медовые соты","Железный слиток","Дубовый саженец","Перо","Осколок эха"};
    record School(int base,int past,int path,int gear,int taint){
        int total(){return base+past+path+gear+taint;}
    }
    static School profile(Realm.Citizen c,int s,boolean focus){
        var past=c.history.past;
        int origin=past==null?0:past.plus==CALLING[s]?1:past.minus==CALLING[s]?-1:0;
        int shadow=c.rings.corruption>=75?2:c.rings.corruption>=35?1:0;
        return new School(c.hero.magic(c.race,s),origin,c.hero.paths.bonus(PATH[s])>0?1:0,focus?1:0,
            s==5?shadow:s<=1?-shadow:0);
    }
    record Plan(int school,int bonus,int cost,int cooldown,int duration,int chance){}
    static Plan plan(Set<String> learned,Lore.Art art,java.util.function.IntUnaryOperator stats,boolean low,int corruption){
        int node=Lore.node(art),school=Lore.school(node),other=Lore.partner(node);
        if(other>=0&&stats.applyAsInt(other)+Lore.mastery(learned,other)>stats.applyAsInt(school)+Lore.mastery(learned,school))school=other;
        int mod=Lore.casting(learned,art,stats,low);
        int cost=8+Math.max(0,art.dc-10)*2+(other>=0?3:0)+(art.targeted?0:art.weave!=null&&art.weave.radius()>0?4:0);
        if(school==5)cost+=corruption>=75?6:corruption>=35?3:0;
        return new Plan(school,mod,cost,Lore.ticks(learned,art),Lore.duration(learned,art),5*Math.clamp(21+mod-art.dc,1,19));
    }
    static final class Reserve {
        int focus=CAP;
        long stamp;
        Map<String,Long> ready=new HashMap<>();
        int available(long now){return (int)Math.min(CAP,focus+Math.max(0,now-stamp)/PERIOD);}
        int waitFor(Lore.Art art,long now){return (int)Math.clamp(ready.getOrDefault(art.name(),0L)-now,0L,(long)art.cooldown);}
        boolean spend(Lore.Art art,Plan plan,long now){
            int value=available(now);
            if(value<plan.cost||waitFor(art,now)>0)return false;
            stamp=value==CAP?now:now-(now-stamp)%PERIOD;
            focus=value-plan.cost;
            ready.entrySet().removeIf(e->e.getValue()<=now);
            ready.put(art.name(),now+plan.cooldown);
            return true;
        }
    }
}