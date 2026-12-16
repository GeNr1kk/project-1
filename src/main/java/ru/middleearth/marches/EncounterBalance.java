package ru.middleearth.marches;

/** Slot order matches Bell.LEGENDS. Damage is before player armour on Normal. */
record EncounterBalance(int health,float incoming,int bonus,int silver,int experience) {
    private static final EncounterBalance[] TABLE={
        new EncounterBalance(180,1,2,105,140),
        new EncounterBalance(195,1,2,115,155),
        new EncounterBalance(210,1,3,125,170),
        new EncounterBalance(720,.72f,10,520,700),
        new EncounterBalance(300,.90f,5,205,275),
        new EncounterBalance(265,.95f,4,175,235),
        new EncounterBalance(245,1,4,155,210),
        new EncounterBalance(215,1,3,135,180),
        new EncounterBalance(320,.90f,5,220,300),
        new EncounterBalance(860,.70f,11,650,850)
    };
    static EncounterBalance of(int slot){return TABLE[slot];}
    boolean late(){return health>=700;}
    int damage(int base,int phase){return base+bonus+(phase-1)*(late()?2:1);}
    int pursuit(int phase){return (late()?11:13)-phase*2;}
    int windup(){return late()?5:6;}
}
