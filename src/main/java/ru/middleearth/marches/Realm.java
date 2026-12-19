package ru.middleearth.marches;

import java.util.*;

final class Realm {
    Campaign campaign=new Campaign();
    Rings rings=new Rings();
    // Missing entries are victories from saves predating participation tracking.
    Map<Integer,Set<String>> guardians=new HashMap<>();
    boolean eligible(int slot,String id){
        var team=guardians.get(slot);
        return team==null||team.contains(id);
    }
    boolean credit(int slot,String id){
        return guardians.computeIfAbsent(slot,k->new HashSet<>()).add(id);
    }
    Bell bell=new Bell();
    Map<String,Sanctum.Record> sanctums=new HashMap<>();
    Bell.Moon moon=new Bell.Moon();
    Map<Long,RoadCycle.Stop> encounters=new HashMap<>();
    Set<String> roadwork=new HashSet<>();
    Map<String,Long> signposts=new HashMap<>();
    enum Good {
        GRAIN("зерно", "minecraft:wheat", 4), FLOUR("мука", "marches:flour", 7),
        BREAD("хлеб", "minecraft:bread", 10), WOOD("брёвна", "minecraft:oak_log", 5),
        STONE("камень", "minecraft:cobblestone", 3), ORE("руда", "minecraft:raw_iron", 8),
        TOOLS("инструменты", "minecraft:iron_ingot", 12), WOOL("шерсть", "minecraft:white_wool", 6),
        LEATHER("кожа", "minecraft:leather", 8),
        FISH("улов", "minecraft:cod", 6), WINE("красное вино", "lotr:red_wine", 12),
        LEMBAS("лембас", "lotr:lembas", 12),
        LEAF("трубочное зелье","lotr:pipeweed_leaf",6), ALE("эль","lotr:ale",9);
        boolean west(){return this==LEAF||this==ALE;}
        boolean specialty(){return west()||riverGoods();}
        boolean riverGoods(){return this==FISH||this==WINE||this==LEMBAS;}
        final String label, item;
        final int base;
        Good(String label, String item, int base) { this.label=label; this.item=item; this.base=base; }
    }
    enum Trade {
        MILL("мельница", Good.GRAIN, Good.FLOUR, "grindstone"),
        FORGE("кузница", Good.ORE, Good.TOOLS, "blast_furnace"),
        SHOP("лавка", Good.FLOUR, Good.BREAD, "barrel"),
        STABLE("конюшня", Good.GRAIN, null, "hay_block"),
        INN("постоялый двор", Good.BREAD, null, "smoker");
        final String label, station;
        final Good input, output;
        Trade(String label, Good input, Good output, String station) {
            this.label=label; this.input=input; this.output=output; this.station=station;
        }
    }
    static class Stock {
        Map<Good,Integer> goods = new EnumMap<>(Good.class);
        int get(Good g) { return goods.getOrDefault(g,0); }
        void add(Good g,int n) {
            int total = Math.addExact(get(g),n);
            require(total >= 0, "На складе мало товара.");
            goods.put(g,total);
        }
    }
    static class Resident {
        String id, name, job, employer="";
        Profession craft;
        int home;
        String origin="";
        String familyId="",surname="",parent="";
        String spouse="",secondParent="",apprenticeship="";
        Set<String> ancestry=new HashSet<>();
        int born=-1, wedding=-1, lastBirth=-1;
        boolean councilAdult;
        boolean minor(){return "child".equals(job);}
        Society.Trait trait;
        int outfit=-1;
        Map<String,Integer> bonds=new HashMap<>();
        int homeX,homeZ;
        Place workplace, fixture;
        Lodging lodging;
        Parcel parcel;
        int lastSupperDay=-1, lastDeliveryDay=-1;
        int lastVisitSlot=-1;
        String lastCompanion="";
        transient String activity;
        transient long shelterUntil,visitRetry,nextGesture;
        transient Place missedVisit;
        transient CivicDay.Act dayAction;
        transient long activeAt;
        int lastMarketDay=-1;
        transient long retryDelivery;
        void relocate(Town source){
            if(parcel!=null)parcel.returnTo(source,this);
            leaveWorkplace();homeX=homeZ=0;lodging=null;activity=null;
        }
        String fixtureBlock="";
        int lastOrderDay=-1;
        transient int atWorkHour=-1,stalled;
        transient double closest=Double.MAX_VALUE;
        transient long lastWalk;
        transient long retryWorkAt;
        void leaveWorkplace(){
            workplace=null;fixture=null;fixtureBlock="";atWorkHour=-1;stalled=0;lastWalk=0;retryWorkAt=0;
        }
        private Resident() {} // Gson also applies field defaults to saves predating professions.
        Resident(String id,String name,String job,int home) {
            this.id=id; this.name=name; this.job=job; this.home=home;
        }
    }
    record Place(int x,int y,int z) {}
    record Lodging(Place entrance,Place rest,boolean bed) {}
    record Parcel(Good good,int amount) {
        void returnTo(Town town,Resident worker){
            if(worker.parcel!=this)return;
            town.add(good,amount);worker.parcel=null;
        }
    }
    static class Town extends Stock {
        String id, name, culture, ruler;
        int reign,guildClosedUntil;
        long settleUntil;
        int civicGuard, publicGrain, lastLevy, levyDay=-1;
        Stewardship estate=new Stewardship();
        int councilPolicy, lastCouncilSpend;
        String councilReport="Совет ещё не заседал";
        int x,z, guards=8, treasury=600, projects, built, garrisonBonus, tax=1, housing=6;
        int floodUntil, fairUntil, harvest=0, mine, unrest, truceUntil, beaconUntil, localSupport;
        int bannerY=Integer.MIN_VALUE; boolean riverside, external, fixedCity, cityCache; int warehouseX, warehouseY=Integer.MIN_VALUE, warehouseZ; int lastExchange=-1, restoration, fairStock, mounts;
        Delivery lastDelivery;
        int westBuilt, westDisabled, brewDue=-1, brewBatch, brewed, sheaves, leaves, westLoads;
        boolean westSettled;
        int pierFittings, pierDisabled, cellarReady=-1, cellarBatch, fishCaught, wineBottled, lembasBaked, riverLoads;
        int northFittings, northDisabled, northOutput, northReceived, northLoads, northLast=-1;
        long hallFittings;
        int hallStations, hallMined, hallForged, hallSold, hallImported, hallStone;
        boolean fortInitialized;
        int fortFittings, fortGrain, fortWool, fortShortage, fortShipments, fortLastSupply=-1;
        Batch lastBatch;
        record Dispatch(String source,Good good,int arrival){}
        Map<String,Dispatch> dispatches=new HashMap<>();
        Map<String,Integer> districtReceipts=new HashMap<>();
        Set<String> cityOrders=new HashSet<>();
        boolean courtsSettled;
        int districtShift=-1;
        Map<String,Integer> districtOrders=new HashMap<>(),districtTotals=new HashMap<>();
        VillageProject villageProject;
        List<Resident> waitingFamily=new ArrayList<>();
        boolean familySettled, atlasVillage;
        boolean grows(){return !fixedCity&&!external&&(atlasVillage||id.equals("bywater"));}
        int mealsServed;
        boolean regional;
        List<Resident> visitors=new ArrayList<>();
        int socialDay=-1,familyDay=-1;
        Place meeting, inn, innDoor;
        transient Place alarmAt;
        transient long alarmUntil;
        transient long nextSurvey;
        transient Lodging newWorkshopBed;
        int newCitizens;
        Set<Long> restored=new HashSet<>();
        Set<Long> interiors=new HashSet<>();
        Set<Long> compactHalls=new HashSet<>();
        Set<Long> workshopDetails=new HashSet<>();
        Set<Long> apartments=new HashSet<>();
        Set<Long> citadel=new HashSet<>();
        transient Object boundHouses;
        Set<Place> villageBeds=new LinkedHashSet<>();
        transient List<Place> innSeats;
        Map<BuildingUse,Place> completedSites=new EnumMap<>(BuildingUse.class);
        transient boolean linked;
        boolean millOperating, granaryOperating, villageProjectsInitialized;
        int millX, millZ;
        int lastBakeryHour=-1;
        List<Resident> residents=new ArrayList<>();
        Map<String,Integer> wallets=new HashMap<>();
        private Town() {} // Gson applies field defaults to older saves.
        Town(String id,String name,String culture,int x,int z,boolean river) {
            this.id=id; this.name=name; this.culture=culture; ruler=culture; this.x=x; this.z=z; riverside=river;
            for (Good g:Good.values()) if(!g.specialty())add(g,18);
            for (String role: List.of("miller","smith","innkeeper")) wallets.put(role,160);
        }
        int distance(int px,int pz) { return (int)Math.hypot((double)x-px,(double)z-pz); }
        String merchant(Good g) {
            return switch(g) { case GRAIN,FLOUR -> "miller"; case TOOLS,STONE,ORE -> "smith"; default -> "innkeeper"; };
        }
        int guildDay=-1,guildCount;
        int retail(Good g,Citizen c,int hour){
            return Math.max(resaleFloor(g,c.skill),quote(g,c.skill,true,hour)-c.guild.discount(c,this));
        }
        int resaleFloor(Good g,int skill){
            // Trading itself can increase skill before an immediate resale.
            return priceAt(g,Math.min(60,skill+1),false,0,get(g)-1)+1;
        }
        int supplyCost(Good g,int count,int hour){
            int cost=0;
            for(int i=0;i<count;i++)cost+=priceAt(g,0,true,hour,Math.max(0,get(g)-i));
            return cost;
        }
        int quote(Good g,int skill,boolean buy,int hour) {
            return priceAt(g,skill,buy,hour,get(g));
        }
        private int priceAt(Good g,int skill,boolean buy,int hour,int stock){
            int scarcity=Math.clamp(35-stock,-24,36);
            int price=Math.max(2,g.base+(g.base*scarcity)/48);
            if(buy) return Math.max(2,price+2+tax-Math.min(2,skill/20)-(fairUntil>hour?1:0));
            return Math.max(1,price-2+Math.min(1,skill/20));
        }
    }
    Plot claim(Citizen c,Town t,int x,int y,int z){
        var local=c.plots.stream().filter(v->v.town.equals(t.id)).toList();
        if(!local.isEmpty()){
            require(t.external&&!t.fixedCity&&c.founded.equals(t.id),"У вас уже есть местный участок.");
            require(local.size()<3,"В деревне можно иметь три участка.");
            require(local.stream().allMatch(q->q.trade!=null),"Сначала откройте дело на свободной земле.");
        }
        require(t.distance(x,z)>=18 && t.distance(x,z)<=54,"Выберите участок в 18–54 блоках от центра.");
        for(Citizen other:citizens.values()) for(Plot q:other.plots)
            require(Math.abs(q.x-x)>12 || Math.abs(q.z-z)>12,"Участки пересекаются.");
        require(!t.estate.reserved(x,z,6),"Участок пересекается с общинной постройкой.");
        require(c.coins>=45,"Не хватает серебра."); c.coins-=45; t.treasury+=45;
        Plot p=new Plot(); p.town=t.id; p.x=x; p.y=y; p.z=z; c.plots.add(p); c.select(p);
        c.note("Получена земля в "+t.name+" у "+x+", "+z+".");
        return p;
    }
    static class Plot extends Stock {
        String town, worker="";
        int x,y,z; boolean watermill;
        boolean selected;
        Trade blueprint;
        boolean openDoors;
        Map<String,String> granteeNames=new HashMap<>();
        Map<String,Domain.Role> grants=new HashMap<>();
        Trade trade;
        boolean manager;
    }
    enum Terms { SUPPLY, PURCHASE, FREIGHT }
    static class Contract {
        int id, quantity, price, next, period, ends, delivered, missed;
        Place source;
        String town;
        Good good;
        Terms terms;
    }
    static class Citizen {
        Campaign.Writ writ;
        Rings.Journal rings=new Rings.Journal();
        Council.Reserve reserve=new Council.Reserve();
        Legends.Journal legends=new Legends.Journal();
        Bell.Record bell=new Bell.Record();
        int nextWrit;
        int errandXp(int base){
            return history.xp(Chronicle.Source.ERRAND,base+legends.bonus(Legends.Keeping.ARCHIVE)+hero.paths.points(Paths.Effect.ERRAND));
        }
        int marketXp(boolean discounted){
            int bonus=legends.bonus(Legends.Keeping.ROAD)+hero.paths.points(Paths.Effect.TRADE)+(discounted?hero.paths.points(Paths.Effect.ERRAND):0);
            return history.xp(Chronicle.Source.MARKET,10+bonus);
        }
        int fateBonus(Paths.Effect effect){
            var ability=switch(effect){
                case BARGAIN -> Hero.Stat.CHARISMA;
                case RUMOR -> Hero.Stat.WISDOM;
                case LOCK -> Hero.Stat.DEXTERITY;
                default -> throw new IllegalArgumentException("Not a fate check: "+effect);
            };
            return 2+hero.mod(race,ability)+(effect==Paths.Effect.BARGAIN?skill/15:0)+hero.paths.points(effect);
        }
        Merchants guild=new Merchants();
        Post post=new Post();
        Exchange.Account account=new Exchange.Account();
        WaysideInn.Guest guest=new WaysideInn.Guest();
        RedBook.Pages pages=new RedBook.Pages();
        Justice.Record law=new Justice.Record();
        int coins=100, skill, sorties;
        Craft.Journal craft=new Craft.Journal();
        Tales.Log tales=new Tales.Log();
        Wild.Journal wild=new Wild.Journal();
        Hero hero=new Hero();
        Chronicle history=new Chronicle();
        String dealTown="";
        Set<String> lore=new LinkedHashSet<>();
        String preparedArt="",previousArt="";
        int dealPercent;
        long pickAgain,bargainAgain,dealUntil,rumorAgain;
        String oath="", escort="", companion="", race="", origin="", founded="";
        boolean choosingOrigin, originFactionSynced;
        String firstTown="";
        boolean firstPaid;
        Set<String> discovered=new LinkedHashSet<>();
        Map<String,Integer> debts=new HashMap<>();
        Map<String,Integer> trust=new HashMap<>(), standing=new HashMap<>(), investments=new HashMap<>();
        List<Plot> plots=new ArrayList<>();
        void select(Plot chosen){
            require(plots.contains(chosen),"Чужой участок.");
            for(var q:plots)if(q.town.equals(chosen.town))q.selected=q==chosen;
        }
        Plot active(String town){
            Plot first=null;
            for(var q:plots)if(q.town.equals(town)){
                if(q.selected)return q;
                if(first==null)first=q;
            }
            return first;
        }
        List<Contract> contracts=new ArrayList<>();
        List<String> journal=new ArrayList<>();
        void note(String s) { append(journal,s,18); }
        void credit(Town t,int v) {
            trust.merge(t.id,history.trust(this,t,v),(a,b)->Math.clamp(a+b,-100,100));
            standing.merge(t.ruler,v,(a,b)->Math.clamp(a+b,-100,100));
        }
    }
    enum BuildingUse { HOUSE, MILL, GRANARY }
    static class VillageProject {
        BuildingUse use;
        String builder;
        int wood, stone, bread, worked, lastWorkHour=-1, doorX, doorZ;
    }
    record Delivery(int tripId, String from, Good good, int quantity, int stockBefore, int stockAfter, int hour) {}

