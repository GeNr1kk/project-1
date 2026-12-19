package ru.middleearth.marches;

import ru.middleearth.marches.dice.*;
import java.util.random.RandomGenerator;

record Check(int face,int bonus,int dc) {
    static Check roll(RandomGenerator rng,int bonus,int dc){
        return new Check(new DiceRoller(rng).d20(RollMode.NORMAL).total(),bonus,dc);
    }
    boolean passed(){return face==20 || (face!=1 && face+bonus>=dc);}
    String outcome(){return face==20?"Критический успех":face==1?"Критическая неудача":passed()?"Успех":"Неудача";}
    String sum(){return face+(bonus<0?" − ":" + ")+Math.abs(bonus)+" = "+(face+bonus)+"  /  "+dc;}
    int discount(){return !passed()?0:face==20?25:15;}
    static int price(int base,int percent){return percent<=0?base:Math.max(1,base-Math.max(1,base*percent/100));}
}
