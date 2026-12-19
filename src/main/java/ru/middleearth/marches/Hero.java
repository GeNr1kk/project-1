package ru.middleearth.marches;


/** All values in this class are saved in the existing per-world character ledger. */
final class Hero {
    enum Stat {
        STRENGTH("Strength","Сила","Каждые 2 очка сверх 10 добавляют 0,5 ед. урона в ближнем бою."),
        DEXTERITY("Dexterity","Ловкость","Бонус к вскрытию тайников. Каждый +1 даёт ещё 2% к скорости движения."),
        CONSTITUTION("Constitution","Телосложение","Каждые 2 очка сверх 10 дают одно дополнительное сердце."),
        INTELLIGENCE("Intelligence","Интеллект","Бонус к броскам заклинаний школ Eldar и Khazad."),
        WISDOM("Wisdom","Мудрость","Бонус к поиску слухов, исцелению и чарам школы Yavanna."),
        CHARISMA("Charisma","Харизма","Бонус к торгу на рынке. Складывается с опытом торговли."),
        WILLPOWER("Willpower","Воля","Бонус к чарам Manwë и Angmar. Каждый +1 даёт 4% стойкости к отбрасыванию.");
        final String title,ru,description;
        Stat(String title,String ru,String description){this.title=title;this.ru=ru;this.description=description;}
    }
    static final int CAP=50,MAX=20;
    Paths paths=new Paths();
    Careers.Record career=new Careers.Record();
    int level=1,xp,points=6,skills=4;
    long nextTrade;
    int[] spent=new int[Stat.values().length];
    static int need(int level){
        // Ease the middle stretch, then restore the original cost at level 40.
        int relief=Math.max(0,Math.min(level-5,40-level));
        return 80+20*level-5*relief;
    }
    int gain(int amount){
        if(amount<=0||level>=CAP)return 0;
        int before=level;
        long total=(long)xp+amount;
        while(level<CAP&&total>=need(level)){
            total-=need(level);level++;points++;skills+=4;
        }
        xp=level==CAP?0:(int)total;
        return level-before;
    }
    static int race(String race,Stat stat){
        return switch(race){
            case "Человек" -> stat==Stat.CHARISMA?2:stat==Stat.WILLPOWER?1:0;
            case "Хоббит" -> stat==Stat.DEXTERITY?2:stat==Stat.CHARISMA?1:0;
            case "Эльф" -> stat==Stat.WISDOM?2:stat==Stat.INTELLIGENCE?1:0;
            case "Гном" -> stat==Stat.CONSTITUTION?2:stat==Stat.STRENGTH?1:0;
            case "Орк" -> stat==Stat.STRENGTH?2:stat==Stat.CONSTITUTION?1:0;
            default -> 0;
        };
    }
    int score(String race,Stat stat){return Math.min(MAX,10+race(race,stat)+spent[stat.ordinal()]);}
    int mod(String race,Stat stat){return (score(race,stat)-10)/2;}
    static Stat school(int school){
        return switch(school){case 0,2 -> Stat.INTELLIGENCE;case 1,3 -> Stat.WISDOM;default -> Stat.WILLPOWER;};
    }
    int magic(String race,int school){return 2+mod(race,school(school))+(career.trained(Mastery.Perk.WILL)?1:0)+(career.has(Careers.Trait.WILL)?1:0);}
    boolean allocate(String race,int[] plan){
        if(plan.length!=spent.length)return false;
        int cost=0;
        for(Stat s:Stat.values()){
            int add=plan[s.ordinal()];
            if(add<0||add>MAX-score(race,s))return false;
            cost+=add;
        }
        if(cost==0||cost>points)return false;
        for(int i=0;i<spent.length;i++)spent[i]+=plan[i];
        points-=cost;return true;
    }
    boolean learn(int cost,boolean creative){
        if(cost<=0||(!creative&&cost>skills))return false;
        if(!creative)skills-=cost;
        return true;
    }
}
