package ru.middleearth.marches;

import static ru.middleearth.marches.Realm.*;

/** One introductory supply order per character, independent of recurring commercial contracts. */
final class FirstSteps {
    static final int WHEAT=3, SILVER=45, XP=100;
    enum Step { ORIGIN, OFFER, DELIVERY, TRAINING, LAND, DONE }

    static Step step(Citizen c){
        if(c.origin.isEmpty())return Step.ORIGIN;
        if(!c.firstPaid)return c.firstTown.isEmpty()?Step.OFFER:Step.DELIVERY;
        if(java.util.Arrays.stream(c.hero.spent).sum()==0 && c.hero.points>0)return Step.TRAINING;
        return c.plots.isEmpty()?Step.LAND:Step.DONE;
    }

    static void accept(Citizen c,Town town){
        require(step(c)==Step.OFFER,"Сначала выберите родину. Поручение можно взять только один раз.");
        c.firstTown=town.id;
        c.note("Хлеб для путников · "+town.name+" ждёт "+WHEAT+" пшеницы.");
    }

    static void deliver(Citizen c,Town town,Runnable takeWheat){
        require(step(c)==Step.DELIVERY,"Нет активной поставки.");
        require(c.firstTown.equals(town.id),"Вернитесь в поселение, где взяли поручение.");
        int total=Math.addExact(c.coins,SILVER);
        Math.addExact(town.get(Good.GRAIN),WHEAT);
        takeWheat.run();
        town.add(Good.GRAIN,WHEAT);
        c.coins=total;
        c.firstPaid=true;
        c.note("Хлеб для путников · "+town.name+" получил зерно. Награда — "+SILVER+" серебра.");
    }
}
