package ru.middleearth.marches;

import static ru.middleearth.marches.Realm.*;

/** Ownership is a character's founding record, never inferred from nearby buildings or faction. */
final class Domain {
    enum Role { GUEST, TENANT, MANAGER }
    enum Use { DOOR, BED, STORAGE, BUILD }
    static boolean permits(Plot plot,String id,Use use){
        Role role=plot.grants.get(id);
        return switch(use){
            case DOOR -> plot.openDoors||role!=null;
            case BED -> role==Role.TENANT||role==Role.MANAGER;
            case STORAGE,BUILD -> role==Role.MANAGER;
        };
    }
    static Town seat(Realm r,Citizen c){
        var town=r.towns.get(c.founded);
        require(town!=null&&town.external&&!town.fixedCity,"Сначала основайте деревню Millénaire.");
        return town;
    }
    static void govern(Realm r,Citizen c,String action,int value){
        var town=seat(r,c);
        switch(action){
            case "tax" -> {
                require(value>=0&&value<=4,"Ставка от 0 до 4.");
                town.tax=value;
                c.note("Совет · "+town.name+" · налог с предприятия "+value+".");
            }
            case "guard" -> {
                require(town.civicGuard<4&&town.treasury>=60,"Достигнут предел дружины или мало серебра.");
                town.treasury-=60;town.guards++;town.civicGuard++;
                c.note("Совет · ещё один страж в гарнизоне "+town.name+".");
            }
            case "grain" -> {
                require(town.treasury>=30&&town.publicGrain<60,"Не хватает серебра или амбар полон.");
                town.treasury-=30;town.publicGrain+=6;
                c.note("Совет · в общественный амбар поступило 6 зерна.");
            }
            case "fund" -> {
                require(c.coins>=10&&town.treasury<=Integer.MAX_VALUE-10,"Для взноса нужно 10 серебра.");
                c.coins-=10;town.treasury+=10;
                c.note("В казну "+town.name+" передано 10 серебра.");
            }
            default -> throw new IllegalArgumentException("Неизвестное решение совета.");
        }
    }
    // Millénaire towns skip WorldEconomy.work. Never tax ordinary towns twice.
    static void levy(Realm r){
        int day=r.hour/24;
        for(var founder:r.citizens.values()){
            var t=r.towns.get(founder.founded);
            if(t==null||!t.external||t.fixedCity||t.levyDay>=day)continue;
            t.levyDay=day;t.lastLevy=0;
            for(var citizen:r.citizens.values())for(var plot:citizen.plots){
                if(!plot.town.equals(t.id)||plot.trade==null)continue;
                int paid=Math.min(Math.max(0,citizen.coins),t.tax);
                citizen.coins-=paid;t.treasury+=paid;t.lastLevy+=paid;
            }
            if(t.publicGrain>=3){
                t.publicGrain-=3;t.add(Good.BREAD,2);
                t.unrest=Math.max(0,t.unrest-1);
            }
        }
    }
}
