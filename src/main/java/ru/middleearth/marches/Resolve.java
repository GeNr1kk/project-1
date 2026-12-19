package ru.middleearth.marches;

/** Posture is shared by attackers. All deadlines are server ticks. */
final class Resolve {
    int stress;
    long last=-1000,openUntil,immuneUntil;
    int load(long t){return Math.max(0,stress-(int)Math.min(stress,Math.max(0,t-last-50)/3));}
    boolean open(long t){return t<openUntil;}
    boolean apply(long t,int amount,int capacity,int window){
        if(amount<=0||t<immuneUntil)return false;
        stress=load(t)+amount;last=t;
        if(stress<capacity)return false;
        stress=0;openUntil=t+window;immuneUntil=openUntil+30;
        return true;
    }
    static int capacity(int slot,double hp){
        if(slot<0)return (int)Math.max(32,Math.min(100,hp*1.5));
        return EncounterBalance.of(slot).late()?155:104;
    }
    static float bonus(boolean late,boolean boss,boolean counter,boolean technique,boolean open,boolean low){
        float factor=1;
        if(counter)factor+=late?.18f:boss?.32f:.65f;
        if(technique)factor+=open?.30f:.22f;
        if(open)factor+=low?(boss?.75f:1.35f):.24f;
        return Math.min(factor,late?1.8f:boss?2.1f:2.8f);
    }
}