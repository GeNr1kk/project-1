package ru.middleearth.marches;

import static ru.middleearth.marches.Realm.*;

enum Routine {
    FREE, WORK, DELIVER, SUPPER, SLEEP;

    // Daily limits stay on the settlement ledger. The sun sets the actual shift,
    // including after a player skips the night.
    static int clock(int economicHour,long dayTime){
        return economicHour/24*24+(int)((Math.floorMod(dayTime,24000L)/1000+6)%24);
    }
    static Routine plan(Resident v,Profession job,int hour){
        if(v.minor())return hour%24>=20||hour%24<7?SLEEP:FREE;
        if(!v.employer.isEmpty()||job==null)return FREE;
        int h=hour%24;
        if(h>=22||h<6)return SLEEP;
        if(v.parcel!=null)return DELIVER;
        if(job!=Profession.BAKER&&job.shift(hour))return WORK;
        if(h>=18&&h<21&&job!=Profession.INNKEEPER)return SUPPER;
        return FREE;
    }
    static boolean eat(Town town,Resident guest,int hour){
        if(guest.lastSupperDay>=hour/24||town.get(Good.BREAD)<1
                ||plan(guest,Profession.of(town,guest),hour)!=SUPPER)return false;
        town.add(Good.BREAD,-1);town.mealsServed++;
        guest.lastSupperDay=hour/24;
        return true;
    }

    // Count bread already eaten by visible guests towards simulated household demand.
    static int meals(Town t){
        int demand=Math.max(1,t.residents.size()/2);
        int served=Math.min(demand,t.mealsServed);
        t.mealsServed-=served;
        int other=Math.min(t.get(Good.BREAD),demand-served);
        t.add(Good.BREAD,-other);
        return served+other;
    }
    // Called at the receiving point. The sink either accepts the whole parcel or none.
    static boolean deliver(Resident v,int hour,java.util.function.Predicate<Parcel> sink){
        if(v.parcel==null||!sink.test(v.parcel))return false;
        v.parcel=null;v.lastDeliveryDay=hour/24;v.retryDelivery=0;
        return true;
    }
}
