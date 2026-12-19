package ru.middleearth.marches;

import static ru.middleearth.marches.Realm.*;

/** Ownership is a character's founding record, never inferred from nearby buildings or faction. */
final class Domain {
    static final String[] POLICIES={"Вручную","Продовольствие","Оборона","По обстановке"};
    static final int RESERVE=60;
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
            case "policy" -> {
                require(value>=0&&value<POLICIES.length,"Неизвестный порядок расходов.");
                town.councilPolicy=value;
                c.note("Совет · "+town.name+" · "+POLICIES[value]+". Решение вступит в силу при следующем сборе.");
            }
            case "tax" -> {
                require(value>=0&&value<=4,"Ставка от 0 до 4.");
                town.tax=value;
                c.note("Совет · "+town.name+" · налог с предприятия "+value+".");
            }
            case "guard" -> {
                require(town.civicGuard<town.estate.guardLimit()&&town.treasury>=60,"Достигнут предел дружины или мало серебра.");
                town.treasury-=60;town.guards++;town.civicGuard++;
                c.note("Совет · ещё один страж в гарнизоне "+town.name+".");
            }
            case "grain" -> {
                require(town.treasury>=30&&town.publicGrain<=town.estate.capacity()-6,"Не хватает серебра или амбар полон.");
                town.treasury-=30;town.publicGrain+=6;
                c.note("Совет · в общественный амбар поступило 6 зерна.");
            }
            case "imports" -> {
                town.estate.importFood=!town.estate.importFood;
                c.note(town.name+" · "+(town.estate.importFood?"разрешены закупки хлеба с обозов":"автозакупки с обозов остановлены"));
            }
            case "fund" -> {
                require(c.coins>=10&&town.treasury<=Integer.MAX_VALUE-10,"Для взноса нужно 10 серебра.");
                c.coins-=10;town.treasury+=10;
                c.note("В казну "+town.name+" передано 10 серебра.");
            }
            default -> throw new IllegalArgumentException("Неизвестное решение совета.");
        }
    }
    // One discretionary purchase after tax collection, before today's bread is baked.
    static void budget(Town t){
        t.lastCouncilSpend=0;
        if(t.councilPolicy==0){t.councilReport="Ручное управление";return;}
        boolean grain=t.publicGrain<6&&t.get(Good.BREAD)<=58&&(!t.estate.built.contains(Stewardship.Project.FIELDS)||t.publicGrain<3);
        boolean adaptive=t.councilPolicy==3&&!t.estate.built.isEmpty();
        if(adaptive){
            int portions=t.estate.rations(t);
            grain=portions>0&&grain&&t.get(Good.BREAD)<2*portions;
            if(portions==0){t.councilReport="Нет жителей · расходы приостановлены";return;}
            boolean noBaker=t.estate.built.contains(Stewardship.Project.GRANARY)
                    &&!t.estate.served(Stewardship.Project.GRANARY,t.levyDay);
            if(t.get(Good.BREAD)<portions&&noBaker){
                // Ready-to-eat food from the council supplier instead of piling up unusable grain.
                if(t.treasury<RESERVE+20){t.councilReport="Нет средств на хлеб";return;}
                t.treasury-=20;t.lastCouncilSpend=20;t.add(Good.BREAD,2);
                t.councilReport="Пекарь не вышел · куплено 2 хлеба";return;
            }
            if(noBaker&&t.civicGuard>=2){
                t.councilReport="Амбар простаивает · бережём серебро на хлеб";return;
            }
        }
        boolean guard=t.civicGuard<t.estate.guardLimit();
        int order=switch(t.councilPolicy){
            case 1 -> grain?1:0;
            case 2 -> guard?2:0;
            case 3 -> grain?1:guard?2:0;
            default -> 0;
        };
        if(order==0){t.councilReport="Закупки не требуются";return;}
        int cost=order==1?30:60;
        int floor=RESERVE;
        if(adaptive&&order==2&&t.civicGuard>=2){
            // Retain one emergency grain order and a fortnight of wages before expanding the watch.
            floor+=30+14;
            // Cover two additional emergency meals when provisions are below two days.
            if(t.publicGrain<6&&t.get(Good.BREAD)<2*t.estate.rations(t))floor+=40;
        }
        if(t.treasury<floor+cost){t.councilReport="Резерв казны · "+floor;return;}
        t.treasury-=cost;t.lastCouncilSpend=cost;
        if(order==1){t.publicGrain+=6;t.councilReport="Куплено 6 зерна";}
        else{t.guards++;t.civicGuard++;t.councilReport="Нанят страж";}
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
                int paid=Math.min(Math.max(0,citizen.coins-Stewardship.WALLET_RESERVE),Math.clamp(t.tax,0,4));
                if(t.treasury>Integer.MAX_VALUE-paid)paid=Integer.MAX_VALUE-t.treasury;
                citizen.coins-=paid;t.treasury+=paid;t.lastLevy+=paid;
            }
            t.estate.dawn(t,founder,day);
        }
    }
}
