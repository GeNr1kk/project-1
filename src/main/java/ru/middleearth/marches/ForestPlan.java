package ru.middleearth.marches;

/** Candidates compete in world coordinates. Adjacent chunks reconstruct the same canopy. */
final class ForestPlan {
    static final int REACH=9;
    enum Grove { DARK, ANCIENT, GOLD, ORCHARD, OPEN, PLAIN }
    record Tree(int x,int z,int height,int radius,int arms,int rotation,Grove grove) {}

    static Tree at(GondorPlan plan,int x,int z,Grove grove){
        int priority=plan.noise(x,z,65536);
        if(priority>=2700)return null;
        double patch=Math.sin(x*.053+plan.noise(31,3,71))+Math.cos(z*.069+plan.noise(5,7,91))
            +.7*Math.sin((x+z)*.113);
        int threshold=switch(grove){
            case DARK -> 1720;
            case ANCIENT -> 1220;
            case GOLD -> 630;
            case ORCHARD -> 320;
            case OPEN -> 30;
            case PLAIN -> 116;
        };
        if(priority>=threshold*Math.clamp(1+.63*patch,.015,1.55))return null;
        for(int a=-4;a<=4;a++)for(int b=-4;b<=4;b++){
            if(a*a+b*b>16)continue;
            int other=plan.noise(x+a,z+b,65536);
            if(other<priority||other==priority&&(a<0||a==0&&b<0))return null;
        }
        int age=plan.noise(x+101,z-45,10);
        int height=switch(grove){
            case GOLD -> 17+age*2;
            case DARK -> 8+age;
            case ANCIENT -> 9+age;
            default -> 4+age/2;
        };
        int radius=switch(grove){
            case GOLD -> 4+age/4;
            case ANCIENT,DARK -> 3+age/4;
            default -> 2+age/5;
        };
        return new Tree(x,z,height,radius,radius+1,plan.noise(x-77,z,360),grove);
    }
}
