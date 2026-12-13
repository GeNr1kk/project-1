package ru.middleearth.marches;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.MarketCommands.*;

final class Estates {
    static void act(ServerPlayer player,Realm r,Town t,Citizen c,String[] a) {
        if(a[0].equals("claim")) {
            require(c.plots.stream().noneMatch(v->v.town.equals(t.id)),"У вас уже есть местный участок.");
            int x=player.getBlockX(),z=player.getBlockZ();
            require(t.distance(x,z)>=18 && t.distance(x,z)<=54,"Выберите участок в 18–54 блоках от центра.");
            for(Citizen other:r.citizens.values()) for(Plot q:other.plots)
                require(Math.abs(q.x-x)>12 || Math.abs(q.z-z)>12,"Участки пересекаются.");
            spend(c,45); t.treasury+=45;
            Plot p=new Plot(); p.town=t.id; p.x=x; p.y=player.getBlockY(); p.z=z; c.plots.add(p);
            c.note("Получена земля в "+t.name+" у "+x+", "+z+"."); bounds(player,p); say(player,"Куплен участок 13 × 13."); return;
        }
        if(a[0].equals("land")) {
            say(player,t.name+" · земля и предприятия");
            Plot p=c.plots.stream().filter(v->v.town.equals(t.id)).findFirst().orElse(null);
            if(p==null) { link(player,"Купить землю здесь за 45 серебра","/marches claim"); return; }
            say(player,"Участок ["+(p.x-6)+", "+(p.z-6)+"] — ["+(p.x+6)+", "+(p.z+6)+"]."); bounds(player,p);
            if(p.trade==null) for(Trade trade:Trade.values()) link(player,"Открыть: "+trade.label+" · поставить "+trade.station,"/marches open "+trade);
            else {
                say(player,p.trade.label+" · работник "+(p.worker.isEmpty()?"вакансия":p.worker)+" · управление "+(p.manager?"поручено":"личное"));
                for(Good g:Good.values()) if(p.get(g)>0) say(player,g.label+" ×"+p.get(g));
                row(player,"Работа","Нанять за 8","hire","Управляющий","manage","Работать","work","Запасти сырьё","deposit "+p.trade.input+" 2");
                if(p.trade.output!=null) link(player,"Забрать продукцию","/marches take "+p.trade.output+" 2");
            }
            return;
        }
        Plot p=plot(c,t);
        switch(a[0]) {
            case "open" -> {
                require(p.trade==null,"Дело уже открыто.");
                Trade tr=kind(Trade.class,a,1); boolean present=false;
                var block=BuiltInRegistries.BLOCK.get(ResourceLocation.withDefaultNamespace(tr.station));
                for(BlockPos pos:BlockPos.betweenClosed(p.x-6,p.y-3,p.z-6,p.x+6,p.y+7,p.z+6))
                    if(player.level().getBlockState(pos).is(block)) { present=true; break; }
                require(present,"Сначала постройте рабочее место на своей земле: "+tr.station+".");
                if(tr==Trade.MILL) for(BlockPos pos:BlockPos.betweenClosed(p.x-7,p.y-3,p.z-7,p.x+7,p.y+1,p.z+7))
                    if(player.level().getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)) { p.watermill=true; break; }
                spend(c,12); t.treasury+=12; p.trade=tr; c.note("Открыто дело — "+tr.label+"."); say(player,"Открыто: "+tr.label+(p.watermill?" · водяное колесо даёт дополнительную муку.":"."));
            }
            case "hire" -> {
                require(p.trade!=null && p.worker.isEmpty(),"Откройте дело со свободным местом.");
                Resident v=t.residents.stream().filter(w->!w.minor()&&w.employer.isEmpty())
                        .min(Comparator.comparingInt(w->w.job.equals(p.trade==Trade.FORGE?"smith":"miller")?0:1)).orElseThrow(()->new IllegalArgumentException("Свободных жителей нет."));
                spend(c,8); if(v.parcel!=null)v.parcel.returnTo(t,v); p.worker=v.id; p.manager=true; v.employer=player.getStringUUID(); say(player,v.name+" нанят. Работа каждые 6 игровых часов при наличии сырья и серебра.");
            }
            case "manage" -> { require(!p.worker.isEmpty(),"Наймите жителя."); p.manager=!p.manager; say(player,p.manager?"Делом управляет работник.":"Вы управляете лично."); }
            case "work" -> { require(p.trade!=null&&WorldEconomy.produce(c,p,t),"Нужны рабочее место, 2 сырья, 1 серебро и покупатель для услуг."); say(player,"Смена завершена."); }
            case "deposit","take" -> {
                Good g=kind(Good.class,a,1); int n=number(a,2,1,64); var item=Marches.item(g.item);
                if(a[0].equals("deposit")) { remove(player,item,n); p.add(g,n); }
                else { p.add(g,-n); give(player,item,n); }
                say(player,"На вашем складе: "+g.label+" ×"+p.get(g)+".");
            }
            case "contract" -> {
                if(a.length==1) {
                    say(player,"Договор: /marches contract <supply|purchase|freight> <товар> <объём> <период в часах> <число поставок>.");
                    row(player,"Предложения","Закупать зерно","contract purchase grain 4 24 7","Поставлять муку","contract supply flour 4 24 7","Возить муку","contract freight flour 4 24 7");
                    return;
                }
                require(c.contracts.size()<8,"Уже заключено восемь договоров.");
                Contract k=new Contract(); k.terms=kind(Terms.class,a,1); k.good=kind(Good.class,a,2);
                k.quantity=number(a,3,1,32); k.period=number(a,4,6,168);
                require(k.period%6==0,"Период должен быть кратен шести часам.");
                int deliveries=number(a,5,1,24);
                require(c.trust.getOrDefault(t.id,0)>-10,"Поселение пока отказывается от долгосрочных поставок.");
                k.id=++r.serial; k.town=t.id; k.price=t.quote(k.good,c.skill,k.terms==Terms.PURCHASE,r.hour);
                k.next=(r.hour/6)*6+k.period; k.ends=k.next+(deliveries-1)*k.period;
                c.contracts.add(k); c.note("Договор №"+k.id+" с "+t.name+" — "+k.good.label+" по "+k.price+".");
                say(player,"Договор №"+k.id+" подписан. Фиксированная цена "+k.price+", первая поставка в час "+k.next+".");
            }
        }
    }
    private static void bounds(ServerPlayer player,Plot p) {
        for(int i=-6;i<=6;i++) for(int side:new int[]{-6,6}) {
            player.serverLevel().sendParticles(player,ParticleTypes.HAPPY_VILLAGER,true,p.x+i+.5,p.y+.5,p.z+side+.5,1,0,0,0,0);
            player.serverLevel().sendParticles(player,ParticleTypes.HAPPY_VILLAGER,true,p.x+side+.5,p.y+.5,p.z+i+.5,1,0,0,0,0);
        }
    }
}
