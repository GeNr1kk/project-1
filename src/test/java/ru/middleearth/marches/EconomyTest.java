package ru.middleearth.marches;

import com.google.gson.Gson;
import static ru.middleearth.marches.Realm.*;

public final class EconomyTest {
    private static final Gson JSON=new Gson();
    static Realm fresh() { Realm r=new Realm(); r.found(false,0,0); return r; }
    static void check(boolean ok,String what) { if(!ok) throw new AssertionError(what); }

    static void council(){
        var c=JSON.fromJson("{}",Citizen.class);
        int hybrids=0;
        for(int n=0;n<Lore.SIZE;n++)c.lore.add(Lore.id(n));
        for(int shadow:new int[]{0,34,35,74,75,100})for(var past:Chronicle.Past.values()){
            c.history.past=past;c.rings.corruption=shadow;
            for(int s=0;s<6;s++){
                var base=Council.profile(c,s,false);var gear=Council.profile(c,s,true);
                assert gear.total()==base.total()+1;
                assert base.taint()==(shadow<35?0:shadow<75?1:2)*(s<2?-1:s==5?1:0);
            }
            for(var a:Lore.Art.values()){
                int n=Lore.node(a),other=Lore.partner(n);
                if(other>=0)hybrids++;
                int[] stats={1,2,3,4,5,6};
                var q=Council.plan(c.lore,a,i->stats[i],true,shadow);
                assert q.school()==Math.max(Lore.school(n),other);
                assert q.bonus()==Lore.casting(c.lore,a,i->stats[i],true);
                assert q.cost()>0&&q.cost()<=Council.CAP&&q.cooldown()==Lore.ticks(c.lore,a);
                int pass=0;for(int i=1;i<=20;i++)if(new Check(i,q.bonus(),a.dc).passed())pass++;
                assert q.chance()==pass*5;
                var pool=new Council.Reserve();
                assert pool.spend(a,q,100)&&!pool.spend(a,q,101);
                assert pool.available(109)==100-q.cost()&&pool.available(110)==101-q.cost();
                assert pool.waitFor(a,100+q.cooldown())==0;
                pool.focus=0;pool.stamp=2000;
                assert !pool.spend(a,q,2000)&&pool.available(3000)==100;
            }
        }
        assert hybrids>0;
        var a=Lore.Art.ESTEL;var q=Council.plan(c.lore,a,i->1,false,0);
        assert c.reserve.spend(a,q,10);
        var restored=JSON.fromJson(JSON.toJson(c),Citizen.class);
        assert restored.reserve.focus==100-q.cost()&&restored.reserve.waitFor(a,11)==q.cooldown()-1;
        System.out.println("PASS White Council "+Lore.Art.values().length+" spells, all pasts, six corruption levels, hybrid D20, cost, recovery and reload");
    }
    static void lore(){
        council();
        var c=JSON.fromJson("{}",Citizen.class);
        check(c.lore.isEmpty()&&Lore.prepared(c)==null,"old character migration");
        var ids=new java.util.HashSet<String>();
        var names=new java.util.HashSet<String>();
        int active=0;
        for(int school=0;school<Lore.SCHOOLS.size();school++){
            int root=school*9;
            var art=Lore.art(root);
            check(Lore.bonus(c.lore,art)==0,"school isolation");
            check(Lore.available(c.lore,root)&&!Lore.available(c.lore,root+8),"entry conditions");
            int spent=0;
            for(int i:new int[]{0,1,3,5,2,4,6,7,8}){
                int n=root+i;
                if(i==2)check(!Lore.available(c.lore,root+7),"both paths required");
                check(Lore.available(c.lore,n)&&ids.add(Lore.id(n))&&names.add(Lore.name(n)),"invalid lore node "+n);
                check(!Lore.description(n).isBlank(),"skill description");
                c.lore.add(Lore.id(n));
                spent+=Lore.COST[i];
                if(Lore.art(n)!=null){
                    active++;check(Lore.node(Lore.art(n))==n,"skill lookup");
                    c.preparedArt=Lore.art(n).name();
                }
            }
            check(spent==31&&Lore.bonus(c.lore,art)==3&&Lore.ticks(c.lore,art)==art.cooldown*4/5,"mastery");
            c=JSON.fromJson(JSON.toJson(c),Citizen.class);
            check(Lore.prepared(c)==Lore.art(root+8)&&c.lore.size()==root+9,"lore save");
        }
        check(names.size()==54&&active==24,"tree size");
        System.out.println("PASS lore migration, 54 nodes, both paths, bonuses, 24 spells, persistence");
    }
    static void destinyMap(){
        var points=DestinyMap.NODES;
        check(points.length==Paths.NODES.size(),"complete map");
        var reachable=new java.util.HashSet<Integer>();
        for(int i=0;i<6;i++)reachable.add(i*9);
        int count;
        do{
            count=reachable.size();
            for(var e:DestinyMap.EDGES)if(reachable.contains(e.from()))reachable.add(e.to());
        }while(reachable.size()>count);
        for(int i=0;i<points.length;i++){
            var p=points[i];
            check(reachable.contains(i)&&p!=null,"reachable skill "+i);
            check(Math.abs(p.y())+p.r()*1.4<400&&Math.abs(p.x())+p.r()*1.4<800,"overview bounds "+i);
            for(int j=0;j<i;j++){
                var q=points[j];
                check(Math.hypot(p.x()-q.x(),p.y()-q.y())>p.r()+q.r(),"overlap "+i+" / "+j);
            }
            for(var label:DestinyMap.LABELS){
                double dx=Math.max(0,Math.abs(label.x()-p.x())-96);
                double dy=Math.max(0,Math.abs(label.y()-p.y())-21);
                check(Math.hypot(dx,dy)>p.r(),"label covers "+i);
            }
        }
        System.out.println("PASS celestial map: 360 reachable, distinct and visible skills");
    }
    static void paths(){
        destinyMap();
        SkillIconTest.run();
        MagicTest.run();
        JusticeTest.run();
        var h=JSON.fromJson("{\"level\":2,\"skills\":8}",Hero.class);
        check(h.paths!=null&&h.paths.available(0)&&!h.paths.available(8),"0.8 migration");
        check(!h.paths.buy(h,-1,true)&&!h.paths.buy(h,360,true),"paths bounds");
        check(!h.paths.buy(h,8,true)&&h.skills==8,"creative prerequisites");
        h.skills=0;
        check(!h.paths.buy(h,0,false)&&!h.paths.known(0),"insufficient points");
        h.skills=132;
        var keys=new java.util.HashSet<String>();
        var names=new java.util.HashSet<String>();
        check(Paths.NODES.size()==360&&Paths.ALL.size()==6,"six paths");
        for(int base=0;base<54;base+=9){
            int before=h.skills;
            for(int i:new int[]{0,1,3,5,2,4,6,7,8}){
                int n=base+i;
                var node=Paths.NODES.get(n);
                check(keys.add(node.id())&&names.add(node.name())&&!node.description().isEmpty(),"unique path node");
                if(i==5)check(!h.paths.buy(h,base+7,false),"both branches required");
                double old=h.paths.bonus(node.effect());
                check(h.paths.buy(h,n,false)&&!h.paths.buy(h,n,false),"one purchase "+n);
                check(h.paths.bonus(node.effect())==old+node.amount(),"effect "+n);
            }
            check(before-h.skills==22,"path cost");
        }
        var copy=JSON.fromJson(JSON.toJson(h),Hero.class);
        for(int n=0;n<54;n++)check(copy.paths.known(n),"saved node "+n);
        check(copy.skills==0&&copy.paths.points(Paths.Effect.LOCK)==3
            &&copy.paths.points(Paths.Effect.LOCK_TIME)==-2&&copy.paths.points(Paths.Effect.DURATION)==60,"totals");
        var creative=new Hero();
        check(creative.paths.buy(creative,0,true)&&creative.skills==4,"creative free");
        for(int n=54;n<360;n++){
            var node=Paths.NODES.get(n);
            check(keys.add(node.id())&&names.add(node.name())&&node.amount()!=0,"distinct "+n);
        }
        for(int combination=0;combination<64;combination++){
            var test=JSON.fromJson(JSON.toJson(h),Hero.class);
            var tree=test.paths;
            test.skills=168;
            for(int school=0;school<6;school++){
                check(Paths.partners(school).length==2,"two allies");
                int start=Paths.root(school,(combination>>school)&1);
                check(tree.available(start)&&!tree.available(start+8),"open fork");
                for(int n=start;n<start+9;n++){
                    var node=Paths.NODES.get(n);
                    double old=tree.bonus(node.effect());
                    check(tree.buy(test,n,false)&&!tree.buy(test,n,false),"single purchase "+n);
                    check(tree.bonus(node.effect())==old+node.amount(),"specialty bonus "+n);
                    check(!tree.buy(test,Paths.opposite(n),true),"exclusive choice");
                }
            }
            for(int n=Paths.HYBRID;n<180;n++){
                var node=Paths.NODES.get(n);
                double old=tree.bonus(node.effect());
                check(tree.buy(test,n,false)&&!tree.buy(test,n,false),"shared purchase "+n);
                check(tree.bonus(node.effect())==old+node.amount(),"shared bonus "+n);
            }
            check(test.skills==0,"legacy cost");
            test.skills=330;
            for(int n=Paths.CROWN;n<360;n++){
                int group=(n-Paths.MASTERY)/6;
                if(Paths.mastery(n)&&(group%2)!=((combination>>(group/2))&1)){
                    check(!tree.buy(test,n,true),"blocked mastery "+n);
                    continue;
                }
                var node=Paths.NODES.get(n);
                double before=tree.bonus(node.effect());
                check(tree.buy(test,n,false)&&!tree.buy(test,n,false),"advanced purchase "+n);
                check(tree.bonus(node.effect())==before+node.amount(),"advanced effect "+n);
            }
            check(test.skills==0&&Paths.HERO_MAX==270,"total cost and capacity");
            var restored=JSON.fromJson(JSON.toJson(test),Hero.class);
            for(int n=0;n<360;n++)check(tree.known(n)==restored.paths.known(n),"restored "+n);
            check(tree.points(Paths.Effect.SNEAK)<=70&&tree.points(Paths.Effect.WATER)<=80,"vanilla limits");
            check(tree.points(Paths.Effect.LOCK_TIME)>-5&&tree.points(Paths.Effect.RETRY)>-60
                &&tree.points(Paths.Effect.RUMOR_TIME)>-20,"positive cooldowns");
        }
        for(int n=Paths.CROWN;n<360;n++)check(!creative.paths.buy(creative,n,true),"missing foundation "+n);
        var courier=new Citizen();
        courier.hero=JSON.fromJson(JSON.toJson(h),Hero.class);
        check(courier.hero.paths.buy(courier.hero,Paths.CROWN,true),"advance veteran");
        check(courier.errandXp(60)==62&&courier.marketXp(false)==15&&courier.marketXp(true)==17,"earned bonus only");
        var last=new Hero();
        last.skills=1;
        check(last.paths.buy(last,0,false)&&!last.paths.buy(last,9,false)&&last.skills==0,"last point once");
        var pair=new Hero();
        var t=pair.paths;
        for(int n:new int[]{0,1,3,45,46,48,54,144,162,163,55,56,57,58,59,60,61,62})
            check(t.buy(pair,n,true),"path to alliance "+n);
        check(!t.buy(pair,164,true),"second mastery required");
        for(int n=145;n<=152;n++)check(t.buy(pair,n,true),"second mastery");
        check(!t.buy(pair,164,false)&&pair.skills==4,"one short");
        var c=new Citizen();
        c.hero=pair;
        int bonus=c.fateBonus(Paths.Effect.BARGAIN);
        pair.skills++;
        check(t.buy(pair,164,false)&&pair.skills==0&&c.fateBonus(Paths.Effect.BARGAIN)==bonus+1,"D20 capstone");
        System.out.println("PASS 360 paths, both choices, alliance costs, D20, persistence and migration");
    }

