package ru.middleearth.marches;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static ru.middleearth.marches.Realm.*;

final class Bell {
    record Site(String id,int x,int y,int z,String hash){}
    static final List<Site> SITES=load();
    static final Site SITE=SITES.getFirst();
    static final UUID ID=UUID.nameUUIDFromBytes("marches:amon_sul:bellkeeper".getBytes(StandardCharsets.UTF_8));
    private static List<Site> load(){
        var sites=new ArrayList<Site>();
        try(var in=new BufferedReader(new InputStreamReader(Objects.requireNonNull(
            Bell.class.getResourceAsStream("/marches/lairs.tsv")),StandardCharsets.UTF_8))){
            for(String line:in.lines().toList()){
                var s=line.split("	");
                sites.add(new Site(s[0],Integer.parseInt(s[1]),Integer.parseInt(s[2]),Integer.parseInt(s[3]),s[4]));
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
        return List.copyOf(sites);
    }
    record Legend(String name,String land,String tale){}
    static final List<Legend> LEGENDS=List.of(
        new Legend("Безымянный Звонарь","Амон Сул","Ударом колокола он зовёт смену, которая не вернётся."),
        new Legend("Вестник без лица","Форност","Под истлевшим стягом слышны голоса последней рати."),
        new Legend("Лилейная вдова","Аннуминас","Она помнит имена всех, кто не вернулся с озера."),
        new Legend("Мостоступ","Тарбад","Во время разлива у затонувшего моста вырастают ноги."),
        new Legend("Четырёхрукий горн","Мория","В его груди ещё тлеет жар заброшенной кузни."),
        new Legend("Самоцветный слепец","Эребор","Он ищет жилы камня по дрожанию золотых крошек."),
        new Legend("Пустое седло","Эдорас","Он приходит к курганам за всадником на исходе луны."),
        new Legend("Ночная пряха","Лихолесье","На её крыльях убывает луна, даже когда небо закрыто."),
        new Legend("Смотритель отмели","Дол Амрот","Он носит на плечах обломки затонувших причалов."),
        new Legend("Дымный корень","Изенгард","Из пней у старых печей выросло дерево с огненным сердцем."));
    enum State { UNSEEN, OCCUPIED, SEALED, AWAKE, SILENT }
    State state=State.UNSEEN;
    int hour;
    static final class Moon {
        int stage;
        boolean fallen;
        Set<String> paid=new HashSet<>();
    }
    static class Record {
        int clues;
        boolean witnessed,paid;
    }
    boolean admissible(String fingerprint){
        return state==State.UNSEEN&&SITE.hash.equals(fingerprint);
    }
    void clue(Citizen c,int expected){
        require(state!=State.OCCUPIED&&state!=State.UNSEEN,"Вход недоступен.");
        require(expected==c.bell.clues&&expected<2,"След уже изучен.");
        c.bell.clues++;
        c.note(expected==0?"Амон Сул · у межевого камня выбита звезда.":"Амон Сул · три знака на бронзе. Запад, север, восток.");
    }
    int seals;
    void seal(Citizen c,int which){
        require(state==State.SEALED&&c.bell.clues==2,"Сначала прочтите оба знака на склоне.");
        require(which==seals,"Неверный знак. Читайте от заката к рассвету.");
        if(++seals==3)state=State.AWAKE;
    }
    boolean finish(Realm r){
        if(state!=State.AWAKE)return false;
        state=State.SILENT;
        hour=r.hour;
        r.report("В глубинах Амон Сул умолк последний колокол. Архив открыт для путников.");
        return true;
    }
    int claim(Citizen c){
        require(state==State.SILENT&&c.bell.clues==2&&!c.bell.paid,"Запись недоступна или уже получена.");
        c.bell.paid=true;
        int silver=c.bell.witnessed?EncounterBalance.of(0).silver():25;
        c.coins+=silver;
        c.note(c.bell.witnessed?"Звонарь Амон Сул · я вернул дозору его имена.":"Амон Сул · со следов экспедиции снята копия имён.");
        return silver;
    }
}
