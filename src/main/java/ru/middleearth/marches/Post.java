package ru.middleearth.marches;

import ru.middleearth.marches.routes.RoadNet;

import java.util.*;
import static ru.middleearth.marches.Realm.*;

/** Persistent post and coach records. No client objects or live inventory references. */
final class Post {
    enum Kind {
        LETTER("Письмо"), PARCEL("Посылка"), SILVER("Перевод");
        final String label;
        Kind(String label){this.label=label;}
    }
    record Draft(String to,String address,Kind kind,String text,String item,int silver){}
    record Envelope(long number,String sender,String name,Draft body,int hour){}
    record Route(String from,String to,int distance,int price,int seconds){}
    record Ticket(Route route,long due){}
    String address="";
    List<Envelope> inbox=new ArrayList<>();
    List<String> receipts=new ArrayList<>();
    List<String> letters=new ArrayList<>();
    Ticket ride;
    boolean notified;

    private static void add(List<String> records,String entry){
        records.addFirst(entry);
        if(records.size()>32)records.removeLast();
    }
    private void receipt(String text){add(receipts,text);}
    static String lookup(Realm r,String address){
        String found=null;
        for(var entry:r.citizens.entrySet())if(!address.isBlank()&&entry.getValue().post.address.equalsIgnoreCase(address)){
            require(found==null,"Неоднозначный адрес. Получателю нужно войти заново.");
            found=entry.getKey();
        }
        require(found!=null,"Адресат ещё не зарегистрирован на почте.");
        return found;
    }
    static Envelope send(Realm r,String sender,Draft draft,Runnable reserve){
        Citizen c=r.citizens.get(sender),target=r.citizens.get(draft.to);
        require(c!=null&&target!=null&&lookup(r,draft.address).equals(draft.to),"Адрес изменился.");
        Post box=target.post;
        require(box.inbox.size()<32,"У получателя заполнена почтовая сумка.");
        require(r.postSerial<Long.MAX_VALUE,"Номера квитанций исчерпаны.");
        require(!draft.text.isBlank()&&draft.text.length()<=160,"Нужно от 1 до 160 знаков.");
        if(draft.kind==Kind.PARCEL){
            require(!draft.item.isBlank()&&draft.item.length()<=16384,"Слишком объёмная посылка.");
            reserve.run();
        }else if(draft.kind==Kind.SILVER){
            require(draft.silver>0&&draft.silver<=100000&&c.coins>=draft.silver,"Проверьте сумму в кошельке.");
            c.coins-=draft.silver;c.account.line(r.hour,"Почта −"+draft.silver);
        }
        var envelope=new Envelope(++r.postSerial,sender,c.post.address,draft,r.hour);
        box.inbox.add(envelope);box.notified=false;
        c.post.receipt("Отправлено №"+envelope.number+" · "+draft.address+" · "+draft.kind.label+
            (draft.kind==Kind.LETTER?"":" · "+draft.text));
        return envelope;
    }
    static void receive(Realm r,String recipient,Envelope e,Runnable deliver){
        var c=r.citizens.get(recipient);
        require(c!=null&&e!=null&&recipient.equals(e.body.to)&&c.post.inbox.contains(e),"Отправление уже выдано.");
        switch(e.body.kind){
            case LETTER -> add(c.post.letters,"№"+e.number+" · "+e.name+"\n"+e.body.text);
            case SILVER -> {
                int n=e.body.silver;
                require(n>0&&c.coins<=Integer.MAX_VALUE-n,"Освободите место в кошельке.");
                c.coins+=n;c.account.line(r.hour,"Почта +"+n);
            }
            case PARCEL -> deliver.run();
        }
        c.post.inbox.remove(e);
        c.post.receipt("Получено №"+e.number+" · "+e.name+" · "+e.body.kind.label);
        var sender=r.citizens.get(e.sender);
        if(sender!=null)sender.post.receipt("Вручено №"+e.number+" · "+c.post.address+" · "+Exchange.stamp(r.hour));
    }
    static Route quote(Citizen c,Town from,Town to){
        if(from==null||to==null||from==to||from.external||to.external||to.meeting==null||
            !c.discovered.contains(from.id)||!c.discovered.contains(to.id))return null;
        var leg=RoadNet.active==null?null:RoadNet.active.between(from.id,to.id);
        int distance=leg!=null?leg.distance():(int)Math.ceil(Math.hypot((double)from.x-to.x,(double)from.z-to.z));
        return new Route(from.id,to.id,distance,8+Math.min(92,distance/1500),8+Math.min(22,distance/3500));
    }
    static void depart(Citizen c,Town from,Town to,Route offer,long now){
        require(c.post.ride==null,"Уже есть оплаченный рейс.");
        require(offer!=null&&offer.equals(quote(c,from,to)),"Маршрут изменился.");
        require(c.coins>=offer.price,"Недостаточно серебра в кошельке.");
        c.coins-=offer.price;
        c.post.ride=new Ticket(offer,now+20L*offer.seconds);
        c.post.receipt("Билет · "+from.name+" → "+to.name+" · −"+offer.price);
    }
    static void finish(Citizen c,Ticket expected,boolean arrived){
        require(expected!=null&&expected==c.post.ride,"Билет закрыт.");
        int fare=expected.route.price;
        if(!arrived){
            if(c.coins<=Integer.MAX_VALUE-fare)c.coins+=fare;
            else {
                require(c.account.balance<=Integer.MAX_VALUE-fare,"Нет места для возврата.");
                c.account.balance+=fare;
            }
        }
        c.post.ride=null;
        c.post.receipt(arrived?"Поездка завершена":"Билет возвращён · +"+fare);
    }
}
