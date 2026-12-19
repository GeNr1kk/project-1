package ru.middleearth.marches;

final class RoadCycle {
    enum Sky {CLEAR,FOG,BLIZZARD,DUST,RAIN}
    enum Kind {CART,TRAVELLER,REFUGEES}
    record Stop(long at,Kind kind,long expires,long next,boolean helped){
        Stop finish(long now){return new Stop(at,kind,Math.min(expires,now+600),next,true);}
        boolean open(long now){return !helped&&now<expires;}
    }
    static Sky sky(String biome,int y,long time){
        long phase=Math.floorDiv(time,6000);
        int roll=Math.floorMod(phase*7+biome.hashCode(),10);
        if(roll<4)return Sky.CLEAR;
        boolean ice=biome.contains("forochel")||biome.contains("forodwaith")||biome.contains("snow")
            ||biome.contains("tundra")||biome.contains("frozen")||biome.contains("ice_")||
            (y>100&&(biome.contains("mountain")||biome.contains("erebor")||biome.contains("angmar")));
        if(ice)return roll<9?Sky.BLIZZARD:Sky.FOG;
        if(biome.contains("desert")||biome.contains("harad")||biome.contains("mordor")||biome.contains("gorgoroth"))
            return roll<8?Sky.DUST:Sky.CLEAR;
        return roll<7||Math.floorMod(time,24000)>=18000?Sky.FOG:Sky.RAIN;
    }
    static long area(int x,int z){return ((long)(x>>9)<<32)|((z>>9)&0xffffffffL);}
    static Kind kind(long area,long now){
        return Kind.values()[Math.floorMod(Long.hashCode(area)+now/24000,3)];
    }
}
