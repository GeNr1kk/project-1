package ru.middleearth.marches;

import com.google.gson.Gson;
import java.util.*;
import static ru.middleearth.marches.EconomyTest.check;
import static ru.middleearth.marches.Lore.*;

final class MagicTest {
    static void run(){
        var json=new Gson();
        var hero=json.fromJson("{\"preparedArt\":\"STAR\",\"lore\":[\"Eldar:0\"]}",Realm.Citizen.class);
        check(prepared(hero)==Art.STAR&&known(hero,hero.previousArt)==null,"old book");
        hero.hero.skills=5;
        check(!choose(hero,-1,true)&&!choose(hero,360,true)&&!choose(hero,54,true),"server bounds and gates");
        check(choose(hero,1,false)&&choose(hero,3,false)&&hero.hero.skills==0,"survival cost");
        check(!choose(hero,54,false)&&prepared(hero)==Art.LANTERN,"overspend");
        check(choose(hero,0,false)&&!choose(hero,0,false)&&hero.hero.skills==0,"free preparation");
        check(known(hero,hero.previousArt)==Art.LANTERN,"last prepared");
        check(choose(hero,54,true)&&prepared(hero)==Art.SILVER_WATCH,"specialty");
        check(!choose(hero,162,true)&&choose(hero,45,true)&&choose(hero,162,true),"two school requirement");
        var hybrid=art(162);
        check(school(162)==0&&partner(162)==5&&casting(hero.lore,hybrid,i->i==5?7:3,false)==7,"stronger stat");
        check(choose(hero,163,true)&&casting(hero.lore,hybrid,i->i==5?7:3,false)==8,"hybrid focus");
        var ids=new HashSet<String>();
        var names=new HashSet<String>();
        var c=new Realm.Citizen();
        int count=0,edges=0;
        for(int n=0;n<SIZE;n++){
            check(ids.add(id(n))&&names.add(name(n))&&!description(n).isBlank(),"unique node "+n);
            for(int parent:parents(n)){
                check(parent<n&&c.lore.remove(id(parent)),"parent "+n);
                check(!available(c.lore,n),"mandatory "+parent+" for "+n);
                c.lore.add(id(parent));edges++;
            }
            check(choose(c,n,true),"unreachable "+n);
            check(!choose(c,n,true),"duplicate "+n);
            var a=art(n);
            if(a==null)continue;
            count++;
            check(prepared(c)==a&&node(a)==n,"prepare "+n);
            if(n>=BASE){
                var w=a.weave;
                check(duration(c.lore,a)==(w.first().timed()||w.second().timed()?w.seconds()*20:0)&&!echo(c.lore,a),"premature bonus "+n);
                check(!w.echo().hostile&&(!a.targeted||w.first().hostile),"targets "+n);
                check(w.radius()!=0||!w.first().hostile&&!w.second().hostile,"untargeted "+n);
            }
        }
        check(count==90&&count==Art.values().length&&edges==DestinyMap.EDGES.size(),"complete tree");
        var copy=json.fromJson(json.toJson(c),Realm.Citizen.class);
        check(copy.lore.equals(ids)&&prepared(copy)==art(354)&&known(copy,copy.previousArt)==art(351),"reload");
        for(var a:Art.values())if(a.weave!=null){
            int n=node(a);
            check(casting(copy.lore,a,i->2,false)==6,"d20 "+a);
            check(ticks(copy.lore,a)==a.cooldown*4/5*4/5,"cooldown "+a);
            check(casting(copy.lore,a,i->2,true)==(Paths.mastery(n)?8:6),"resolve "+a);
            boolean pair=n>=Paths.HYBRID&&n<Paths.CROWN;
            check(echo(copy.lore,a)!=pair,"echo "+a);
            boolean longer=!pair&&(Paths.mastery(n)||n%9==0);
            boolean timed=a.weave.first().timed()||a.weave.second().timed();
            check(!longer||timed,"duration upgrade without a timed effect "+a);
            check(duration(copy.lore,a)==(timed?a.weave.seconds()*(longer?30:20):0),"duration "+a);
        }
        System.out.println("PASS 360 magic nodes, 90 spells, 270 passives, prerequisites, survival, creative, d20, reload");
    }
}
