package ru.middleearth.marches;

/** Slot order matches Bell.LEGENDS. Damage is before player armour on Normal. */
record EncounterBalance(int health,float incoming,int bonus,int silver,int experience) {
    private static final EncounterBalance[] TABLE={
        new EncounterBalance(720,1,2,105,140),
        new EncounterBalance(780,1,2,115,155),
        new EncounterBalance(840,1,3,125,170),
        new EncounterBalance(2880,.58f,14,520,700),
        new EncounterBalance(1200,.90f,5,205,275),
        new EncounterBalance(1060,.95f,4,175,235),
        new EncounterBalance(980,1,4,155,210),
        new EncounterBalance(860,1,3,135,180),
        new EncounterBalance(1280,.90f,5,220,300),
        new EncounterBalance(3440,.56f,15,650,850)
    };
    static EncounterBalance of(int slot){return TABLE[slot];}
    boolean late(){return this==TABLE[3]||this==TABLE[9];}
    int damage(int base,int phase){return base+bonus+(phase-1)*(late()?2:1);}
    int pursuit(int phase){return (late()?11:13)-phase*2;}
    int windup(){return late()?5:6;}
}
