package ru.middleearth.marches;

import ru.middleearth.marches.routes.RoadNet;

import java.util.*;
import static ru.middleearth.marches.Realm.*;

final class WorldEconomy {
    static void advance(Realm r) {
        r.hour++;
        r.campaign.tick(r);
        r.exchange.expire(r);
        for (Trip trip:List.copyOf(r.trips)) {
            if(r.campaign.recall(r,trip))continue;
            if(!trip.riskResolved && trip.progress(r.hour)>=0.5 && (trip.kind==Passage.ROAD || trip.kind==Passage.RIVER)) {
                trip.riskResolved=true;
                Town target=r.towns.get(trip.to);
                if(trip.guards==0 && !trip.escorted && target.unrest>0 && trip.load>1) {
                    int lost=Math.max(1,trip.load/4);
                    trip.load-=lost; trip.paid-=lost*trip.price; target.treasury+=lost*trip.price;
                    r.report("Разбойники у "+target.name+" забрали у обоза "+lost+" ед. груза.");
                }
            }
            if(trip.end<=r.hour) {
                if(trip.kind==Passage.ROAD && trip.to.equals("minas_tirith") && !trip.atCityGate) {
                    trip.atCityGate=true;
                    r.report("Рейс №"+trip.id+" у главных ворот Минас Тирита. Груз готов к разгрузке.");
                    continue;
                }
                r.trips.remove(trip);
                arrive(r,trip);
            }
        }
        FortSupply.tick(r);
        RiverTrade.tick(r);
        WestRoad.tick(r);
        if(r.hour%3==0) for(Town t:r.towns.values()) work(r,t);
        if(r.hour%6==0) {
            NorthTrade.depart(r);
            for(var entry:r.citizens.entrySet()) {
                Citizen c=entry.getValue();
                for(Plot p:c.plots) if(!p.worker.isEmpty() && p.manager) produce(c,p,r.towns.get(p.town));
                for(Contract k:new ArrayList<>(c.contracts)) if(k.next<=r.hour) settle(r,entry.getKey(),c,k);
            }
            autoRoute(r);
        }
        if(r.hour==1) {
            Town a=r.towns.get("shire"), b=r.towns.get("bree");
            if(r.relations(a.ruler,b.ruler)>-50 && a.get(Good.GRAIN)>=8 && b.treasury>=8*b.quote(Good.GRAIN,0,false,r.hour))
                dispatch(r,a,b,Good.GRAIN,8,Passage.ROAD,"",null);
        }
        if(r.hour%24==0){
            Domain.levy(r);
            for(Town t:r.towns.values())Lineage.advance(r,t,r.hour/24);
            event(r);
        }
    }

