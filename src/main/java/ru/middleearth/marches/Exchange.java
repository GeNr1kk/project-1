package ru.middleearth.marches;

import java.util.*;
import static ru.middleearth.marches.Realm.*;

/** Mutations run on the server thread. A sale moves its escrow into a collection receipt. */
final class Exchange {
    record Goods(Good kind,int count){}
    record Lot(int id,String seller,String town,Goods goods,int price,int expires){}
    record Loan(String town,int due){}
    static final class Account {
        int balance;
        Loan loan;
        List<String> history=new ArrayList<>();
        List<Goods> receipts=new ArrayList<>();
        void line(int hour,String text){
            history.add(0,stamp(hour)+"   "+text);
            if(history.size()>16)history.removeLast();
        }
    }
    int serial;
    Map<Integer,Lot> lots=new LinkedHashMap<>();
    static String stamp(int hour){return "Д"+(1+hour/24)+" · "+hour%24+" ч";}
    private static int plus(int a,int b){
        require(b>0&&a>=0&&a<=Integer.MAX_VALUE-b,"Сумма превышает предел счёта.");
        return a+b;
    }
    static void deposit(Citizen c,int n,int now){
        require(n>0&&c.coins>=n,"Не хватает серебра в кошельке.");
        c.account.balance=plus(c.account.balance,n);c.coins-=n;
        c.account.line(now,"Вклад +"+n);
    }
    static void withdraw(Citizen c,int n,int now){
        require(n>0&&c.account.balance>=n,"Недостаточно средств на вкладе.");
        c.coins=plus(c.coins,n);c.account.balance-=n;
        c.account.line(now,"Выдача −"+n);
    }
    static void wire(Citizen from,Citizen to,int n,int now){
        require(from!=to&&n>0&&from.account.balance>=n,"Проверьте получателя и сумму перевода.");
        to.account.balance=plus(to.account.balance,n);from.account.balance-=n;
        from.account.line(now,"Перевод −"+n);to.account.line(now,"Перевод +"+n);
    }
    static void borrow(Citizen c,Town t,int now,Runnable reserve){
        require(c.account.loan==null&&c.debts.isEmpty(),"Сначала погасите прежний долг.");
        require(t.treasury>=60,"Казне не хватает серебра.");
        int wallet=plus(c.coins,60);
        reserve.run();
        t.treasury-=60;c.coins=wallet;
        c.account.loan=new Loan(t.id,now+72);c.account.line(now,"Заём +60 · залог 1 алмаз");
    }
    static int price(Loan loan,int now){return now>loan.due?69:63;}
    static void repay(Realm r,Citizen c,Loan expected,int quoted,Runnable restore){
        require(expected!=null&&expected==c.account.loan&&quoted==price(expected,r.hour),"Условия изменились. Откройте кредит заново.");
        Town t=r.towns.get(expected.town);
        require(t!=null&&c.coins>=quoted,"Для погашения не хватает серебра или недоступен кредитор.");
        int treasury=plus(t.treasury,quoted);
        restore.run();
        c.coins-=quoted;t.treasury=treasury;c.account.loan=null;
        c.account.line(r.hour,"Возврат −"+quoted+" · залог выдан");
    }
    Lot post(Realm r,String owner,Town t,Goods goods,int price,Runnable reserve){
        require(price>0&&price<=100000&&goods.count>0&&goods.count<=64,"Проверьте цену и размер партии.");
        require(lots.values().stream().noneMatch(l->l.seller.equals(owner)),"Сначала закройте прежний лот.");
        require(r.citizens.containsKey(owner)&&serial<Integer.MAX_VALUE,"Нельзя зарегистрировать лот.");
        Lot l=new Lot(serial+1,owner,t.id,goods,price,r.hour+48);
        reserve.run();
        lots.put(++serial,l);r.citizens.get(owner).account.line(r.hour,"Размещён лот №"+l.id);
        return l;
    }
    void cancel(Realm r,String owner,Lot lot){
        require(lot!=null&&lots.get(lot.id)==lot&&lot.seller.equals(owner),"Лот недоступен.");
        Account a=r.citizens.get(owner).account;
        lots.remove(lot.id);a.receipts.add(lot.goods);
        a.line(r.hour,(r.hour>=lot.expires?"Истёк срок №":"Снят лот №")+lot.id);
    }
    void expire(Realm r){
        for(var l:List.copyOf(lots.values()))if(r.hour>=l.expires)cancel(r,l.seller,l);
    }
    void buy(Realm r,String buyer,Town t,Lot l){
        require(l!=null&&lots.get(l.id)==l&&r.hour<l.expires&&l.town.equals(t.id),"Этот лот уже недоступен.");
        Citizen c=r.citizens.get(buyer),seller=r.citizens.get(l.seller);
        require(c!=null&&seller!=null&&c!=seller,"Нельзя купить свой лот.");
        require(c.coins>=l.price,"Не хватает серебра.");
        int balance=plus(seller.account.balance,l.price);
        lots.remove(l.id);c.coins-=l.price;seller.account.balance=balance;
        c.account.receipts.add(l.goods);
        c.account.line(r.hour,"Покупка №"+l.id+" −"+l.price);
        seller.account.line(r.hour,"Продажа №"+l.id+" +"+l.price);
    }
    static void collect(Account a,Goods expected,Runnable deliver){
        require(!a.receipts.isEmpty()&&a.receipts.getFirst()==expected,"Партия уже выдана.");
        deliver.run();a.receipts.removeFirst();
    }
}