    record Batch(int hour, int drawn, int consumed, int loaves) {}

    enum Passage { ROAD, RIVER, ARMY, RELIEF }
    static class Trip {
        String destinationPower="";
        Place source;
        int fromReign,toReign,toll;
        boolean fortSupply, northTrade, riverTrade, fishRoad, westTrade;
        int id,start,end,load,guards,price,paid,leg;
        String from,to,owner="",driver,escort="", faction="";
        boolean riskResolved, escorted, atCityGate;
        Good good;
        Passage kind;
        double progress(double hour) { return Math.clamp((hour-start)/(end-start),0,1); }
    }

    Map<Long,WaysideInn.Site> inns=new LinkedHashMap<>();
    RedBook book=new RedBook();
    Justice justice=new Justice();
    Set<Long> cleaned=new HashSet<>();
    int hour, serial, schema=1;
    long lastTick;
    transient boolean localBakeryEnabled;
    String dimension;
    Map<String,Town> towns=new LinkedHashMap<>();
    long postSerial;
    Exchange exchange=new Exchange();
    Map<String,Citizen> citizens=new HashMap<>();
    List<Trip> trips=new ArrayList<>();
    Map<String,Integer> diplomacy=new HashMap<>();
    List<String> news=new ArrayList<>();
    static void require(boolean condition,String message) { if(!condition) throw new IllegalArgumentException(message); }
    static <T> void append(List<T> list,T s,int limit) {
        if(list.size()>=limit) list.removeFirst();
        list.add(s);
    }
    void report(String s) { append(news,"День "+(hour/24+1)+", "+hour%24+" ч. "+s,24); }
    Citizen citizen(String uuid) { return citizens.computeIfAbsent(uuid,k->new Citizen()); }
    Town nearest(int x,int z) { return towns.values().stream().min(Comparator.comparingInt(t->t.distance(x,z))).orElseThrow(); }
    String key(String a,String b) { return a.compareTo(b)<0?a+"|"+b:b+"|"+a; }
    int relations(String a,String b) { return a.equals(b)?100:diplomacy.getOrDefault(key(a,b),a.equals("mordor")||b.equals("mordor")?-60:20); }
    void found(boolean middleEarth,int x,int z) {
        dimension=middleEarth?"lotr:middle_earth":"minecraft:overworld";
        town("shire","Ширский рынок","shire",x,z,0,0,true);
        town("bree","Торжище Бри","bree",x,z,middleEarth?13440:180,middleEarth?512:32,false);
        town("halls","Чертоги Синих гор","dwarves",x,z,middleEarth?-23680:-160,middleEarth?-14080:96,false);
        town("ford","Гондорская переправа","gondor",x,z,middleEarth?79360:320,middleEarth?75520:112,true);
        town("watch","Дозор Итилиэна","gondor",x,z,middleEarth?80640:396,middleEarth?74880:32,false);
        town("ash","Мордорский редут","mordor",x,z,middleEarth?98560:512,middleEarth?62720:128,false);
        towns.get("shire").add(Good.GRAIN,60);
        towns.get("bree").fixedCity=middleEarth;
        towns.get("bree").add(Good.TOOLS,28);
        towns.get("halls").add(Good.ORE,35);
        addHarbour();
        report("Из Шира в Бри отправляют хлебное зерно.");
    }
    void addHarbour() {
        if(towns.containsKey("quay")) return;
        Town ford=towns.get("ford");
        boolean real=dimension.equals("lotr:middle_earth");
        town("quay","Пристань Андуина","gondor",ford.x,ford.z,real?1152:40,real?1792:120,true);
        towns.get("shire").riverside=false;
    }
    void openMine() {
        if(towns.containsKey("mine")) return;
        Town halls=towns.get("halls");
        int dx=96,dz=72;
        if(dimension.equals("lotr:middle_earth")) {
            dx=1024; dz=512;
            while(StaticMap.nearCity(halls.x+dx-65,halls.z+dz-65,halls.x+dx+65,halls.z+dz+65,300))dx+=512;
        }
        town("mine","Лагерь старателей","dwarves",halls.x,halls.z,dx,dz,false);
        Town camp=towns.get("mine"); camp.goods.clear(); camp.add(Good.ORE,24);
        camp.housing=4; camp.guards=2; camp.treasury=300;
        camp.residents.removeIf(v->v.job.equals("miller") || v.job.equals("smith"));
    }
    void town(String id,String name,String culture,int x,int z,int dx,int dz,boolean river) {
        Town t=new Town(id,name,culture,x+dx,z+dz,river);
        towns.put(id,t);
        String[] names=switch(culture) {
            case "shire" -> new String[]{"Мило","Белла","Роза","Том"};
            case "dwarves" -> new String[]{"Борин","Диса","Нарви","Фрар"};
            case "mordor" -> new String[]{"Луг","Музг","Шаграт","Гриш"};
            case "rohan" -> new String[]{"Хама","Гарульф","Хильд","Херубранд"};
            case "gondor" -> new String[]{"Дуилин","Барахир","Иорет","Хиргон"};
            case "elven" -> new String[]{"Линдор","Оргалад","Мэриэль","Финлас"};
            case "east" -> new String[]{"Ардан","Керим","Сарин","Айла"};
            case "harad" -> new String[]{"Фарид","Махир","Ясмин","Рашид"};
            case "jungle" -> new String[]{"Тари","Кай","Нари","Орек"};
            case "snow" -> new String[]{"Эйрик","Ингри","Торен","Фрейда"};
            default -> new String[]{"Эдрик","Ивор","Алвин","Мара"};
        };
        String[] jobs={"farmer","builder","miller","smith"};
        for(int i=0;i<jobs.length;i++) t.residents.add(new Resident("r"+(++serial),names[i],jobs[i],i));
    }
}