    private static void work(Realm r,Town t) {
        if(t.external) return;
        if(t.id.equals("mine") && (t.get(Good.BREAD)<1 || t.get(Good.TOOLS)<1)) return;
        if(t.id.equals("mine")) { t.add(Good.BREAD,-1); t.add(Good.TOOLS,-1); }
        if(NorthTrade.city(t.id))NorthTrade.work(r,t);
        else if(Delving.CITY.equals(t.id))Delving.work(r,t);
        else for(Resident v:t.residents) {
            if(!v.employer.isEmpty()) continue;
            switch(v.job) {
                case "farmer" -> {
                    Good g=t.culture.equals("dwarves")&&!t.grows()?Good.ORE:Good.GRAIN;
                    if(t.get(g)<(t.granaryOperating?240:180)) t.add(g,Math.max(1,5+t.harvest+t.mine));
                }
                case "miller" -> {
                    if(r.localBakeryEnabled && t.id.equals(MinasBakery.CITY)) continue;
                    if(t.grows()&&!t.millOperating){
                        // A village must be able to feed the first builders before the mill exists.
                        if(t.get(Good.BREAD)<12){
                            int n=Math.min(4,t.get(Good.FLOUR));
                            t.add(Good.FLOUR,-n);
                            int hand=Math.min(4-n,t.get(Good.GRAIN));
                            t.add(Good.GRAIN,-hand);t.add(Good.BREAD,n+hand);
                        }
                        continue;
                    }
                    int batch=Math.min(t.get(Good.GRAIN),Math.clamp(t.residents.size()/2+1,3,5));
                    if(batch>=3 && t.get(Good.FLOUR)<100) {
                        t.add(Good.GRAIN,-batch); t.add(Good.FLOUR,batch+(t.projects>0?1:0));
                    }
                    if(t.get(Good.FLOUR)>=2 && t.get(Good.BREAD)<100) {
                        int n=Math.min(t.get(Good.FLOUR),Math.clamp(t.residents.size()/2+1,2,5));
                        t.add(Good.FLOUR,-n); t.add(Good.BREAD,n);
                    }
                }
                case "cook" -> {
                    if(t.get(Good.FLOUR)>=2&&t.get(Good.BREAD)<32){t.add(Good.FLOUR,-2);t.add(Good.BREAD,3);}
                }
                case "smith" -> { if(t.get(Good.ORE)>1 && t.get(Good.TOOLS)<80) { t.add(Good.ORE,-1); t.add(Good.TOOLS,1); } }
                case "builder" -> {
                    if(t.get(Good.WOOD)<100) t.add(Good.WOOD,2);
                    if(t.get(Good.STONE)<100) t.add(Good.STONE,2);
                    if(t.grows() && t.built==t.projects) {
                        if(t.waitingFamily.isEmpty() && !t.familySettled && t.get(Good.BREAD)>=4) {
                            var family=switch(t.culture){
                                case "shire" -> List.of("Лили","Нед","Пип");
                                case "rohan" -> List.of("Эльфхильд","Гармунд","Эофор");
                                case "gondor" -> List.of("Иврин","Берен","Дирхавель");
                                case "dwarves" -> List.of("Дис","Грор","Фарин");
                                case "elven" -> List.of("Нимлот","Галдор","Элурин");
                                case "mordor" -> List.of("Гриш","Луг","Снага");
                                case "harad","east","jungle" -> List.of("Зира","Карим","Радан");
                                default -> List.of("Ива","Хальд","Бран");
                            };
                            var jobs=List.of("farmer","builder","innkeeper");
                            for(int i=0;i<family.size();i++) {
                                Resident settler=new Resident("r"+(++r.serial),family.get(i),jobs.get(i),-1);
                                settler.origin=t.culture;
                                t.waitingFamily.add(settler);
                            }
                        }
                        planVillage(t,v,r.hour);
                        continue;
                    }
                    if(!t.fixedCity && !t.grows() && r.hour%12==0 && t.projects<4 && t.get(Good.WOOD)>=12 && t.get(Good.STONE)>=8 && t.get(Good.BREAD)>=4) {
                        t.add(Good.WOOD,-12); t.add(Good.STONE,-8); t.add(Good.BREAD,-4);
                        t.projects++; t.housing+=2;
                        if(t.culture.equals("gondor")) t.guards++;
                        r.report(t.name+" оплатило строительство: "+building(t)+".");
                    }
                }
            }
        }
        // Local households buy their meals from the inn; merchants receive daily operating income.
        if(NorthTrade.DALE.equals(t.id)&&t.get(Good.FISH)>0){
            int fish=Math.min(t.get(Good.FISH),Math.max(1,t.residents.size()/2));
            t.add(Good.FISH,-fish);t.mealsServed+=fish;
        }
        int meals=Delving.CITY.equals(t.id)&&r.hour%24!=18?0:Routine.meals(t);
        t.wallets.replaceAll((role,v)->Math.min(1200,v+meals+1));
        t.treasury=Math.min(4800,t.treasury+meals+t.tax);
        if(r.hour%24==0) {
            if(!FortSupply.CITY.equals(t.id))t.guards=Math.min(14+t.garrisonBonus,t.guards+1);
            for(Citizen c:r.citizens.values()) {
                int share=c.investments.getOrDefault(t.id,0);
                if(share>0 && meals>0 && t.treasury>=share) { c.coins+=share; t.treasury-=share; }
                if(c.plots.stream().anyMatch(p->p.town.equals(t.id) && p.trade!=null)) {
                    int tax=Math.min(t.tax,c.coins); c.coins-=tax; t.treasury+=tax;
                }
            }
        }
    }
    static void planVillage(Town t,Resident builder,int hour) {
        VillageProject project=t.villageProject;
        if(project==null) {
            BuildingUse use;
            if(!t.waitingFamily.isEmpty()) use=BuildingUse.HOUSE;
            else if(!t.millOperating && t.get(Good.GRAIN)>=32) use=BuildingUse.MILL;
            else if(!t.granaryOperating && t.get(Good.GRAIN)>=64) use=BuildingUse.GRANARY;
            else return;
            project=new VillageProject();
            project.use=use;
            project.builder=builder.id;
            t.villageProject=project;
        }
        if(!builder.id.equals(project.builder)) {
            boolean available=t.residents.stream().anyMatch(v->v.id.equals(t.villageProject.builder) && v.employer.isEmpty());
            if(available) return;
            project.builder=builder.id;
        }
        if(project.wood==0 && t.get(Good.WOOD)>=12 && t.get(Good.STONE)>=8 && t.get(Good.BREAD)>=4) {
            t.add(Good.WOOD,-12); t.add(Good.STONE,-8); t.add(Good.BREAD,-4);
            project.wood=12; project.stone=8; project.bread=4;
        }
        if(project.wood==0 || project.lastWorkHour==hour) return;
        project.lastWorkHour=hour;
        if(project.worked<3 && ++project.worked==3) t.projects++;
    }

