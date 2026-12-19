package ru.middleearth.marches;

/** Tick-based resource shared by melee, shields, footwork and archery. */
final class Tempo {
    boolean casting;
    int energy=100;
    long broken,ready,parry,dodge,recover,skillReady,nextImpact,aimTick=-1;
    char form='P';
    int pressure,side;
    static final int[] COST={19,16,14,31,23,18,21,17,25,34};
    // Each row follows Resonance.ARTS. P = parry, H = heavy, A = area.
    static final String[] FORMS={"PHA","PAP","APH","HPA","HAP","APH","PHP","PHA","PAH","PAH"};
    static char form(int id){return FORMS[id/3].charAt(id%3);}
    static int pressure(int id,int phase){
        return COST[id/3]+(form(id)=='H'?12:form(id)=='A'?8:0)+Math.max(0,phase-1)*3;
    }
    boolean spend(long t,int cost){
        if(t<broken||energy<cost)return false;
        energy-=cost;recover=t+22;return true;
    }
    boolean defend(long t,int cost){
        if(t<broken)return false;
        if(energy>cost)return spend(t,cost);
        energy=0;broken=t+36;recover=broken;parry=dodge=0;return false;
    }
    boolean begin(long t,int direction){
        if(t<ready||direction<0||direction>3||!spend(t,direction==0?18:26))return false;
        ready=t+(direction==0?18:23);side=direction;
        if(direction==0)parry=t+7;else dodge=t+5;
        return true;
    }
    void tick(long t,boolean guarding,boolean running){
        if(t>=recover&&energy<100&&(!guarding||t%4==0)&&(!running||t%2==0))energy=Math.min(100,energy+1);
    }
    static int culture(String oath,String race){
        return switch(oath){
            case "gondor"->1; case "rohan"->2;case "dale","north"->3;
            case "mordor","isengard"->4;case "east","harad"->5;
            default->switch(race){case "Эльф"->6;case "Гном"->7;case "Хоббит"->8;case "Орк"->4;default->1;};
        };
    }
}