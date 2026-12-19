package ru.middleearth.marches;

import java.util.*;

final class Careers {
    enum Trait {
        POWER("+1 к урону вблизи"), SPEED("+10% к скорости атак"), STEP("+6% к скорости шага"),
        GRIT("+4 к здоровью"), ARMOR("+2 к броне"), WILL("+1 к магии и +10% к стойкости");
        final String text;
        Trait(String text){this.text=text;}
    }
    enum Gift {
        STRIKE("Следующий удар сильнее на 35%"), VIGOR("Вернуть 15 выносливости"),
        WIND("Ускорение II на 5 с"), BURN("Поджечь ближних врагов на 4 с"),
        WARD("Поглощение на 8 с"), HEAL("Лечение отряда на 2 HP"),
        MARK("Подсветить врагов в радиусе 20"), ROOT("Замедлить ближних врагов на 4 с");
        final String text;
        Gift(String text){this.text=text;}
    }
    record Role(String key,String name,String resource,String skill,String ultimate,String detail){
        String extra(){
            return switch(key){
                case "blade"->"Сила II на 8 с";
                case "guard"->"Отряду +8 поглощения";
                case "knight"->"Сопротивление на 10 с";
                case "chief"->"Отряду +35 выносливости";
                case "hunter"->"Метка замедляет добычу";
                case "bow"->"Залп пробивает широкий сектор";
                case "shade"->"Скорость III на 8 с";
                case "knife"->"Порог казни до 70%";
                case "scout"->"Плавное падение на 15 с";
                case "rune"->"Защита от огня на 20 с";
                case "flame"->"Огненная защита на 12 с";
                case "frost"->"Сковывает на 5 с";
                case "sage"->"Снимает слепоту и слабость";
                case "healer"->"Регенерация II на 8 с";
                case "song"->"Отряд получает Силу";
                case "wild"->"Шипы ослабляют врагов";
                case "smith"->"Защита от огня на 30 с";
                case "monk"->"Восстанавливает 60 сил";
                default->throw new IllegalStateException(key);
            };
        }
    }
    record Spec(String key,Role role,String name,Trait trait,Gift gift){}
    static final List<Role> roles=new ArrayList<>();
    static final List<Spec> specs=new ArrayList<>();
    private static final Map<String,Spec> index=new LinkedHashMap<>();
    private static Role role(String key,String name,String resource,String skill,String ultimate,String detail){
        var r=new Role(key,name,resource,skill,ultimate,detail);
        roles.add(r);return r;
    }
    private static void add(Role role,String key,String name,Trait trait,Gift gift){
        var s=new Spec(role.key+"."+key,role,name,trait,gift);
        if(index.putIfAbsent(s.key,s)!=null)throw new IllegalStateException(s.key);
        specs.add(s);
    }
    static {
        Role r;
        r=role("blade","Воин","Ярость","Круг стали","Буря клинков","Бьёт по кругу и отбрасывает врагов");
        add(r,"1","Мечник",Trait.POWER,Gift.STRIKE);
        add(r,"2","Берсерк",Trait.SPEED,Gift.VIGOR);
        add(r,"3","Бретёр",Trait.STEP,Gift.WIND);
        add(r,"4","Рубака",Trait.WILL,Gift.BURN);
        r=role("guard","Страж","Долг","Стена щитов","Несокрушимость","Защищает союзников и оттесняет врагов");
        add(r,"1","Привратник",Trait.ARMOR,Gift.BURN);
        add(r,"2","Бастион",Trait.GRIT,Gift.WARD);
        add(r,"3","Щитоносец",Trait.WILL,Gift.VIGOR);
        add(r,"4","Крепостник",Trait.POWER,Gift.WIND);
        r=role("knight","Рыцарь","Честь","Прорыв","Клятва стали","Конус удара и поглощение урона");
        add(r,"1","Копейщик",Trait.POWER,Gift.STRIKE);
        add(r,"2","Паладин",Trait.GRIT,Gift.HEAL);
        add(r,"3","Латник",Trait.ARMOR,Gift.WARD);
        add(r,"4","Рыцарь рассвета",Trait.SPEED,Gift.STRIKE);
        r=role("chief","Воевода","Слава","Боевой клич","Знамёна Запада","Усиливает удары и шаг союзников");
        add(r,"1","Знаменосец",Trait.WILL,Gift.HEAL);
        add(r,"2","Маршал",Trait.SPEED,Gift.WARD);
        add(r,"3","Сотник",Trait.ARMOR,Gift.VIGOR);
        r=role("hunter","Следопыт","Чутьё","След добычи","Великая охота","Помечает и ранит дальнюю цель");
        add(r,"1","Дозорный",Trait.STEP,Gift.MARK);
        add(r,"2","Ловчий",Trait.SPEED,Gift.ROOT);
        add(r,"3","Зверобой",Trait.POWER,Gift.BURN);
        add(r,"4","Егерь",Trait.GRIT,Gift.VIGOR);
        r=role("bow","Стрелок","Прицел","Сквозной залп","Ливень стрел","Бьёт по целям в узком секторе");
        add(r,"1","Снайпер",Trait.POWER,Gift.MARK);
        add(r,"2","Лучник",Trait.SPEED,Gift.BURN);
        add(r,"3","Арбалетчик",Trait.ARMOR,Gift.ROOT);
        add(r,"4","Застрельщик",Trait.STEP,Gift.VIGOR);
        r=role("shade","Плут","Хитрость","Дымовая завеса","Танец теней","Слепит врагов и скрывает героя");
        add(r,"1","Карманник",Trait.STEP,Gift.WIND);
        add(r,"2","Взломщик",Trait.WILL,Gift.VIGOR);
        add(r,"3","Лазутчик",Trait.SPEED,Gift.MARK);
        add(r,"4","Налётчик",Trait.POWER,Gift.STRIKE);
        r=role("knife","Убийца","Азарт","Клинок ночи","Последний вздох","Сильнее бьёт раненую цель вблизи");
        add(r,"1","Отравитель",Trait.SPEED,Gift.BURN);
        add(r,"2","Тень",Trait.STEP,Gift.ROOT);
        add(r,"3","Палач",Trait.POWER,Gift.STRIKE);
        r=role("scout","Разведчик","Темп","Тихая тропа","Ветер перевала","Ускоряет отряд и открывает засады");
        add(r,"1","Проводник",Trait.STEP,Gift.HEAL);
        add(r,"2","Соглядатай",Trait.WILL,Gift.MARK);
        add(r,"3","Гонец",Trait.GRIT,Gift.WIND);
        r=role("rune","Рунник","Знаки","Каменная печать","Глас глубин","Замедляет врагов и укрепляет отряд");
        add(r,"1","Резчик рун",Trait.ARMOR,Gift.ROOT);
        add(r,"2","Камнестраж",Trait.GRIT,Gift.WARD);
        add(r,"3","Знаток недр",Trait.WILL,Gift.VIGOR);
        add(r,"4","Мастер печатей",Trait.SPEED,Gift.MARK);
        r=role("flame","Чародей","Пламя","Огненный круг","Сердце горы","Обжигает и поджигает врагов вокруг");
        add(r,"1","Пиромант",Trait.POWER,Gift.BURN);
        add(r,"2","Заклинатель",Trait.SPEED,Gift.STRIKE);
        add(r,"3","Углегас",Trait.ARMOR,Gift.HEAL);
        add(r,"4","Хранитель искр",Trait.GRIT,Gift.VIGOR);
        r=role("frost","Мистик","Иней","Ледяная волна","Зимняя корона","Замораживает шаг врагов перед героем");
        add(r,"1","Чародей льда",Trait.SPEED,Gift.ROOT);
        add(r,"2","Белый странник",Trait.STEP,Gift.WARD);
        add(r,"3","Северный ветер",Trait.WILL,Gift.WIND);
        r=role("sage","Мудрец","Знание","Слово силы","Свет звёзд","Ослабляет врагов и снимает яд");
        add(r,"1","Звездочёт",Trait.GRIT,Gift.MARK);
        add(r,"2","Летописец",Trait.WILL,Gift.HEAL);
        add(r,"3","Хранитель знаний",Trait.ARMOR,Gift.VIGOR);
        r=role("healer","Целитель","Милость","Живая вода","Возвращение сил","Лечит отряд и снимает иссушение");
        add(r,"1","Травник",Trait.STEP,Gift.HEAL);
        add(r,"2","Лекарь",Trait.GRIT,Gift.HEAL);
        add(r,"3","Целитель света",Trait.ARMOR,Gift.WARD);
        add(r,"4","Полевой хирург",Trait.WILL,Gift.VIGOR);
        r=role("song","Менестрель","Гармония","Песнь пути","Гимн надежды","Возвращает выносливость и здоровье");
        add(r,"1","Бард",Trait.GRIT,Gift.VIGOR);
        add(r,"2","Сказитель",Trait.WILL,Gift.WARD);
        add(r,"3","Боевой певец",Trait.SPEED,Gift.STRIKE);
        r=role("wild","Друид","Рост","Терновник","Пробуждение рощи","Опутывает врагов и лечит отряд");
        add(r,"1","Хранитель рощ",Trait.GRIT,Gift.ROOT);
        add(r,"2","Зверовед",Trait.STEP,Gift.MARK);
        add(r,"3","Ведун",Trait.SPEED,Gift.HEAL);
        r=role("smith","Кузнец","Жар","Удар наковальни","Раскалённый горн","Сотрясает землю и ускоряет добычу");
        add(r,"1","Оружейник",Trait.POWER,Gift.STRIKE);
        add(r,"2","Бронник",Trait.ARMOR,Gift.WARD);
        add(r,"3","Кузнец рун",Trait.WILL,Gift.BURN);
        r=role("monk","Подвижник","Дух","Ладонь ветра","Покой бури","Отбрасывает врагов, ускоряет героя");
        add(r,"1","Странник",Trait.STEP,Gift.WIND);
        add(r,"2","Мастер кулака",Trait.SPEED,Gift.VIGOR);
        add(r,"3","Аскет",Trait.GRIT,Gift.HEAL);
        add(r,"4","Хранитель равновесия",Trait.ARMOR,Gift.MARK);
    }
    // Three paths in each foundation, from the left mastery to the right mastery.
    static final String[][] roots={
        {"blade","knight","monk"},{"guard","chief","healer"},{"hunter","bow","wild"},
        {"smith","rune","flame"},{"shade","knife","scout"},{"song","sage","frost"}
    };
    static int school(Role r){
        for(int i=0;i<roots.length;i++)for(String id:roots[i])if(id.equals(r.key))return i;
        throw new IllegalArgumentException(r.key);
    }
    static int affinity(Paths paths,Role r){
        int root=school(r)*9,n=0;
        for(int i=root;i<root+9;i++)if(paths.known(i))n++;
        return n/3;
    }
    static Spec find(String key){return index.get(key);}
    // Resource from a successful action. Mastery improves a secondary action too.
    static int income(Spec spec,int action,int xp,int affinity,boolean flow){
        boolean favoured=switch(spec.role().key()){
            case "guard","knight" -> action==7;
            case "rune" -> action==7||action==14;
            case "hunter","bow","scout" -> action==13;
            case "shade","knife" -> action==10||action==13;
            case "blade","smith","monk" -> action==10;
            case "flame","frost","sage" -> action==14;
            case "chief","healer","song" -> action==12||action==14;
            case "wild" -> action==10||action==14;
            default -> false;
        };
        int base=favoured?16:Math.min(13,action+1)+(rank(xp)-1);
        return Math.min(20,base+affinity+(flow?1:0));
    }
    static int rank(int xp){return xp>=160?4:xp>=80?3:xp>=30?2:1;}
    static class Record {
        String chosen="";
        Map<String,Integer> practice=new HashMap<>();
        Map<String,Integer> talents=new HashMap<>();
        int mask(){return talents.getOrDefault(chosen,0);}
        boolean trained(Mastery.Perk perk){
            if(mask()==0||current()==null)return false;
            int n=Mastery.of(chosen).indexOf(perk);
            return n>=0&&(mask()&(1<<n))!=0;
        }
        int cursor;
        long nextRune;
        long[] runeReady=new long[15];
        int charge;
        long ready,ultimate,change,combat,empowered,nextGain;
        Spec current(){return find(chosen);}
        boolean has(Trait t){return current()!=null&&current().trait==t;}
        int xp(){return practice.getOrDefault(chosen,0);}
        boolean choose(String key,long now){
            if(find(key)==null||key.equals(chosen)||now<change||now<combat||now<ready||now<empowered)return false;
            chosen=key;charge=0;empowered=0;change=now+200;
            return true;
        }
        void gain(int n){
            if(current()==null||n<=0)return;
            charge=Math.min(100,charge+n);
            practice.put(chosen,Math.min(160,xp()+1));
        }
    }
}
