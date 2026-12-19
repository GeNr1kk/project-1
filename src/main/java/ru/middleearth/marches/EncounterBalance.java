package ru.middleearth.marches;

/** Slot order matches Bell.LEGENDS. Damage is before player armour on Normal. */
record EncounterBalance(int health,float incoming,int bonus,int silver,int experience) {
    private static final EncounterBalance[] TABLE={
        new EncounterBalance(720,1,2,125,165),
        new EncounterBalance(780,1,2,140,185),
        new EncounterBalance(840,1,3,155,205),
        new EncounterBalance(2880,.58f,14,680,900),
        new EncounterBalance(1200,.90f,5,245,330),
        new EncounterBalance(1060,.95f,4,210,280),
        new EncounterBalance(980,1,4,190,250),
        new EncounterBalance(860,1,3,165,215),
        new EncounterBalance(1280,.90f,5,265,360),
        new EncounterBalance(3440,.56f,15,840,1100)
    };
    static EncounterBalance of(int slot){return TABLE[slot];}
    boolean late(){return this==TABLE[3]||this==TABLE[9];}
    int damage(int base,int phase){return base+bonus+(phase-1)*(late()?2:1);}
    int pursuit(int phase){return (late()?11:13)-phase*2;}
    int windup(){return late()?5:6;}
}
