package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Realm.*;

/** Only the first restorer owns the original. Other readers keep a rubbing and their own oath. */
final class Rings {
    enum Legend {
        ROAD("bree","Кольцо путника","Синдарин","Писец Бри отметил три стоянки. Сшей края листа и ищи библиотеку под знаком звезды.",
            "êl · звезда / annon · врата / sîr · река","Сначала открылись врата. За ними текла река. Последней взошла звезда.","120",
            "Смотритель переправы прятал в ободе имена тех, кому дал ночлег.","Скорость","Невидимость"),
        DEEP("halls","Печать глубин","Кхуздул","В Чертогах забыли имя литейщика. На обрывках сохранился порядок трёх ударов.",
            "baraz · красный / kheled · стекло / zigil · серебро","Серебро легло в красный жар. Последним в оправу вставили стекло.","201",
            "Литейщик отдал свою печать тем, кто выводил семьи из шахты.","Спешка","Ночное зрение"),
        TIDE("ford","Обруч прилива","Квенья","У Гондорской переправы пропал ларец. На трёх листах сохранился путь его хранительницы.",
            "elen · звезда / alda · дерево / ailin · озеро","Звезда отразилась в озере. Последним увидели дерево на берегу.","021",
            "Хранительница оставила обруч у воды в память о спасённых лодочниках.","Дыхание","Прыгучесть");
        final String town,title,language,rumor,gloss,riddle,order,origin,light,shadow;
        final String[] words;
        Legend(String town,String title,String language,String rumor,String gloss,
               String riddle,String order,String origin,String light,String shadow){
            this.town=town;this.title=title;this.language=language;this.rumor=rumor;this.gloss=gloss;
            this.words=Arrays.stream(gloss.split(" / ")).map(word->word.split(" ")[0]).toArray(String[]::new);this.riddle=riddle;this.order=order;this.origin=origin;
            this.light=light;this.shadow=shadow;
        }
        // Surveyed walking surfaces. The height map can return a roof or the top of a mountain.
        private static final int[][][] SITES={
            {{-4,66,3},{-55,67,-55},{-55,66,-3},{-55,67,53},{0,65,55}},
            {{22,98,-21},{27,94,-38},{23,93,-55},{39,92,-52},{55,100,-49}},
            {{-8,64,25},{-54,63,-13},{-54,73,21},{-55,77,55},{-22,66,55}}
        };
        int x(Town t,int stage){return t.x+SITES[ordinal()][stage][0];}
        int y(int stage){return SITES[ordinal()][stage][1];}
        int z(Town t,int stage){return t.z+SITES[ordinal()][stage][2];}
    }
    enum Path { NONE,LIGHT,DARK,CLEAN }
    static final class Page {
        int scraps,letters;
        boolean key,study,restored;
        Path path=Path.NONE;
        int stage(){return scraps<3?scraps:!key?3:4;}
        String status(){
            if(path!=Path.NONE)return switch(path){case DARK->"Тьма";case CLEAN->"Очищено";default->"Свет";};
            return restored?"Выбор":key?"Тайник":scraps==3?"Шифр":scraps+" / 3";
        }
    }
    static final class Journal {
        Map<Legend,Page> pages=new EnumMap<>(Legend.class);
        int corruption;
        long ready;
        Legend tracking;
        boolean ending;
        String verdict="";
        Page page(Legend k){return pages.computeIfAbsent(k,x->new Page());}
        long complete(){return pages.values().stream().filter(p->p.path!=Path.NONE).count();}
        void change(int n){corruption=Math.clamp(corruption+n,0,100);}
    }
    static final class Relic {
        String keeper;
        int hour;
        Path fate=Path.NONE;
        Relic(String id,int hour){keeper=id;this.hour=hour;}
    }
    Map<Legend,Relic> collection=new EnumMap<>(Legend.class);
    static void near(Legend k,Page page,Town town,int x,int z,int expected){
        require(k.town.equals(town.id)&&page.stage()==expected,"Карта изменилась. Откройте её снова.");
        require(Math.hypot(x-k.x(town,expected),z-k.z(town,expected))<=6,"Подойдите к метке на карте.");
    }
    static void search(Citizen c,Legend k,int expected){
        var p=c.rings.page(k);
        require(p.scraps==expected&&expected<3,"Этот обрывок уже найден.");
        p.scraps++;
        c.note(k.title+" · фрагмент карты "+p.scraps+" из 3.");
    }
    static void study(Citizen c,Legend k){
        var p=c.rings.page(k);
        require(p.scraps==3&&!p.key&&!p.study,"Перевод уже записан.");
        p.study=true;
        c.rings.change(-3);
        c.note(k.language+" · "+k.gloss);
    }
    static boolean rune(Citizen c,Legend k,int index,int expected){
        var p=c.rings.page(k);
        require(p.study&&!p.key&&p.letters==expected,"Прочтите словарь библиотеки.");
        if(k.order.charAt(expected)-'0'!=index){p.letters=0;return false;}
        if(++p.letters==3){
            p.key=true;
            c.note(k.title+" · разгадан шифр библиотеки. Ключ сохранён.");
        }
        return true;
    }
    void restore(Realm r,String id,Legend k,boolean original,Runnable consume){
        var c=r.citizen(id);var p=c.rings.page(k);
        require(p.key&&!p.restored,"Восстановление уже завершено или нет ключа.");
        require(original==!collection.containsKey(k),"У тайника уже побывали. Обновите запись.");
        if(original){
            consume.run();
            collection.put(k,new Relic(id,r.hour));
            r.report("Восстановлена реликвия «"+k.title+"». В библиотеке остался её оттиск.");
        }
        p.restored=true;
        if(c.rings.tracking==k)c.rings.tracking=null;
        c.note(k.title+(original?" · оригинал. ":" · оттиск. ")+k.origin);
    }
    void oath(Realm r,String id,Legend k,Path path){
        var c=r.citizen(id);var p=c.rings.page(k);var item=collection.get(k);
        require(item!=null&&p.restored,"Сначала изучите находку.");
        boolean clean=path==Path.CLEAN;
        require(clean?p.path==Path.DARK:p.path==Path.NONE&&path!=Path.NONE,"Решение уже принято.");
        if(clean){require(c.coins>=20,"Для очищения нужно 20 серебра.");c.coins-=20;}
        boolean dark=path==Path.DARK;
        p.path=path;
        if(id.equals(item.keeper))item.fate=path;
        c.rings.change(clean?-35:dark?25:-5);
        c.credit(r.towns.get(k.town),clean?6:dark?-5:4);
        c.note(k.title+" · "+(clean?"Клятва очищена.":dark?"Скрыты имена хранителей.":"Имена открыты общине."));
    }
    static void invoke(Citizen c,Legend k,long now){
        var j=c.rings;var p=j.page(k);
        require(p.path!=Path.NONE&&now>=j.ready,"Сила пока недоступна.");
        j.ready=now+2400;
        if(p.path==Path.DARK)j.change(5);
    }
    static void finish(Citizen c){
        var j=c.rings;
        require(j.complete()==Legend.values().length&&!j.ending,"Закончите три истории.");
        j.ending=true;
        j.verdict=j.pages.values().stream().anyMatch(p->p.path==Path.DARK)?
            "Запечатанный свиток. Совет ждёт объяснения, почему часть имён скрыта.":
            "Открытый свиток. Семьи хранителей снова названы в летописи.";
        c.note(j.verdict);
    }
}