    static String building(Town t) {
        return switch(t.culture) {
            case "shire" -> t.projects%2==1?"амбар":"мельница";
            case "dwarves" -> "плавильня";
            case "gondor","mordor" -> "сторожевая башня";
            default -> "торговый двор";
        };
    }
    static boolean produce(Citizen c,Plot p,Town t) {
        if(p.trade==null || p.get(p.trade.input)<2 || c.coins<1) return false;
        if(p.trade.output==null && t.treasury<8) return false;
        if(p.trade==Trade.STABLE && t.mounts>=8) return false;
        p.add(p.trade.input,-2); c.coins--;
        if(p.trade.output==null) { t.treasury-=8; c.coins+=8; if(p.trade==Trade.STABLE) t.mounts++; }
        else p.add(p.trade.output,p.trade==Trade.MILL && p.watermill?3:2);
        return true;
    }
    static Trip dispatch(Realm r,Town from,Town to,Good g,int n,Passage kind,String owner,Plot plot) {
        return dispatch(r,from,to,g,n,kind,owner,plot,to.quote(g,0,false,r.hour));
    }
    static Trip dispatch(Realm r,Town from,Town to,Good g,int n,Passage kind,String owner,Plot plot,int price) {
        require(from!=to && n>=1 && n<=48,"Проверьте назначение и объём (1–48).");
        require(kind!=Passage.RIVER || from.riverside && to.riverside,"На обоих концах речного пути нужна пристань.");
        require(r.relations(from.ruler,to.ruler)>-50,"Граница закрыта для торговых рейсов.");
        Stock stock=plot==null?from:plot;
        require(stock.get(g)>=n,"Недостаточно груза в месте отправления.");
        require(to.treasury>=price*n,"У получателя нет денег для заказа.");
        int toll=Campaign.toll(r,from,to,kind);
        if(!owner.isEmpty()) {
            require(r.citizen(owner).coins>=toll,"Нечем оплатить возницу и пошлину.");
            require(r.trips.stream().filter(j->owner.equals(j.owner)).count()<3,"У вас уже три рейса в пути.");
        }
        Trip j=new Trip();
        j.id=++r.serial; j.from=from.id; j.to=to.id; j.kind=kind; j.owner=owner;
        j.good=g; j.load=n; j.price=price; j.paid=price*n; j.faction=from.ruler; j.destinationPower=to.ruler; j.fromReign=from.reign;j.toReign=to.reign;
        j.toll=owner.isEmpty()?0:toll;
        if(plot!=null&&!owner.isEmpty()&&r.citizen(owner).plots.contains(plot))j.source=new Place(plot.x,plot.y,plot.z);
        j.driver=List.of("Хальфред","Мирта","Орри","Теодор").get(j.id%4);
        int delay=kind==Passage.ROAD && (from.floodUntil>r.hour || to.floodUntil>r.hour)?6:0;
        var path=kind==Passage.ROAD&&RoadNet.active!=null&&"lotr:middle_earth".equals(r.dimension)
            ?RoadNet.active.between(from.id,to.id):null;
        double blocks=path==null?from.distance(to.x,to.z):path.distance();
        j.start=r.hour; j.end=r.hour+Math.max(kind==Passage.RIVER?8:6,(int)Math.ceil(blocks/180.0))+delay;
        stock.add(g,-n); to.treasury-=j.paid;
        if(!owner.isEmpty()) { r.citizen(owner).coins-=toll; from.treasury+=toll; }
        r.trips.add(j);
        return j;
    }
    private static void autoRoute(Realm r) {
        // Select an affordable surplus with the largest difference in reserves.
        Town bestFrom=null,bestTo=null; Good bestGood=null; int best=6;
        Set<String> villages=new HashSet<>();
        for(var player:r.citizens.values())if(!player.founded.isEmpty())villages.add(player.founded);
        Map<String,Set<String>> inTransit=new HashMap<>();
        Set<String> breadInTransit=new HashSet<>();
        for(Trip j:r.trips){
            inTransit.computeIfAbsent(j.from,key->new HashSet<>()).add(j.to);
            if(j.good==Good.BREAD)breadInTransit.add(j.to);
        }
        Good[] goods=Good.values();
        for(Town from:r.towns.values()) for(Town to:r.towns.values()) {
            if(Delving.CITY.equals(from.id)||Delving.CITY.equals(to.id)||NorthTrade.pair(from,to)||RiverTrade.pair(from,to))continue;
            if(from==to || r.relations(from.ruler,to.ruler)<0 || inTransit.getOrDefault(from.id,Set.of()).contains(to.id)) continue;
            boolean governed=to.external&&villages.contains(to.id);
            if(governed&&(!to.estate.importFood||to.get(Good.BREAD)>=4||to.publicGrain>=6
                    ||breadInTransit.contains(to.id)))continue;
            int reserve=governed?to.estate.marketReserve():0;
            for(Good g:goods) {
                if(governed&&g!=Good.BREAD)continue;
                if(g.specialty())continue;
                if(g==Good.BREAD&&from.get(g)<20)continue;
                if(from.grows()&&from.get(g)<switch(g){
                    case WOOD -> 20;case STONE -> 16;case GRAIN -> from.granaryOperating?16:72;default -> 0;
                })continue;
                int diff=from.get(g)-to.get(g);
                if(diff>best && from.get(g)>12 && to.treasury>=reserve+8*to.quote(g,0,false,r.hour)) {
                    best=diff; bestFrom=from; bestTo=to; bestGood=g;
                }
            }
        }
        if(bestFrom!=null) dispatch(r,bestFrom,bestTo,bestGood,8,
                bestFrom.riverside&&bestTo.riverside?Passage.RIVER:Passage.ROAD,"",null);
    }
    private static void arrive(Realm r,Trip j) {
        Town a=r.towns.get(j.from), b=r.towns.get(j.to);
        if(j.westTrade){
            if(!WestRoad.open(r)){
                a.add(j.good,j.load);b.treasury+=j.paid;
                if(!j.escort.isEmpty())r.citizen(j.escort).escort="";
                r.report("Западный тракт закрыт. Груз и оплата возвращены.");
                return;
            }
            b.westLoads++;
        }
        if(j.riverTrade||j.fishRoad){
            if(j.fishRoad?!a.ruler.equals(b.ruler):!RiverTrade.open(r)){
                a.add(j.good,j.load);b.treasury+=j.paid;
                if(!j.escort.isEmpty())r.citizen(j.escort).escort="";
                r.report("Речная торговля остановлена. Груз возвращён в "+a.name+".");
                return;
            }
            if(j.riverTrade)b.riverLoads++;
        }
        if(j.northTrade){
            if(!NorthTrade.open(r)){
                a.add(j.good,j.load);b.treasury+=j.paid;
                if(!j.escort.isEmpty())r.citizen(j.escort).escort="";
                r.report("Граница закрылась. Обоз вернулся в "+a.name+", заказчику возвращена оплата.");
                return;
            }
            b.northLoads++;b.northReceived+=j.load;b.northLast=r.hour;
        }
        if(j.fortSupply){FortSupply.arrive(r,j,a,b);return;}
        if(j.kind==Passage.RELIEF) {
            b.guards+=j.guards; r.report("Подкрепление прибыло в "+b.name+"."); return;
        }
        if(j.kind==Passage.ARMY) {
            boolean win=j.guards+j.load/4>b.guards+b.localSupport;
            if(win) { r.campaign.capture(r,b,j.faction); b.guards=Math.max(1,j.guards-b.guards/2); }
            else { a.guards+=Math.max(0,j.guards-b.guards/2); b.guards=Math.max(1,b.guards-j.guards/2); }
            b.localSupport=0; b.truceUntil=r.hour+72; a.truceUntil=b.truceUntil;
            r.report(b.name+(win?" переходит под власть "+j.faction: " удержало рубеж")+". Перемирие на три дня.");
            return;
        }
        a.guards+=j.guards;
        if(!a.ruler.equals(b.ruler)) r.diplomacy.compute(r.key(a.ruler,b.ruler),(key,old)->Math.min(80,(old==null?20:old)+1));
        if(!j.owner.isEmpty())r.campaign.record(r,"№"+j.id+" · "+a.name+" → "+b.name+" · доставлено "+j.load+" ед.");
        int before=b.get(j.good);
        b.add(j.good,j.load);
        b.lastDelivery=new Delivery(j.id,a.id,j.good,j.load,before,b.get(j.good),r.hour);
        r.report(j.driver+" прибыл в "+b.name+". За "+j.good.label+" здесь давали "+j.price+" серебра.");
        if(j.owner.isEmpty()) a.treasury+=j.paid;
        else {
            Citizen c=r.citizen(j.owner); c.coins+=j.paid; c.credit(b,1);
            c.note(j.driver+" доставил в "+b.name+" "+j.good.label+" ×"+j.load+", выручка "+j.paid+".");
        }
        if(!j.escort.isEmpty()) {
            Citizen c=r.citizen(j.escort); int pay=c.sorties==j.id?Math.min(8,b.treasury):0;
            c.coins+=pay; b.treasury-=pay; c.escort=""; if(pay>0) c.credit(b,1);
        }
        if(j.leg==0 && j.owner.isEmpty() && r.relations(a.ruler,b.ruler)>=0) {
            Good back=Arrays.stream(Good.values()).filter(g->!g.specialty()&&g!=j.good && b.get(g)>=5 && a.treasury>=5*a.quote(g,0,false,r.hour))
                    .max(Comparator.comparingInt(g->b.get(g)-a.get(g))).orElse(null);
            if(back!=null) { Trip ret=dispatch(r,b,a,back,5,j.kind,"",null); ret.driver=j.driver; ret.leg=1; }
        }
    }
    static void settle(Realm r,String owner,Citizen c,Contract k) {
        Town t=r.towns.get(k.town);
        // Old contracts use the original plot. Changing the current workshop never redirects a shipment.
        Plot p=c.plots.stream().filter(q->q.town.equals(t.id)&&(k.source==null||
                k.source.x()==q.x&&k.source.y()==q.y&&k.source.z()==q.z)).findFirst().orElse(null);
        int total=k.quantity*k.price;
        boolean ok=false;
        if(p!=null) switch(k.terms) {
            case SUPPLY -> {
                if(p.get(k.good)>=k.quantity && t.treasury>=total) {
                    p.add(k.good,-k.quantity); t.add(k.good,k.quantity); c.coins+=total; t.treasury-=total; ok=true;
                }
            }
            case PURCHASE -> {
                if(c.coins>=total && t.get(k.good)>=k.quantity) {
                    t.add(k.good,-k.quantity); p.add(k.good,k.quantity); c.coins-=total; t.treasury+=total; ok=true;
                }
            }
            case FREIGHT -> {
                Town dest=r.towns.values().stream().filter(v->v!=t && r.relations(t.ruler,v.ruler)>=0)
                        .min(Comparator.comparingInt(v->v.distance(t.x,t.z))).orElse(null);
                if(dest!=null && dest.treasury>=total) {
                    try {
                        Trip j=dispatch(r,t,dest,k.good,k.quantity,Passage.ROAD,owner,p);
                        dest.treasury+=j.paid-total; j.price=k.price; j.paid=total; ok=true;
                    } catch(IllegalArgumentException unavailable) { /* Count a missed departure below. */ }
                }
            }
        }
        if(ok) k.delivered++; else k.missed++;
        c.credit(t,ok?2:-2);
        c.note("Договор №"+k.id+(ok?" исполнен":" сорван")+" — "+k.good.label+" ×"+k.quantity+".");
        k.next+=k.period;
        if(k.next>k.ends || k.missed>=3) c.contracts.remove(k);
    }