    static void heroProgress(){
        Citizen old=JSON.fromJson("{\"race\":\"Эльф\",\"lore\":[\"Eldar:0\"]}",Citizen.class);
        Hero h=old.hero;
        check(h.level==1 && h.points==6 && h.skills==4 && old.lore.contains("Eldar:0"),"old save");
        for(String race:java.util.List.of("Человек","Хоббит","Гном","Эльф","Орк")){
            int sum=0;
            for(var stat:Hero.Stat.values())sum+=Hero.race(race,stat);
            check(sum==3,"race bonus "+race);
        }
        check(h.magic(old.race,1)==3&&h.magic(old.race,0)==2,"race magic");
        check(!h.allocate(old.race,new int[]{-1,0,0,0,0,0,0}),"negative allocation");
        check(!h.allocate(old.race,new int[]{7,0,0,0,0,0,0})&&h.points==6,"overspend");
        check(h.allocate(old.race,new int[]{0,0,2,1,0,3,0})&&h.points==0&&h.magic(old.race,0)==3,"commit");
        check(h.gain(99)==0&&h.gain(121)==2&&h.level==3&&h.points==2&&h.skills==12&&h.xp==0,"multi-level");
        check(!h.learn(13,false)&&h.learn(5,false)&&h.skills==7&&h.learn(7,true)&&h.skills==7,"skill costs");
        Hero migrated=JSON.fromJson(JSON.toJson(old),Citizen.class).hero;
        check(migrated.skills==7&&migrated.level==3&&migrated.mod(old.race,Hero.Stat.CONSTITUTION)==1,"hero save");
        check(h.gain(Integer.MAX_VALUE)==47&&h.gain(100)==0&&h.level==50&&h.xp==0,"level cap");
        check(!h.allocate(old.race,new int[]{0,0,0,0,9,0,0}),"score cap");
        check(h.allocate(old.race,new int[]{0,0,0,0,8,0,0})&&h.score(old.race,Hero.Stat.WISDOM)==20,"score max");
        check(new Hero().skills+4*(Hero.CAP-1)>=Lore.SCHOOLS.size()*java.util.Arrays.stream(Lore.COST).sum(),"foundations reachable");
        System.out.println("PASS hero migration, races, allocation, level cap, spell points and saves");
    }
    static boolean handIn(Town t,Resident v,int hour){
        return Routine.deliver(v,hour,p->{t.add(p.good(),p.amount());return true;});
    }
    static void generations(){
        var r=fresh();
        var t=r.towns.get("shire");t.atlasVillage=true;
        Society.seed(t);
        var a=t.residents.get(0);var b=t.residents.get(2);
        for(var v:t.residents)v.lodging=new Lodging(new Place(0,0,0),new Place(v.home,0,0),true);
        var sibling=t.residents.get(1);
        a.bonds.put(sibling.id,100);sibling.bonds.put(a.id,100);
        Lineage.advance(r,t,1);check(a.spouse.isEmpty(),"no close kin marriage");
        a.bonds.put(b.id,70);b.bonds.put(a.id,70);
        Lineage.advance(r,t,2);
        check(a.spouse.equals(b.id)&&b.spouse.equals(a.id),"mutual marriage");
        t.housing=4;
        Lineage.advance(r,t,6);check(t.residents.size()==4,"no housing");
        t.housing=6;t.goods.clear();
        Lineage.advance(r,t,7);check(t.residents.size()==4,"no bread");
        t.add(Good.BREAD,12);t.fixedCity=true;
        Lineage.advance(r,t,8);check(t.residents.size()==4,"fixed city");
        t.fixedCity=false;
        Lineage.advance(r,t,9);Lineage.advance(r,t,9);
        var child=t.residents.getLast();
        check(t.residents.size()==5&&child.minor()&&Lineage.parentOf(a,child)&&Lineage.parentOf(b,child),"one child");
        check(!Lineage.canMove(child)&&Routine.plan(child,null,20)==Routine.SLEEP,"child routine");
        var saved=JSON.fromJson(JSON.toJson(t),Town.class);
        Lineage.advance(r,saved,19);
        var next=saved.residents.getLast();
        check(next.minor()&&next.id.equals(child.id)&&!Lineage.eligible(next),"apprentice");
        Lineage.advance(r,saved,27);
        check(saved.residents.size()==5&&!next.minor()&&next.job.equals(next.apprenticeship)
              &&Lineage.related(next,sibling)&&Lineage.related(next,t.residents.get(3)),"adult with both lineages");
        System.out.println("PASS generations, housing, inheritance, reload, kinship");
    }
    static void society(){
        var town=fresh().towns.get("shire");
        check(Society.seed(town)&&!Society.seed(town),"init exactly once");
        var a=town.residents.get(0);var b=town.residents.get(1);var c=town.residents.get(2);
        check(Society.kin(a,b)&&!Society.kin(a,c),"family groups");
        a.trait=Society.Trait.WARM;b.trait=Society.Trait.QUIET;
        a.lastSupperDay=b.lastSupperDay=0;
        check(Society.evening(town,21)&&!Society.evening(town,22),"one social update");
        check(Society.affinity(a,b)>45&&Society.affinity(a,b)==Society.affinity(b,a),"reciprocal");
        c.trait=Society.Trait.PROUD;b.trait=Society.Trait.BLUNT;
        for(int i=0;i<50;i++)Society.meet(c,b,false);
        check(Society.affinity(b,c)==-100,"bounded rivalry");
        var saved=JSON.fromJson(JSON.toJson(town),Town.class);
        check(!Society.seed(saved)&&saved.residents.get(0).outfit==a.outfit
            &&Society.affinity(saved.residents.get(1),saved.residents.get(2))==-100,"persistent social data");
        var family=new Town("wold","Wold","rohan",0,0,false);
        for(int i=0;i<3;i++){
            var child=new Resident("kin"+i,"test","farmer",4+i);child.origin="rohan";family.residents.add(child);
        }
        Society.seed(family);
        check(family.residents.get(2).parent.equals("kin0")&&!Society.seed(family),"family tree");
        System.out.println("PASS families, traits, relationships and clothing");
    }
    static void household(){
        var t=new Town("wold","Wold","rohan",0,0,false);
        var v=new Resident("f","Traveller","farmer",0);
        check(Routine.clock(72,0)==78&&Routine.clock(72,18000)==72,"sunrise and midnight");
        check(Routine.plan(v,Profession.FARMER,6)==Routine.WORK&&Routine.plan(v,Profession.FARMER,15)==Routine.FREE,"end shift");
        check(Routine.plan(v,Profession.FARMER,22)==Routine.SLEEP&&Routine.plan(v,Profession.FARMER,5)==Routine.SLEEP,"sleep");
        check(!Routine.eat(t,v,17)&&!Routine.eat(t,v,21),"meal hours");
        int bread=t.get(Good.BREAD);
        check(Routine.eat(t,v,18)&&t.get(Good.BREAD)==bread-1,"one supper");
        check(Routine.meals(t)==1&&t.get(Good.BREAD)==bread-1,"no duplicate evening charge");
        v.lodging=new Lodging(new Place(1,2,3),new Place(3,2,4),true);
        v=JSON.fromJson(JSON.toJson(v),Resident.class);
        check(!Routine.eat(t,v,19)&&v.lodging.bed(),"saved bed and meal");
        v.employer="hire";check(Routine.plan(v,Profession.FARMER,10)==Routine.FREE,"hiring priority");
        v.employer="";t.goods.clear();
        check(!Routine.eat(t,v,42)&&v.lastSupperDay==0,"empty inn");
        v.workplace=new Place(1,2,3);v.atWorkHour=30;
        check(Profession.FARMER.order(t,v,30)&&t.get(Good.GRAIN)==0,"in transit");
        v=JSON.fromJson(JSON.toJson(v),Resident.class);
        check(Routine.plan(v,Profession.FARMER,42)==Routine.DELIVER&&Routine.plan(v,Profession.FARMER,47)==Routine.SLEEP,"delivery priority and rest");
        check(!Routine.deliver(v,54,p->false)&&v.parcel.amount()==3,"full chest");
        v.atWorkHour=54;
        check(!Profession.FARMER.order(t,v,54),"unfinished order survives overnight");
        check(handIn(t,v,54)&&!handIn(t,v,54)&&t.get(Good.GRAIN)==3,"exactly one delivery");
        check(Profession.FARMER.order(t,v,54),"new order after delivery");
        v.relocate(t);
        check(v.lodging==null&&v.parcel==null&&t.get(Good.GRAIN)==6,"old town keeps goods");
        System.out.println("PASS sleep, inns, deliveries, blocked stock, migration and reload");
    }
    static void professions(){
        var mine=new Town("west_gate","Moria","dwarves",0,0,false);
        mine.goods.clear();mine.fixedCity=true;
        var v=JSON.fromJson("{\"job\":\"farmer\"}",Resident.class);
        check(v.lastOrderDay==-1&&v.employer.isEmpty()&&v.workplace==null,"old save migration");
        var miner=Profession.of(mine,v);
        check(miner==Profession.MINER&&miner.shift(6)&&!miner.shift(15)&&miner.shift(30),"local shifts");
        check(!miner.order(mine,v,6),"no workplace");
        v.workplace=new Place(1,88,2);
        check(!miner.order(mine,v,6),"no remote orders");
        v.atWorkHour=6;
        check(miner.order(mine,v,6)&&handIn(mine,v,6)&&mine.get(Good.ORE)==3,"ore delivery on day zero");
        v=JSON.fromJson(JSON.toJson(v),Resident.class);
        check(v.atWorkHour==-1&&v.workplace.y()==88,"save slot but not presence");
        v.atWorkHour=12;
        check(!miner.order(mine,v,12),"saved daily cap");
        v.atWorkHour=30;v.employer="a";
        check(!miner.order(mine,v,30),"hired workers excluded");
        v.employer="";v.job="smith";v.atWorkHour=33;
        check(Profession.SMITH.order(mine,v,33)&&handIn(mine,v,33)&&mine.get(Good.ORE)==1&&mine.get(Good.TOOLS)==2,"smith batch");
        v.atWorkHour=57;
        check(!Profession.SMITH.order(mine,v,57)&&mine.get(Good.ORE)==1,"no partial consumption");
        mine.add(Good.ORE,1);mine.add(Good.TOOLS,77);
        check(!Profession.SMITH.order(mine,v,57)&&mine.get(Good.ORE)==2,"stock limit");
        mine.add(Good.TOOLS,-1);
        check(Profession.SMITH.order(mine,v,57)&&handIn(mine,v,57),"later retry");
        v.job="miller";
        check(Profession.of(mine,v)==Profession.COOK,"dwarven kitchen");
        var village=new Town("bywater","Bywater","shire",0,0,false);
        village.goods.clear();village.add(Good.GRAIN,3);v.atWorkHour=81;
        check(!Profession.MILLER.order(village,v,81),"mill prerequisite");
        village.millOperating=true;
        check(Profession.MILLER.order(village,v,81)&&handIn(village,v,81)&&village.get(Good.FLOUR)==3,"grinding");
        village.id="minas_tirith";v.atWorkHour=105;
        check(Profession.of(village,v)==Profession.BAKER&&!Profession.BAKER.order(village,v,105),"only physical oven");
        v.leaveWorkplace();
        check(v.workplace==null&&v.lastOrderDay==3&&v.atWorkHour==-1,"migration clears site only");
    }
    static void hornburg(){
        var r=fresh();
        r.town("edoras","Эдорас","rohan",48704,53568,0,0,false);
        r.town("helms_deep","Хорнбург","rohan",40890,49141,0,0,false);
        var a=r.towns.get("edoras");var b=r.towns.get("helms_deep");
        a.add(Good.GRAIN,40);a.add(Good.WOOL,10);
        int stock=a.get(Good.GRAIN),money=b.treasury;
        r.hour=6;FortSupply.tick(r);
        var grain=r.trips.stream().filter(j->j.fortSupply&&j.good==Good.GRAIN).findFirst().orElseThrow();
        check(a.get(Good.GRAIN)==stock-grain.load&&b.treasury<money,"fort reserves shipment");
        r.hour=12;FortSupply.tick(r);
        check(r.trips.stream().filter(j->j.fortSupply).count()==2,"one convoy per good");
        var copy=JSON.fromJson(JSON.toJson(r),Realm.class);
        copy.hour=17;WorldEconomy.advance(copy);
        var fort=copy.towns.get("helms_deep");
        check(fort.fortShipments==2&&fort.fortGrain==b.fortGrain+grain.load,"delivery after reload");
        WorldEconomy.advance(copy);
        check(fort.fortShipments==2,"delivery once");
        b.ruler="mordor";
        for(var j:r.trips)if(j.fortSupply)FortSupply.arrive(r,j,a,b);
        check(b.fortShipments==0&&a.get(Good.GRAIN)==stock&&b.treasury>=money,"closed route refund");
        b.fortGrain=b.fortWool=b.fortShortage=0;
        int guards=b.guards;
        r.hour=24;FortSupply.tick(r);r.hour=36;FortSupply.tick(r);
        check(b.guards==guards-1,"two missed shifts");
    }
    static void delving(){
        var r=fresh();
        var t=Delving.found(r);
        check(t.fixedCity&&t.residents.size()==12,"fixed halls");
        r.hour=9;Delving.work(r,t);
        check(t.hallMined==0&&t.hallForged==0,"no stations");
        t.hallStations=4095;
        t.residents.get(0).employer="away";
        Delving.work(r,t);
        check(t.hallMined==6&&t.hallForged==4&&t.get(Good.ORE)==16&&t.get(Good.WOOD)==14,"staffed production");
        t.add(Good.WOOD,-14);Delving.work(r,t);
        check(t.hallForged==4,"fuel shortage");
        r.town("west_gate","Врата","dwarves",41536,18368,0,0,false);
        var gate=r.towns.get("west_gate");
        int coins=gate.treasury+t.treasury;
        t.hallStations=0;r.hour=18;Delving.work(r,t);
        check(t.hallSold==4&&gate.get(Good.TOOLS)==22&&t.get(Good.WOOD)==8&&coins==gate.treasury+t.treasury,"gate accounting");
        var copy=JSON.fromJson(JSON.toJson(r),Realm.class);
        var town=copy.towns.get(Delving.CITY);
        check(town.hallForged==4&&town.hallMined==12&&town.hallSold==4,"hall reload");
        gate.add(Good.TOOLS,58);gate.add(Good.FLOUR,-gate.get(Good.FLOUR));
        var supplier=r.towns.get("shire");supplier.add(Good.FLOUR,32);
        r.hour=30;Delving.work(r,t);
        check(r.trips.stream().anyMatch(j->j.from.equals("west_gate")&&j.good==Good.TOOLS),"gate export");
        check(r.trips.stream().anyMatch(j->j.to.equals("west_gate")&&j.good==Good.FLOUR),"gate flour");
        System.out.println("PASS Moria workstations, fuel, staff, gate trade and reload");
    }
    static void northTrade(){
        var r=fresh();
        r.town("dale_city","Дейл","bree",83776,-14656,0,0,false);
        r.town("erebor","Эребор","dwarves",83648,-15424,0,0,false);
        var d=r.towns.get("dale_city");var e=r.towns.get("erebor");
        // Isolate the two treasuries from unrelated purchases by the global market.
        r.towns.keySet().removeIf(id->!NorthTrade.city(id));
        d.fixedCity=e.fixedCity=true;
        d.add(Good.GRAIN,24);
        int balance=e.treasury;
        r.hour=6;
        NorthTrade.depart(r);NorthTrade.depart(r);
        var wagon=NorthTrade.wagon(r,d.id);
        check(wagon!=null&&r.trips.size()==1&&wagon.end==12&&e.treasury==balance-48,"scheduled grain and escrow");
        check(d.get(Good.GRAIN)==30&&e.get(Good.GRAIN)==18,"no early delivery");
        var copy=JSON.fromJson(JSON.toJson(r),Realm.class);
        copy.hour=11;WorldEconomy.advance(copy);
        var mountain=copy.towns.get(e.id);
        check(mountain.northReceived==12&&mountain.northOutput==4&&mountain.northLoads==1,"reload grain and forge");
        check(NorthTrade.wagon(copy,e.id).load==4,"outbound tools");
        for(int i=0;i<6;i++)WorldEconomy.advance(copy);
        check(copy.towns.get(d.id).northReceived==4&&mountain.northLoads==1,"tools delivered once");
        wagon.escort="test";r.citizen("test").escort=""+wagon.id;
        r.diplomacy.put(r.key("bree","dwarves"),-60);
        r.hour=11;WorldEconomy.advance(r);
        check(r.citizen("test").escort.isEmpty()&&e.northLoads==0&&e.treasury==balance+e.tax+2&&NorthTrade.wagon(r,e.id)==null,"closed border refund");
        d.add(Good.TOOLS,-d.get(Good.TOOLS));int before=d.northOutput;
        r.hour=24;NorthTrade.work(r,d);
        check(d.northOutput==before+8,"hand harvest");
        d.northDisabled=1;e.northDisabled=2;int forged=e.northOutput;
        r.hour=36;NorthTrade.work(r,d);NorthTrade.work(r,e);
        check(d.northOutput==before+8&&e.northOutput==forged,"damaged workplaces");
        System.out.println("PASS Dale and Erebor shipments, costs, reload, embargo, harvest and forge");
    }
    static void riverTrade(){
        var r=fresh();
        r.town("long_lake","Эсгарот","bree",83392,-12480,0,0,true);
        r.town("thranduil_halls","Лесное королевство","elven",78144,-12352,0,0,false);
        r.hour=10;RiverTrade.tick(r);
        var copy=JSON.fromJson(JSON.toJson(r),Realm.class);
        var elves=copy.towns.get(RiverTrade.FOREST);
        var lake=copy.towns.get(RiverTrade.LAKE);
        check(elves.cellarBatch==6&&elves.get(Good.WINE)==0&&elves.riverside,"fermentation and gate migration");
        while(copy.hour<33)WorldEconomy.advance(copy);
        check(elves.wineBottled==0,"no premature wine");
        elves.pierDisabled=1;WorldEconomy.advance(copy);
        check(elves.wineBottled==0,"broken cellar");
        elves.pierDisabled=0;WorldEconomy.advance(copy);
        check(elves.wineBottled==6&&elves.cellarBatch==0,"one restored batch");
        while(copy.hour<38)WorldEconomy.advance(copy);
        var j=copy.trips.stream().filter(q->q.riverTrade&&q.good==Good.WINE).findFirst().orElseThrow();
        check(j.kind==Passage.RIVER&&j.load==4&&j.paid==48&&j.end==68,"barge manifest and price");
        var reload=JSON.fromJson(JSON.toJson(copy),Realm.class);
        while(reload.hour<68)WorldEconomy.advance(reload);
        check(reload.towns.get(RiverTrade.LAKE).get(Good.WINE)==4,"delivery after reload");
        check(reload.trips.stream().noneMatch(q->q.id==j.id),"completed boat removed");
        check(reload.towns.get(RiverTrade.FOREST).riverLoads>0,"fish delivered");
        copy.diplomacy.put(copy.key("bree","elven"),-70);
        while(copy.hour<69)WorldEconomy.advance(copy);
        check(lake.riverLoads==0&&lake.get(Good.WINE)==0&&copy.trips.stream().noneMatch(q->q.riverTrade),"river embargo");
        r.town("dale_city","Дейл","bree",83776,-14656,0,0,false);
        var port=r.towns.get(RiverTrade.LAKE);
        port.add(Good.FISH,19);r.hour=20;RiverTrade.tick(r);
        check(r.trips.stream().noneMatch(q->q.fishRoad),"keep fish reserve");
        port.add(Good.FISH,1);RiverTrade.tick(r);
        var fish=r.trips.stream().filter(q->q.fishRoad).findFirst().orElseThrow();
        check(fish.load==4&&port.get(Good.FISH)==16,"fish export");
        while(r.hour<fish.end)WorldEconomy.advance(r);
        var dale=r.towns.get("dale_city");
        check(dale.lastDelivery.tripId()==fish.id&&dale.lastDelivery.quantity()==4&&dale.get(Good.FISH)==2,
            "Dale receives four fish and serves two in the same hour");
        System.out.println("PASS river freight, fishing, cellar, shutdown, delivery and reload");
    }
    static void westRoad(){
        var r=fresh();
        r.town("hobbiton","Хоббитон","shire",704,-320,0,0,false);
        var h=r.towns.get("hobbiton");var b=r.towns.get("bree");
        b.fixedCity=true;
        h.add(Good.GRAIN,96);b.add(Good.GRAIN,96);
        r.hour=8;WestRoad.tick(r);
        check(h.sheaves==12&&h.leaves==10&&b.residents.size()==6,"first harvest");
        r.hour=9;WestRoad.tick(r);
        check(b.brewBatch==10&&b.brewDue==27,"brew begins");
        r.hour=10;WestRoad.tick(r);WestRoad.tick(r);
        check(r.trips.stream().filter(j->j.westTrade).count()==1&&h.get(Good.LEAF)==2,"single leaf shipment");
        var copy=JSON.fromJson(JSON.toJson(r),Realm.class);
        var inn=copy.towns.get("bree");inn.westDisabled=1;
        copy.hour=27;WestRoad.tick(copy);
        check(inn.brewed==0&&inn.residents.size()==6,"broken brewery");
        inn.westDisabled=0;copy.hour=28;WestRoad.tick(copy);
        check(inn.brewed==10&&inn.brewBatch==0,"restored brewery");
        while(copy.hour<168)WorldEconomy.advance(copy);
        check(inn.westLoads>0&&copy.towns.get("hobbiton").westLoads>0,"two-way commerce");
        check(inn.fairUntil>copy.hour&&inn.fairStock==8,"Bree market day");
        check(!inn.grows()&&inn.built==0,"fixed town");
        System.out.println("PASS Shire harvest, brewing, trade, fairs, staff and reload");
    }
    static void cityCrafts(){
        for(var job:java.util.List.of(Profession.CARPENTER,Profession.SADDLER,Profession.MILLHAND,
                Profession.TOOLMAKER,Profession.OVENKEEPER)){
            var t=new Town("minas_tirith","Минас Тирит","gondor",0,0,false);
            t.fixedCity=true;
            var worker=new Resident("settled_test","Тест",job.baseJob(),0);
            worker.craft=job;
            worker.workplace=new Place(1,2,3);
            t.residents.add(worker);
            t=JSON.fromJson(JSON.toJson(t),Town.class);
            worker=t.residents.getFirst();
            worker.atWorkHour=job.start;
            check(Profession.of(t,worker)==job&&job.shift(job.start)&&!job.shift(job.end),"craft and shift");
            t.goods.put(job.input,0);
            check(!job.order(t,worker,job.start),"no free craft");
            t.add(job.input,job.used);
            check(job.order(t,worker,job.start)&&t.get(job.input)==0,"craft cost");
            check(worker.parcel.good()==job.output&&worker.parcel.amount()==job.made,"craft output");
            worker.parcel=null;
            t.add(job.input,job.used);
            check(!job.order(t,worker,job.start),"one craft per day");
        }
        System.out.println("PASS five capital professions, shifts, stock, parcel and reload");
    }
    static void denied(Runnable action){
        try {action.run();throw new AssertionError("expected rejection");}
        catch(IllegalArgumentException expected) { }
    }
    static void firstSteps(){
        Realm r=fresh();
        var c=r.citizen("first");
        var t=r.towns.get("shire");
        check(FirstSteps.step(c)==FirstSteps.Step.ORIGIN,"start");
        denied(()->FirstSteps.accept(c,t));
        c.origin=t.id;
        FirstSteps.accept(c,t);
        denied(()->FirstSteps.accept(c,t));
        var saved=JSON.fromJson(JSON.toJson(r),Realm.class);
        var hero=saved.citizen("first");
        var town=saved.towns.get(t.id);
        int stock=town.get(Good.GRAIN),coins=hero.coins;
        int[] wheat={2};
        Runnable take=()->{require(wheat[0]>=3,"grain");wheat[0]-=3;};
        denied(()->FirstSteps.deliver(hero,town,take));
        wheat[0]=3;
        denied(()->FirstSteps.deliver(hero,saved.towns.get("bree"),take));
        check(wheat[0]==3 && hero.coins==coins && !hero.firstPaid,"rejected handover");
        FirstSteps.deliver(hero,town,take);
        hero.hero.gain(FirstSteps.XP);
        check(wheat[0]==0&&town.get(Good.GRAIN)==stock+3&&hero.coins==coins+45,"delivery");
        check(hero.hero.level==2&&FirstSteps.step(hero)==FirstSteps.Step.TRAINING,"level up");
        check(hero.hero.allocate(hero.race,new int[]{1,0,0,0,0,0,0}),"stat");
        check(FirstSteps.step(hero)==FirstSteps.Step.LAND,"land unlocked");
        denied(()->saved.claim(hero,town,town.x,64,town.z));
        saved.claim(hero,town,town.x+20,64,town.z);
        var other=saved.citizen("other");
        denied(()->saved.claim(other,town,town.x+21,64,town.z));
        check(other.coins==100&&other.plots.isEmpty(),"overlap");
        var again=JSON.fromJson(JSON.toJson(saved),Realm.class).citizen("first");
        denied(()->FirstSteps.deliver(again,town,()->{throw new AssertionError("duplicate");}));
        denied(()->FirstSteps.accept(again,town));
        check(FirstSteps.step(again)==FirstSteps.Step.DONE&&again.coins==coins&&again.plots.size()==1,"saved deed");
        var old=JSON.fromJson("{\"origin\":\"shire\",\"coins\":17}",Citizen.class);
        check(old.coins==17&&FirstSteps.step(old)==FirstSteps.Step.OFFER,"old character");
        System.out.println("PASS first order, reward, allocation, deed, overlap and reload");
    }
    static void lords(){
        var r=fresh();
        var c=r.citizen("lord");
        var stranger=r.citizen("visitor");
        var town=new Town("mill_710_600","Test","gondor",710,600,false);
        town.external=true;
        r.towns.put(town.id,town);
        c.founded=town.id;
        denied(()->Domain.govern(r,stranger,"guard",0));
        denied(()->Domain.govern(r,c,"tax",5));
        Domain.govern(r,c,"tax",3);
        var plot=r.claim(c,town,730,66,600);
        plot.trade=plot.blueprint=Trade.FORGE;
        int start=town.treasury;
        Domain.govern(r,c,"guard",0);
        Domain.govern(r,c,"grain",0);
        check(town.treasury==start-90&&town.publicGrain==6&&town.civicGuard==1,"civic spending");
        int bread=town.get(Good.BREAD);
        r.hour=24;
        Domain.levy(r);Domain.levy(r);
        check(town.treasury==start-87&&c.coins==52&&town.lastLevy==3,"levy once");
        check(town.publicGrain==3&&town.get(Good.BREAD)==bread+2,"public bread");
        for(var role:Domain.Role.values()){
            plot.grants.put("v",role);
            check(Domain.permits(plot,"v",Domain.Use.DOOR),"entry");
            check(Domain.permits(plot,"v",Domain.Use.BED)==(role!=Domain.Role.GUEST),"bed");
            check(Domain.permits(plot,"v",Domain.Use.STORAGE)==(role==Domain.Role.MANAGER),"storage");
            check(Domain.permits(plot,"v",Domain.Use.BUILD)==(role==Domain.Role.MANAGER),"alterations");
        }
        plot.openDoors=true;
        check(Domain.permits(plot,"any",Domain.Use.DOOR)&&!Domain.permits(plot,"any",Domain.Use.STORAGE),"open hall");
        var copy=JSON.fromJson(JSON.toJson(r),Realm.class);
        var saved=copy.citizen("lord").plots.getFirst();
        check(saved.blueprint==Trade.FORGE&&saved.openDoors&&saved.grants.get("v")==Domain.Role.MANAGER,"rights reload");
        Domain.levy(copy);
        check(copy.citizen("lord").coins==52,"levy persisted");
        c.coins=200;
        var second=r.claim(c,town,710,66,630);
        check(c.active(town.id)==second,"selected new plot");
        denied(()->r.claim(c,town,685,66,600));
        second.trade=Trade.INN;
        var third=r.claim(c,town,685,66,600);
        third.trade=Trade.SHOP;
        denied(()->r.claim(c,town,710,66,575));
        denied(()->stranger.select(plot));
        c.select(second);
        var restored=JSON.fromJson(JSON.toJson(r),Realm.class);
        check(restored.citizen("lord").active(town.id).trade==Trade.INN,"selection persisted");
        r.hour+=24;Domain.levy(r);
        check(town.lastLevy==9,"three enterprises");
        var council=JSON.fromJson(JSON.toJson(r),Realm.class);
        var owner=council.citizen("lord");var village=Domain.seat(council,owner);
        check(village.councilPolicy==0&&village.lastCouncilSpend==0,"manual by default");
        denied(()->Domain.govern(council,owner,"policy",4));
        denied(()->Domain.govern(council,council.citizen("outsider"),"policy",1));
        Domain.govern(council,owner,"tax",0);
        Domain.govern(council,owner,"policy",3);
        village.treasury=89;village.publicGrain=0;
        council.hour+=24;Domain.levy(council);
        check(village.treasury==89&&village.lastCouncilSpend==0,"council reserve");
        village.treasury=150;
        council.hour+=24;Domain.levy(council);Domain.levy(council);
        check(village.treasury==120&&village.publicGrain==3&&village.lastCouncilSpend==30,"food priority once");
        village.publicGrain=6;
        int watch=village.guards;
        council.hour+=24;Domain.levy(council);
        check(village.treasury==60&&village.guards==watch+1&&village.lastCouncilSpend==60,"guard priority");
        var resumed=JSON.fromJson(JSON.toJson(council),Realm.class);Domain.levy(resumed);
        var seat=Domain.seat(resumed,resumed.citizen("lord"));
        check(seat.treasury==60&&seat.councilPolicy==3&&seat.guards==watch+1,"daily policy survives reload");
        System.out.println("PASS settlement policy, priority, reserve, authority and reload");
        Contract order=new Contract();
        order.town=town.id;order.terms=Terms.PURCHASE;order.good=Good.GRAIN;
        order.price=1;order.quantity=1;order.period=24;order.ends=96;
        order.source=new Place(third.x,third.y,third.z);
        WorldEconomy.settle(r,"lord",c,order);
        check(third.get(Good.GRAIN)==1&&second.get(Good.GRAIN)==0,"contract follows its own warehouse");
        order.source=null;
        WorldEconomy.settle(r,"lord",c,order);
        check(plot.get(Good.GRAIN)==1,"legacy shipment keeps first warehouse");
        var legacy=JSON.fromJson("{}",Plot.class);
        check(legacy.blueprint==null&&legacy.grants.isEmpty(),"no legacy assignment");
        System.out.println("PASS lords, village budget, daily levy, permissions and reload");
    }
    static void chronicle(){
        var old=JSON.fromJson("{\"origin\":\"bree\",\"coins\":17}",Citizen.class);
        check(old.history.past==null&&old.history.dates.isEmpty()&&old.coins==17,"legacy history");
        var pairs=new java.util.HashSet<String>();
        for(var past:Chronicle.Past.values()){
            var c=new Citizen();var h=c.history;
            denied(()->h.choose(c,past));c.origin="bree";h.choose(c,past);
            check(past.plus!=past.minus&&pairs.add(past.plus+"/"+past.minus),"distinct strengths");
            check(h.xp(past.plus,100)==125&&h.xp(past.minus,100)==80,"traits");
            var town=fresh().towns.get("bree");int stock=town.get(past.due),skills=c.hero.skills;
            denied(()->h.fulfill(c,town,()->{throw new IllegalArgumentException("missing");}));
            check(!h.fulfilled&&town.get(past.due)==stock&&c.hero.skills==skills,"failure atomic");
            h.fulfill(c,town,()->{});
            check(h.record(c,72)&&!h.record(c,96)&&h.dates.get(Chronicle.Deed.WORD)==4,"first recorded day");
            check(c.hero.skills==skills+1&&town.get(past.due)==stock+past.need,"obligation");
            var saved=JSON.fromJson(JSON.toJson(c),Citizen.class);
            denied(()->saved.history.choose(saved,past));
            denied(()->saved.history.fulfill(saved,town,()->{throw new AssertionError("paid twice");}));
            check(saved.history.past==past&&saved.history.fulfilled,"persistent choice");
        }
        var c=new Citizen();var h=c.history;
        for(var title:Chronicle.Title.values())denied(()->h.equip(title));
        c.origin="bree";h.fulfilled=c.firstPaid=true;c.hero.level=2;c.founded="bree";c.skill=30;
        for(int i=0;i<20;i++)c.discovered.add("location"+i);
        for(int i=0;i<3;i++){c.lore.add("lore"+i);var p=new Plot();p.trade=Trade.INN;c.plots.add(p);}
        h.record(c,24);check(h.dates.size()==12,"all deeds");
        var town=fresh().towns.get("bree");
        for(var title:Chronicle.Title.values()){
            h.equip(title);
            int expected=switch(title){case FRIEND->10;case EXPLORER->8;case BROKER->5;case LORD->5;case SCHOLAR->4;default->0;};
            int total=0;
            for(var source:Chronicle.Source.values())total+=h.xp(source,100)-100;
            check(total==expected&&h.trust(c,town,-2)==-2,"one active title");
            check(h.trust(c,town,2)==(title==Chronicle.Title.LORD||title==Chronicle.Title.KEEPER?3:2),"trust");
            check(JSON.fromJson(JSON.toJson(c),Citizen.class).history.title==title,"saved title");
        }
        h.equip(null);check(h.trust(c,town,2)==2,"title removed");
        System.out.println("PASS eight backgrounds, promises, twelve deeds, six titles and legacy saves");
    }
    static void steelTempo(){
        var s=new Tempo();
        check(!s.begin(1,4)&&s.energy==100,"reject unknown footwork");
        check(s.begin(10,0)&&s.parry==17&&s.energy==82,"parry window");
        check(!s.begin(27,1)&&s.energy==82,"shared cooldown");
        check(s.begin(28,2)&&s.dodge==33&&s.energy==56,"dodge");
        check(s.defend(34,20)&&!s.defend(40,36)&&s.broken==76,"guard break at zero");
        for(int t=41;t<76;t++)s.tick(t,false,false);
        check(s.energy==0&&!s.begin(75,1),"broken guard");
        for(int t=76;t<200;t++)s.tick(t,false,false);
        check(s.energy==100,"full recovery");
        for(int n=0;n<10;n++){
            for(int move=0;move<3;move++){
                int id=n*3+move;
                check("PHA".indexOf(Tempo.form(id))>=0,"valid defense");
                check(Tempo.pressure(id,3)==Tempo.pressure(id,1)+6,"phase pressure");
            }
            check((Tempo.COST[n]>=30)==EncounterBalance.of(n).late(),"late guardian pressure");
        }
        var schools=new java.util.HashSet<Integer>();
        for(String oath:new String[]{"gondor","rohan","dale","mordor","east"})schools.add(Tempo.culture(oath,"Человек"));
        for(String race:new String[]{"Эльф","Гном","Хоббит"})schools.add(Tempo.culture("",race));
        check(schools.size()==8,"eight fighting schools");
        for(int cycle=0;cycle<5;cycle++){
            var fighter=new Tempo();
            int blocks=0,breaks=0;
            for(int t=0;t<3600;t++){
                fighter.tick(t,t%120<36,false);
                if(t%20==0)fighter.spend(t,9+cycle);
                if(t%60==15){if(fighter.defend(t,20))blocks++;else breaks++;}
                check(fighter.energy>=0&&fighter.energy<=100,"endurance bounds");
            }
            check(breaks>0&&blocks>0,"attrition and recovery");
        }
        System.out.println("PASS Steel: stamina, guard, 8 schools, 30 attacks, 18000 ticks");
    }
    static void civicDay(){
        var rotation=java.util.EnumSet.noneOf(CivicDay.Gathering.class);
        for(int day=0;day<4;day++){
            var scene=CivicDay.gathering("aldburg",day*24,false);
            if(scene!=CivicDay.gathering("aldburg",day*24+23,false)
                    ||scene==CivicDay.gathering("aldburg",day*24,true))throw new AssertionError("calendar");
            rotation.add(scene);
        }
        if(rotation.size()!=4)throw new AssertionError("gatherings");
        var town=new Town("harbour","Гавань","gondor",0,0,true);
        var a=new Resident("a","А","smith",0);
        var b=new Resident("b","Б","child",1);
        b.parent=a.id;b.apprenticeship="smith";a.trait=Society.Trait.WARM;b.trait=Society.Trait.CURIOUS;
        var clear=RoadCycle.Sky.CLEAR;
        var seen=new java.util.HashSet<String>();
        for(var region:"gondor rohan dwarves elven shire bree snow east harad mordor jungle".split(" ")){
            town.culture=region;
            var rule=CivicDay.custom(region);
            seen.add(rule.meeting());
            check(CivicDay.plan(town,b,null,11,clear,false,true)==CivicDay.Act.LEARN,"apprentice");
            check(CivicDay.plan(town,b,null,16,clear,false,true)==CivicDay.Act.PLAY,"childhood");
            check(CivicDay.plan(town,b,null,18,clear,false,true)==CivicDay.Act.FAMILY,"parents");
            check(CivicDay.plan(town,a,Profession.SMITH,23,clear,false,true)==CivicDay.Act.SLEEP,"sleep");
            check(CivicDay.plan(town,a,Profession.SMITH,9,RoadCycle.Sky.BLIZZARD,false,false)==CivicDay.Act.SHELTER,"snow");
            check(CivicDay.plan(town,a,Profession.SMITH,9,RoadCycle.Sky.DUST,false,false)==CivicDay.Act.SHELTER,"dust");
            check(CivicDay.plan(town,a,Profession.SMITH,9,clear,true,false)==CivicDay.Act.REFUGE,"alarm");
        }
        check(seen.size()==11,"distinct traditions");
        town.add(Good.BREAD,10);int before=town.get(Good.BREAD);
        check(CivicDay.buyBread(town,a,8)&&!CivicDay.buyBread(town,a,9)
                &&town.get(Good.BREAD)==before-1,"daily market limit");
        check(CivicDay.converse(a,b,12,true)&&!CivicDay.converse(a,b,13,false),"one social gain per period");
        check(Society.affinity(a,b)==Society.affinity(b,a),"mutual bond");
        check(CivicDay.converse(a,b,18,false),"evening");
        var restored=JSON.fromJson(JSON.toJson(a),Resident.class);
        check(restored.lastCompanion.equals(b.id)&&!CivicDay.converse(restored,b,19,true),"social persistence");
        var old=JSON.fromJson("{\"id\":\"old\"}",Resident.class);
        check(old.lastVisitSlot==-1&&old.lastCompanion.isEmpty(),"old citizens");
        System.out.println("PASS 11 regional routines, family, weather, alarm, social save");
    }
    static void runes(){
        var a=JSON.fromJson("{\"chosen\":\"blade.1\"}",Careers.Record.class);
        var labels=new java.util.HashSet<String>();
        var pairs=new java.util.HashSet<Integer>();
        long tick=100;
        for(var s:Careers.specs){
            a.chosen=s.key();
            for(int n=0;n<15;n++){
                var r=Inscriptions.at(s.key(),n);
                check(labels.add(r.name())&&pairs.add(r.trigger()*32+r.action()),"unique inscription");
                a.talents.put(a.chosen,1<<n);
                int event=1<<r.trigger();
                check(Inscriptions.pick(a,~event,tick)==-1,"wrong condition");
                check(Inscriptions.pick(a,event,tick)==n,"own trigger");
                check(Inscriptions.pick(a,event,tick+239)==-1,"personal cooldown");
                check(Inscriptions.pick(a,event,tick+240)==n,"ready again");
                tick+=500;
            }
        }
        check(labels.size()==960&&pairs.size()==960,"all inscriptions");
        a.talents.put(a.chosen,32767);
        int n=Inscriptions.pick(a,-1,tick);
        check(n>=0&&Inscriptions.pick(a,-1,tick+39)==-1,"global lock");
        int next=Inscriptions.pick(a,-1,tick+40);
        check(next>=0&&next!=n,"rotation");
        check(JSON.fromJson(JSON.toJson(a),Careers.Record.class).runeReady[next]==tick+280,"saved cooldown");
        System.out.println("PASS 960 names, 960 trigger/action pairs, locks, selection and persistence");
    }
    static void mastery(){
        var a=JSON.fromJson("{\"chosen\":\"blade.1\",\"practice\":{\"blade.1\":160}}",Careers.Record.class);
        check(a.mask()==0&&Mastery.free(a.xp(),0)==15,"retroactive mastery");
        check(!Mastery.buy(a,-1)&&!Mastery.buy(a,960)&&!Mastery.buy(a,1),"range and chain");
        var layouts=new java.util.HashSet<java.util.Set<Mastery.Perk>>();
        var used=new java.util.HashSet<Mastery.Perk>();
        for(int i=0;i<64;i++){
            var s=Careers.specs.get(i);
            var list=Mastery.of(s.key());
            used.addAll(list);
            check(layouts.add(java.util.Set.copyOf(list)),"duplicate build "+s.key());
            a.chosen=s.key();
            a.practice.put(s.key(),0);
            check(!Mastery.buy(a,((i+1)%64)*15),"inactive");
            for(int n=0;n<15;n++){
                int k=i*15+n;
                if(n>0){
                    check(!Mastery.buy(a,k),"no point");
                    a.practice.put(a.chosen,Mastery.next(a.xp()));
                }
                check(Mastery.buy(a,k)&&a.trained(list.get(n))&&!Mastery.buy(a,k),"learn once "+k);
            }
            check(a.mask()==32767&&a.xp()==160,"full path");
        }
        var b=JSON.fromJson(JSON.toJson(a),Careers.Record.class);
        check(b.talents.equals(a.talents)&&used.size()==Mastery.Perk.values().length,"talents reloaded");
        System.out.println("PASS 960 purchases, 64 distinct paths, old mastery, prerequisites, invalid ids and reload");
    }
    static void careers(){
        var c=JSON.fromJson("{\"hero\":{\"level\":34,\"xp\":71,\"skills\":39},\"race\":\"Гном\",\"coins\":488,\"lore\":[\"legacy\"]}",Citizen.class);
        var all=new java.util.ArrayList<DestinyMap.Point>();
        all.addAll(java.util.Arrays.asList(DestinyMap.NODES));
        for(var row:java.util.List.of(DestinyMap.ROLES,DestinyMap.SPECS))for(var n:row){
            for(var other:all)check(Math.hypot(n.x()-other.x(),n.y()-other.y())>n.r()+other.r(),"class overlap");
            all.add(n);
        }
        check(all.size()==442,"complete tree");
        for(int i=0;i<64;i++){
            var r=Careers.specs.get(i).role();
            check(Careers.roles.get(DestinyMap.PARENT[i])==r,"branch link");
            var h=new Hero();int start=Careers.school(r)*9;
            for(int n=0;n<9;n++){
                check(Careers.affinity(h.paths,r)==n/3,"charge bonus");
                check(h.paths.buy(h,start+n,true),"linked foundation");
            }
            check(Careers.affinity(h.paths,r)==3,"charge cap");
        }
        System.out.println("PASS unified tree, 442 nodes, 64 links, 6 foundations");
        check(Careers.roles.size()==18&&Careers.specs.size()==64,"career count");
        var keys=new java.util.HashSet<String>();
        var names=new java.util.HashSet<String>();
        var a=c.hero.career;
        check(a.current()==null&&!a.choose("bad",0),"legacy hero");
        long time=0;
        for(var role:Careers.roles){
            var traits=new java.util.HashSet<String>();
            for(var s:Careers.specs)if(s.role()==role){
                check(keys.add(s.key())&&names.add(s.name())&&traits.add(s.trait()+":"+s.gift()),"distinct paths "+s);
                check(a.choose(s.key(),time)&&!a.choose("blade.1",time+1)&&a.charge==0,"selection");
                for(int i=0;i<200;i++)a.gain(12);
                check(a.charge==100&&a.xp()==160&&Careers.rank(a.xp())==4,"mastery");
                time+=201;
            }
            check(traits.size()>=3,"subclasses");
        }
        var b=JSON.fromJson(JSON.toJson(c),Citizen.class);
        check(b.hero.career.practice.size()==64&&b.hero.level==34&&b.hero.xp==71&&b.hero.skills==39&&b.coins==488&&b.lore.contains("legacy"),"career migration");
        check(b.hero.career.choose("blade.1",time)&&b.hero.career.xp()==160,"restore");
        System.out.println("PASS Paths of Heroes: 18 classes, 64 specializations, mastery and old saves");
    }
    static void wildlife(){
        var hero=JSON.fromJson("{}",Citizen.class);
        check(hero.wild.count()==0,"old hero");
        for(var page:Wild.pages)hero.wild.record(page.id(),"land",42,1,2,true);
        var journal=JSON.fromJson(JSON.toJson(hero),Citizen.class).wild;
        check(journal.count()==20&&journal.entries.values().stream().allMatch(e->e.kills==1&&e.z==2),"field records");
        String[] areas={"barrow_downs","misty_mountains","anduin_vale","dunland","ithilien","umbar","chetwood","dunland"};
        for(int i=0;i<8;i++)for(int n=0;n<100;n++){
            check(Wild.encounter(areas[i],i<4,false,false,n)==i,"habitat "+i);
            check(Wild.size(i,n)>0&&Wild.size(i,n)<=(i==6?3:2),"group size");
        }
        check(Wild.encounter("barrow_downs",false,false,false,0)==-1,"day");
        check(Wild.encounter("lebennin",true,false,false,3)==-1&&Wild.encounter("lebennin",true,false,true,3)==5,"shore");
        check(Wild.encounter("rohan_woodlands",false,true,false,99)==7,"rain");
        for(int i=0;i<3;i++){
            String land=new String[]{"rohan","misty_mountains","anduin_vale"}[i];
            check(Wild.encounter(land,false,false,false,0)==17+i&&Wild.size(17+i,0)==3,"pasture");
        }
        check(Wild.companion(2,"misty_mountains_foothills",90)==1&&Wild.companion(5,"umbar_hills",98)==4,"ambush");
        check(Wild.pages.get(Wild.companion(3,"rohan_uruk_highlands",85)).id().equals("white_hand_vanguard"),"raiders");
        System.out.println("PASS wildlife");
    }
    static void journey(){
        var hero=new Hero();
        int total=0,old=0;
        for(int i=1;i<Hero.CAP;i++){
            int cost=Hero.need(i);
            old+=80+20*i;total+=cost;
            check(cost>Hero.need(i-1)&&cost<=80+20*i,"xp curve");
            check(hero.gain(cost-1)==0&&hero.gain(1)==1&&hero.level==i+1,"level threshold");
            check(hero.skills==4+4*i&&hero.points==6+i,"points");
            hero=JSON.fromJson(JSON.toJson(hero),Hero.class);
        }
        check(hero.gain(100)==0&&total<old,"level cap");
        var legacy=new Hero();legacy.level=22;legacy.xp=519;
        check(legacy.gain(1)==1&&legacy.xp==520-Hero.need(22),"preserve surplus");
        int builds=0;
        for(var spec:Careers.specs){
            int best=0;
            for(int action:new int[]{7,10,12,13,14}){
                int base=Careers.income(spec,action,0,0,false);
                int peak=Careers.income(spec,action,160,3,true);
                check(base>=8&&base<=16&&peak>=base&&peak<=20,"charge limits");
                best=Math.max(best,base);builds++;
            }
            check(best==16,"no preferred action "+spec.key());
        }
        var town=new Town("test","test","gondor",0,0,false);
        var c=JSON.fromJson("{}",Citizen.class);int markets=0;
        for(var g:Good.values())for(int n=1;n<=64;n++)for(int skill:new int[]{0,19,20,40,60})
        for(int tax:new int[]{0,4})for(int fair:new int[]{0,2}){
            town.tax=tax;town.fairUntil=fair;town.goods.put(g,n);c.skill=skill;
            int price=town.retail(g,c,0),floor=town.resaleFloor(g,skill);
            int deal=Math.max(floor,Check.price(price,25));
            town.goods.put(g,n-1);
            check(deal<=price&&deal>town.quote(g,Math.min(60,skill+1),false,0),"instant resale profit");
            markets++;
        }
        for(var k:Tales.Kind.values())if(k.good!=null)for(int n=k.count;n<=64;n++){
            town.goods.put(k.good,n);
            var offer=Tales.terms(k,town,null,1,0,0);
            int spent=0;
            for(int i=0;i<k.count;i++){
                spent+=town.quote(k.good,0,true,0);
                town.add(k.good,-1);
            }
            check(offer.silver()-spent>=10,"entire shipment");
        }
        var journal=new Craft.Journal();
        town.external=true;town.goods.clear();town.treasury=town.estate.marketReserve();
        var lot=new Craft.Lot(Craft.Recipe.IRON,0,0,0,0,0);
        check(journal.price(lot,town)==0,"protected treasury");
        town.treasury+=10000;int scarce=journal.price(lot,town);
        town.goods.put(Good.TOOLS,35);
        check(scarce>journal.price(lot,town)&&journal.price(lot,town)>0,"craft demand");
        for(int i=0;i<10;i++){
            var boss=EncounterBalance.of(i);
            check(boss.late()==(i==3||i==9)&&boss.experience()>boss.silver(),"encounter progression");
        }
        System.out.println("PASS Journey XP "+old+" -> "+total+" skill="+hero.skills+" actions="+builds+" markets="+markets);
    }
    static void tales(){
        journey();
        var r=fresh();var home=r.towns.values().iterator().next();
        var c=JSON.fromJson("{}",Citizen.class);var log=c.tales;
        var legacy=JSON.fromJson("{\"kind\":\"HUNT\",\"silver\":90}",Tales.Offer.class);
        check(legacy.baseXp()==47,"old reward");
        for(var kind:Tales.Kind.values()){
            var offer0=Tales.terms(kind,home,home,0,0,0);
            check(offer0.equals(JSON.fromJson(JSON.toJson(offer0),Tales.Offer.class)),"reward persistence");
            if(kind.good==null)continue;
            var shop=new Town("store","Market","gondor",0,0,false);
            for(int stock:new int[]{0,9,10,35,60})for(int tax:new int[]{0,4}){
                shop.goods.put(kind.good,stock);shop.tax=tax;
                var terms=Tales.terms(kind,shop,null,0,0,0);
                check(terms.silver()>=shop.quote(kind.good,0,true,0)*kind.count+10&&terms.baseXp()==35,"delivery margin");
            }
        }
        System.out.println("PASS Long Journey 10 rewards, 30 market conditions and legacy XP");
        var all=java.util.EnumSet.noneOf(Tales.Kind.class);
        for(int day=0;day<12;day++){
            var list=Tales.offers(r,home,log,day*48000L);
            for(var a:list)all.add(a.kind());
        }
        var offer=Tales.offers(r,home,log,0).stream().filter(a->a.kind().patrol()).findFirst().orElseThrow();
        log.accept(offer,r,home,0);log.advance(offer.kind(),1);
        c=JSON.fromJson(JSON.toJson(c),Citizen.class);log=c.tales;
        check(log.step==1&&log.active.equals(offer),"saved tale");
        int wallet=c.coins;
        try{log.finish(c,home,offer,2,false);throw new AssertionError("early claim");}catch(IllegalArgumentException expected){}
        log.advance(offer.kind(),3);log.finish(c,home,offer,4,false);
        try{log.finish(c,home,offer,5,false);throw new AssertionError("double claim");}catch(IllegalArgumentException expected){}
        check(c.coins==wallet+offer.silver()&&!Tales.offers(r,home,log,6).contains(offer),"one payout");
        var hunt=Tales.offers(r,home,log,6).stream().filter(a->a.kind()==Tales.Kind.HUNT).findFirst().orElseThrow();
        log.accept(hunt,r,home,6);check(log.expire(log.until)&&log.expired==1,"expiry");
        log.service.put(home.id,3);
        var special=Tales.offers(r,home,log,100000).getFirst();
        check(special.kind()==Tales.Kind.BEACON,"followup");
        log.accept(special,r,home,100000);int treasury=home.treasury;
        for(int i=0;i<3;i++)log.advance(special.kind(),100001);
        log.finish(c,home,special,100010,true);
        check(home.treasury==treasury+special.silver()&&log.gifts==1,"donation");
        for(var kind:Tales.Kind.values()){
            var testHero=JSON.fromJson("{}",Citizen.class);
            var q=testHero.tales;
            var task=new Tales.Offer(kind,home.id,home.id,0,1,kind.pay);
            q.active=task;q.until=500;
            int stock=kind.good==null?0:home.get(kind.good);
            int start=testHero.coins;
            q.advance(kind==Tales.Kind.HUNT?Tales.Kind.HERD:Tales.Kind.HUNT,50);
            check(q.step==0,"unrelated event");
            for(int n=0;n<kind.count;n++){
                var goal=Tales.goal(r,task,n);
                if(kind.patrol())check(goal.near(goal.x()+55,goal.z())&&!goal.near(goal.x()+56,goal.z()),"border");
                if(kind.good==null)q.advance(kind,51);
            }
            q.finish(testHero,home,task,100,false);
            check(testHero.coins==start+kind.pay&&q.wins==1,"pay "+kind);
            if(kind.good!=null)check(home.get(kind.good)==stock+kind.count,"town stock");
        }
        check(all.contains(Tales.Kind.NIGHT)&&all.contains(Tales.Kind.PATROL)&&all.contains(Tales.Kind.AID)&&all.contains(Tales.Kind.HERD),"daily rotation");
        System.out.println("PASS Tales, 10 outcomes, reload, reward, expiry, beacon and gift");
    }
    static void craft(){
        var c=JSON.fromJson("{}",Citizen.class);var j=c.craft;
        for(var school:Craft.School.values()){
            var recipes=java.util.Arrays.stream(Craft.Recipe.values()).filter(k->k.school==school).toList();
            check(recipes.size()==4,"recipe tiers");
            try{j.plan(recipes.get(2),0,0,0,0);throw new AssertionError("rank");}catch(IllegalArgumentException expected){}
            for(int i=0;i<9;i++){
                var lot=j.plan(recipes.get(j.rank(school)),1,2,3,0);j.queue.add(lot);
                j.collect(lot,lot.ready());
            }
            check(j.rank(school)==2,"master");
            j.choose(school,"Артель");int fast=j.seconds(recipes.get(3));
            j.choose(school,"Золотые руки");
            check(j.plan(recipes.get(3),1,2,3,1).grade()==2&&fast<j.seconds(recipes.get(3)),"mastery");
        }
        for(int n=0;n<3;n++)j.queue.add(j.plan(Craft.Recipe.FLOUR,1,2,3,0));
        try{j.plan(Craft.Recipe.FLOUR,1,2,3,0);throw new AssertionError("max queue");}catch(IllegalArgumentException expected){}
        j=JSON.fromJson(JSON.toJson(j),Craft.Journal.class);
        var first=j.queue.getFirst();
        check(j.queue.getLast().ready()==3*first.ready(),"serial");
        try{j.collect(first,first.ready()-1);throw new AssertionError("early");}catch(IllegalArgumentException expected){}
        var t=fresh().towns.values().iterator().next();t.goods.put(Good.FLOUR,0);int total=c.coins+t.treasury;
        j.sell(first,first.ready(),t,c);
        check(t.get(Good.FLOUR)==first.amount()&&c.coins+t.treasury==total,"transfer");
        try{j.sell(first,first.ready(),t,c);throw new AssertionError("duplicate");}catch(IllegalArgumentException expected){}
        var cellar=j.cellar;cellar.bottled=6;
        for(var d:Cellar.Drink.values()){
            var b=cellar.plan(d,1,2,3,0);cellar.batches.add(b);
            check(b.grade(b.ready()-1)==-1&&b.grade(b.ready())==0&&b.grade(b.mature())==1,"age");
            try{cellar.plan(d,1,2,3,0);throw new AssertionError("occupied");}catch(IllegalArgumentException expected){}
            cellar=JSON.fromJson(JSON.toJson(cellar),Cellar.class);
            check(cellar.finish(b,b.reserve())==2,"reserve");
            try{cellar.finish(b,b.reserve());throw new AssertionError("duplicate bottle");}catch(IllegalArgumentException expected){}
        }
        cellar.choose("Бочар");check(cellar.plan(Cellar.Drink.ALE,1,2,3,0).amount()==4,"cooper");
        cellar.choose("Дегустатор");var ale=cellar.plan(Cellar.Drink.ALE,1,2,3,0);
        check(ale.grade(ale.ready())==1,"taster");
        for(int i=0;i<4;i++)cellar.sip(Cellar.Drink.CORDIAL,100);
        check(cellar.level(100)==100&&cellar.state(4100).equals("Похмелье")&&cellar.state(4700).equals("Трезвость"),"recovery");
        System.out.println("PASS 24 recipes and 6 vintages, ranks, saved queue, time gates, treasury, duplicate");
    }
    public static void main(String[] args) {
        ForestPlanTest.run();
        GondorTest.run();
        ReliefTest.run();
        EstateTest.run();
        craft();
        tales();
        wildlife();
        runes();
        mastery();
        careers();
        var resolve=new Resolve();
        check(!resolve.apply(0,20,40,30)&&resolve.load(53)==19,"posture decay");
        check(resolve.apply(15,20,40,30)&&resolve.open(44)&&!resolve.open(45),"break window");
        check(!resolve.apply(74,50,40,30)&&resolve.apply(75,50,40,30),"stagger protection");
        for(int n=0;n<10;n++){
            boolean late=EncounterBalance.of(n).late();
            check(Resolve.capacity(n,1)==(late?155:104),"guardian stability");
            check(Resolve.bonus(late,true,true,true,true,true)<=(late?1.8f:2.1f),"finish cap");
        }
        check(Resolve.bonus(false,false,false,false,false,false)==1,"normal damage");
        System.out.println("PASS Steel: posture decay, recovery, finish caps for ten guardians");
        steelTempo();
        civicDay();
        RedBookTest.run();
        MerchantsTest.run();
        ExchangeTest.run();
        PostTest.run();
        RoadNetTest.run();
        RoadCycleTest.run();
        CampaignTest.run();
        RingsTest.run();
        BellTest.run();
        chronicle();
        lords();
        firstSteps();
        cityCrafts();
        westRoad();
        regionalFood();
        riverTrade();
        northTrade();
        delving();
        hornburg();
        professions();
        household();
        society();
        generations();
        heroProgress();
        paths();
        lore();
        check(!new Check(1,20,10).passed() && new Check(20,0,30).passed(),"natural extremes");
        check(new Check(10,2,12).passed() && !new Check(9,2,12).passed(),"DC boundary");
        check(Check.price(20,15)==17 && Check.price(20,25)==15 && Check.price(2,15)==1,"discount");
        var dice=new java.util.Random(817933);
        for(int i=0;i<10000;i++){
            int face=Check.roll(dice,2,12).face();
            check(face>=1 && face<=20,"d20 bounds");
        }
        commerce(); bywaterToMinasTirith(); bywaterBuilding(); atlasGrowth(); protectedBoundary(); permanentCityUnderPressure(); contracts(); soldiers(); growth(); longRun();
        System.out.println("PASS cargo, treasury, price, contracts, wages, reinforcement, capture, persistence, 365-day simulation");
    }
    static void commerce() {
        Realm r=fresh(); Town a=r.towns.get("shire"),b=r.towns.get("bree");
        int stock=a.get(Good.GRAIN),budget=b.treasury;
        Trip j=WorldEconomy.dispatch(r,a,b,Good.GRAIN,4,Passage.ROAD,"",null);
        check(a.get(Good.GRAIN)==stock-4 && j.load==4 && b.treasury==budget-j.paid,"dispatch conservation");
        int before=b.get(Good.GRAIN); int cash=a.treasury;
        j.leg=1; j.end=7; // Isolate delivery from the next market shift and return purchase.
        r=JSON.fromJson(JSON.toJson(r),Realm.class); j=r.trips.getFirst(); r.hour=j.end-1;
        r.towns.get("bree").residents.clear();
        WorldEconomy.advance(r); b=r.towns.get("bree"); a=r.towns.get("shire");
        check(b.get(Good.GRAIN)==before+4 && a.treasury>=cash+j.paid,"delivery after reload");
        int high=b.quote(Good.WOOL,0,false,r.hour); b.add(Good.WOOL,64);
        check(b.quote(Good.WOOL,0,false,r.hour)<high,"demand curve");
        int after=a.get(Good.GRAIN); b.treasury=0;
        try { WorldEconomy.dispatch(r,a,b,Good.GRAIN,3,Passage.ROAD,"",null); throw new AssertionError("unfunded dispatch"); }
        catch(IllegalArgumentException expected) { check(a.get(Good.GRAIN)==after,"failed dispatch changed stock"); }
    }
    static void bywaterToMinasTirith() {
        Realm r=new Realm();
        r.found(true,64,64);
        r.town("bywater","Байоутер","shire",1344,64,0,0,false);
        r.town("minas_tirith","Минас Тирит","gondor",78016,66240,0,0,false);
        Town village=r.towns.get("bywater"), city=r.towns.get("minas_tirith");
        city.fixedCity=true;
        Plot manifest=new Plot();
        manifest.add(Good.GRAIN,32);
        int transit=Math.max(6,(int)Math.ceil(village.distance(city.x,city.z)/180.0));
        r.hour=Math.floorMod(0-transit,6);
        int before=city.get(Good.GRAIN);
        Trip trip=WorldEconomy.dispatch(r,village,city,Good.GRAIN,32,Passage.ROAD,"trader",manifest);
        check(manifest.get(Good.GRAIN)==0 && trip.load==32 && city.get(Good.GRAIN)==before,"loading the grain");
        r=JSON.fromJson(JSON.toJson(r),Realm.class);
        r.hour=trip.end-1;
        WorldEconomy.advance(r);
        city=r.towns.get("minas_tirith");
        check(r.trips.stream().anyMatch(j->j.id==trip.id && j.atCityGate && j.load==32),"missing gate manifest");
        before=city.get(Good.GRAIN);
        r=JSON.fromJson(JSON.toJson(r),Realm.class);
        WorldEconomy.advance(r);
        city=r.towns.get("minas_tirith");
        Delivery expected=new Delivery(trip.id,village.id,Good.GRAIN,32,before,before+32,trip.end+1);
        check(expected.equals(city.lastDelivery) && city.get(Good.GRAIN)==before+32,"unloading 32 grain");
        check(r.trips.stream().noneMatch(j->j.id==trip.id),"manifest still in transit");
        int paid=r.citizen("trader").coins;
        r=JSON.fromJson(JSON.toJson(r),Realm.class);
        WorldEconomy.advance(r);
        city=r.towns.get("minas_tirith");
        check(expected.equals(city.lastDelivery) && city.get(Good.GRAIN)==before+32 &&
                r.citizen("trader").coins==paid,"replayed delivery after reload");
    }
    static void bywaterBuilding() {
        Realm realm=fresh();
        realm.town("bywater","Байоутер","shire",1344,64,0,0,false);
        Town village=realm.towns.get("bywater");
        Resident builder=village.residents.get(1);
        village.waitingFamily.add(new Resident("new","Лили","farmer",-1));
        village.goods.clear();
        WorldEconomy.planVillage(village,builder,1);
        check(village.villageProject.use==BuildingUse.HOUSE && village.villageProject.worked==0,"unfunded housing");
        village.add(Good.WOOD,12); village.add(Good.STONE,8); village.add(Good.BREAD,4);
        WorldEconomy.planVillage(village,builder,2);
        WorldEconomy.planVillage(village,builder,2);
        check(village.get(Good.WOOD)==0 && village.villageProject.worked==1,"duplicate reservation or shift");
        village=JSON.fromJson(JSON.toJson(village),Town.class);
        WorldEconomy.planVillage(village,builder,3);
        WorldEconomy.planVillage(village,builder,4);
        check(village.projects==1 && village.built==0 && village.villageProject.wood==12,"reserved house after reload");
        village.villageProject=null; village.waitingFamily.clear(); village.add(Good.GRAIN,64);
        WorldEconomy.planVillage(village,builder,5);
        check(village.villageProject.use==BuildingUse.MILL,"grain without a mill");
        village.villageProject=null; village.millOperating=true;
        WorldEconomy.planVillage(village,builder,6);
        check(village.villageProject.use==BuildingUse.GRANARY,"grain surplus without a granary");
    }
    static void regionalFood() {
        Realm r=fresh();
        var cultures=java.util.List.of("shire","bree","rohan","gondor","elven","dwarves","harad","mordor","east","jungle","snow");
        for(String culture:cultures){
            String id="farm_"+culture;
            r.town(id,id,culture,3000,3000,0,0,false);
            var t=r.towns.get(id);
            t.atlasVillage=true;
            t.goods.clear();
            t.treasury=0;
            t.goods.put(Good.WOOD,12);
            t.goods.put(Good.STONE,8);
        }
        for(int i=0;i<48;i++)WorldEconomy.advance(r);
        for(String culture:cultures){
            var t=r.towns.get("farm_"+culture);
            check(t.projects==1&&t.villageProject.use==BuildingUse.HOUSE&&t.get(Good.GRAIN)>=32,
                "recover from food shortage in "+culture);
        }
        System.out.println("PASS 11 village cultures recover from empty food stores");
    }
    static void atlasGrowth() {
        Realm r=fresh();
        r.town("wold","Волд","rohan",3000,3000,0,0,false);
        var t=r.towns.get("wold");t.atlasVillage=true;
        for(int i=0;i<9;i++)WorldEconomy.advance(r);
        check(t.waitingFamily.size()==3 && t.waitingFamily.stream().allMatch(v->v.origin.equals("rohan")),"family culture");
        check(t.villageProject.use==BuildingUse.HOUSE&&t.projects==1&&t.built==0,"house until real construction");
        WorldEconomy.planVillage(t,t.residents.get(1),12);
        check(t.projects==1,"finished shifts cannot queue twice");
        t.meeting=new Place(3000,73,3000);t.linked=true;
        t.completedSites.put(BuildingUse.HOUSE,new Place(3042,72,3010));
        var saved=JSON.fromJson(JSON.toJson(t),Town.class);
        check(!saved.linked&&saved.grows()&&saved.meeting.equals(t.meeting)&&saved.completedSites.equals(t.completedSites),"rebind on load");
        var old=JSON.fromJson("{\"id\":\"wold\"}",Town.class);
        check(old.completedSites.isEmpty()&&!old.linked,"legacy town defaults");
        saved.fixedCity=true;check(!saved.grows(),"fixed city");
        saved.fixedCity=false;saved.external=true;check(!saved.grows(),"external village");
        System.out.println("PASS regional growth, mixed-version saves and completed project anchors");
    }
    static void protectedBoundary() {
        StaticMap.Area city=new StaticMap.Area(0,0,100,100);
        check(!city.near(420,40,420,40,300),"village centre outside buffer");
        check(city.near(396,40,400,45,300),"workshop corner inside buffer");
        check(!city.near(400,40,404,45,300),"exactly 300 blocks from the outer wall");
    }
    static void permanentCityUnderPressure() {
        Realm realm=fresh();
        realm.town("minas_tirith","Минас Тирит","gondor",78016,66240,0,0,false);
        Town city=realm.towns.get("minas_tirith");
        city.fixedCity=true; city.housing=0;
        for(Good good:Good.values()) city.add(good,256);
        for(int shift=0;shift<48;shift++) {
            WorldEconomy.advance(realm);
            if(shift==23) realm=JSON.fromJson(JSON.toJson(realm),Realm.class);
        }
        city=realm.towns.get("minas_tirith");
        check(city.fixedCity && city.projects==0 && city.built==0 && city.housing==0,"fixed city planned housing after reload");
    }
    static void contracts() {
        Realm r=fresh(); Town t=r.towns.get("bree"); Citizen c=r.citizen("miller");
        Plot p=new Plot(); p.town=t.id; p.trade=Trade.MILL; p.watermill=true; c.plots.add(p); p.add(Good.GRAIN,2);
        check(WorldEconomy.produce(c,p,t)&&p.get(Good.GRAIN)==0&&p.get(Good.FLOUR)==3&&c.coins==99,"watermill shift");
        Contract k=new Contract(); k.id=1; k.town=t.id; k.quantity=3; k.good=Good.FLOUR; k.price=6;
        k.terms=Terms.SUPPLY; k.period=6; k.next=6; k.ends=24; c.contracts.add(k);
        int store=t.get(Good.FLOUR);
        WorldEconomy.settle(r,"miller",c,k);
        check(t.get(Good.FLOUR)==store+3&&p.get(Good.FLOUR)==0&&c.coins==117&&k.delivered==1&&k.next==12,"contract settlement");
        for(int i=0;i<3;i++) WorldEconomy.settle(r,"miller",c,k);
        check(c.contracts.isEmpty() && k.missed==3 && c.trust.get("bree")==-4,"missed contract");
        int money=c.coins;
        check(!WorldEconomy.produce(c,p,t)&&c.coins==money,"empty mill charged wages");
    }
    static void soldiers() {
        Realm r=fresh(); Town ford=r.towns.get("ford"),watch=r.towns.get("watch"),ash=r.towns.get("ash");
        int guards=ford.guards+watch.guards+r.towns.get("quay").guards;
        WorldEconomy.signal(r,watch); Trip relief=r.trips.getFirst(); Town origin=r.towns.get(relief.from);
        check(ford.guards+watch.guards+r.towns.get("quay").guards+relief.guards==guards && origin.guards<8,"relief duplication");
        try { WorldEconomy.signal(r,watch); throw new AssertionError("beacon spam"); } catch(IllegalArgumentException expected) {}
        r.hour=relief.end-1; WorldEconomy.advance(r); check(watch.guards>8,"relief missing");
        Citizen c=r.citizen("owner"); Plot p=new Plot(); p.town=watch.id; c.plots.add(p); watch.guards=1;
        WorldEconomy.muster(r,ash,watch,false);
        Trip army=r.trips.stream().filter(t->t.kind==Passage.ARMY).findFirst().orElseThrow(); r.hour=army.end-1;
        WorldEconomy.advance(r);
        check(watch.ruler.equals("mordor")&&watch.culture.equals("gondor") && c.plots.contains(p)&&watch.truceUntil>r.hour,"capture erased property or culture");
    }
    static void growth() {
        Realm r=new Realm(); r.found(true,64,64);
        for(int i=0;i<48;i++) WorldEconomy.advance(r);
        check(r.towns.get("bree").projects==0 && r.towns.get("shire").projects>0,"capital/village growth");
        var legacy=JSON.toJsonTree(r.towns.get("shire")).getAsJsonObject();
        legacy.remove("warehouseY");
        check(JSON.fromJson(legacy,Town.class).warehouseY==Integer.MIN_VALUE,"legacy warehouse");
    }
    static void longRun() {
        Realm r=fresh();
        var saver=r.citizen("yearly-saver");saver.coins=500;
        Exchange.deposit(saver,300,0);
        int low=0,poor=0;
        for(int i=0;i<365*24;i++) {
            WorldEconomy.advance(r);
            for(Town t:r.towns.values()) check(t.treasury>=0 && t.guards>=0 && t.goods.values().stream().noneMatch(n->n<0),"negative economy");
            if(i%24==23)for(Town city:r.towns.values()){
                if(city.harvest<0)poor++;
                if(city.get(Good.GRAIN)<12)low++;
            }
            if(i%257==0) r=JSON.fromJson(JSON.toJson(r),Realm.class);
        }
        check(r.citizen("yearly-saver").account.balance==300,"passive savings changed");
        System.out.println("YEAR town-days "+365*r.towns.size()+", poor harvest "+poor+", low grain "+low+", unchanged deposit 300");
        check(r.towns.get("shire").projects>0 && r.news.size()<=24 && r.trips.size()<100,"unbounded or stalled simulation");
    }
}