    static void muster(Realm r,Town from,Town to,boolean relief) {
        require(from!=to && from.guards>=4,"В гарнизоне мало людей.");
        require(relief?r.relations(from.ruler,to.ruler)>0:r.relations(from.ruler,to.ruler)<0,"Дипломатия препятствует походу.");
        require(relief || r.campaign.remaining(r,from.ruler,to.ruler)==0&&to.truceUntil<=r.hour && from.truceUntil<=r.hour,"Действует перемирие.");
        require(r.trips.stream().noneMatch(j->j.to.equals(to.id)&&j.kind==(relief?Passage.RELIEF:Passage.ARMY)),"Отряд уже в пути.");
        int soldiers=relief?Math.max(2,from.guards/3):from.guards-2;
        require(from.get(Good.BREAD)>=soldiers,"Походу не хватает хлеба.");
        Trip j=new Trip(); j.id=++r.serial; j.kind=relief?Passage.RELIEF:Passage.ARMY;
        j.guards=soldiers; j.load=soldiers; j.good=Good.BREAD; j.start=r.hour; j.end=r.hour+(relief?4:8);
        j.from=from.id; j.to=to.id; j.faction=from.ruler; j.destinationPower=to.ruler; j.fromReign=from.reign;j.toReign=to.reign; j.driver=relief?"Вестник":"Капитан";
        if(from.mounts>0) { from.mounts--; j.end-=2; }
        from.guards-=soldiers; from.add(Good.BREAD,-soldiers); r.trips.add(j);
        r.report(from.name+" отправляет "+soldiers+" бойцов к "+to.name+".");
    }
    static void signal(Realm r,Town t) {
        require(t.ruler.equals("gondor") && t.beaconUntil<=r.hour,"Огонь доступен Гондору раз в сутки.");
        Town ally=r.towns.values().stream().filter(a->a!=t && a.ruler.equals(t.ruler) && a.guards>=4 && a.get(Good.BREAD)>=Math.max(2,a.guards/3))
                .min(Comparator.comparingInt(a->a.distance(t.x,t.z))).orElseThrow(()->new IllegalArgumentException("Нет заставы со свободным гарнизоном."));
        muster(r,ally,t,true); t.beaconUntil=r.hour+24;
    }
    private static void event(Realm r) {
        int day=r.hour/24;
        Town shire=r.towns.get("shire"), ford=r.towns.get("ford"), watch=r.towns.get("watch"), ash=r.towns.get("ash"), halls=r.towns.get("halls");
        switch(day%7) {
            case 1 -> { shire.harvest=4; shire.fairUntil=r.hour+24; shire.fairStock=8; r.report("Богатая жатва и ярмарка в Шире. Торговцы снизили наценку."); }
            case 2 -> { ford.floodUntil=r.hour+36; shire.harvest=0; r.report("Разлив у переправы. Сухопутные рейсы идут в обход."); }
            case 3 -> { halls.mine=2; halls.add(Good.ORE,8); r.openMine(); r.report("В Синих горах открылась жила. Шахтёрскому лагерю нужны хлеб и инструменты."); }
            case 4 -> { shire.harvest=-3; r.report("Заморозки в Шире погубили часть урожая."); }
            case 5 -> {
                Town target=watch.ruler.equals(ash.ruler)?ford:watch;
                if(ash.ruler.equals(target.ruler)) { Town swap=ash; ash=ford; target=swap; }
                try { muster(r,ash,target,false); } catch(IllegalArgumentException e) { r.report("Поход отложен. "+e.getMessage()); }
            }
            case 6 -> {
                Town source=r.towns.values().stream().max(Comparator.comparingInt(t->t.unrest+(t==watch?1:0))).orElse(watch);
                Resident migrant=source.residents.stream().filter(v->Lineage.canMove(v)&&v.job.equals("smith")).findFirst().orElse(null);
                if(migrant!=null && shire.residents.size()<shire.housing && source!=shire) {
                    source.residents.remove(migrant); migrant.relocate(source); source.linked=shire.linked=false; migrant.home=shire.residents.size(); shire.residents.add(migrant);
                    r.report(migrant.name+" переселился в Шир и привёз кузнечное ремесло.");
                }
            }
            case 0 -> { shire.harvest=0; halls.mine=0; r.report("В Бри объявлена ярмарка ремесленников."); r.towns.get("bree").fairUntil=r.hour+24; r.towns.get("bree").fairStock=8; }
        }
    }
}
