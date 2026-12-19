package ru.middleearth.marches;

import static ru.middleearth.marches.Realm.*;
import static ru.middleearth.marches.Realm.Good.*;

/** The original job remains the hiring and save key. Local trades specialise it. */
enum Profession {
    GROWER("Плантатор","Трубочное поле",6,16,null,0,LEAF,10),
    BREWER("Пивовар","Пивоварня",8,17,GRAIN,10,ALE,10),
    FARMER("Земледелец","Зерновой двор",6,15,null,0,GRAIN,3),
    MINER("Рудокоп","Рудный двор",6,15,null,0,ORE,3),
    MASON("Каменотёс","Каменная мастерская",7,16,null,0,STONE,3),
    BUILDER("Строитель","Строительный двор",7,17,null,0,WOOD,3),
    MILLER("Мельник","Помол зерна",7,17,GRAIN,3,FLOUR,3),
    COOK("Повар","Кухня",8,18,FLOUR,2,BREAD,3),
    SMITH("Кузнец","Кузнечный двор",8,18,ORE,2,TOOLS,2),
    INNKEEPER("Трактирщик","Трактир",12,22,FLOUR,1,BREAD,2),
    CARPENTER("Столяр","Столярный верстак",7,16,WOOD,3,TOOLS,1),
    SADDLER("Шорник","Кожевенная мастерская",9,17,LEATHER,2,TOOLS,1),
    TOOLMAKER("Инструментальщик","Наковальня мастера",7,15,ORE,3,TOOLS,3),
    MILLHAND("Мастер помола","Мучная лавка",5,13,GRAIN,4,FLOUR,4),
    OVENKEEPER("Пекарь квартала","Домашняя печь",6,14,FLOUR,3,BREAD,5),
    BAKER("Пекарь","Городская пекарня",0,24,GRAIN,3,BREAD,1);

    final String title,station;
    final int start,end,used,made;
    final Good input,output;
    Profession(String title,String station,int start,int end,Good input,int used,Good output,int made){
        this.title=title;this.station=station;this.start=start;this.end=end;
        this.input=input;this.used=used;this.output=output;this.made=made;
    }
    String baseJob(){
        return switch(this){
            case CARPENTER -> "builder";
            case TOOLMAKER,SADDLER -> "smith";
            case MILLHAND,OVENKEEPER -> "cook";
            default -> throw new IllegalStateException(name());
        };
    }
    String fixture(){
        return switch(this){
            case CARPENTER,MILLHAND -> "crafting_table";
            case TOOLMAKER -> "anvil";
            case SADDLER -> "cauldron";
            case OVENKEEPER -> "furnace";
            default -> throw new IllegalStateException(name());
        };
    }
    static Profession of(Town t,Resident v){
        if(v.craft!=null&&v.job.equals(v.craft.baseJob()))return v.craft;
        boolean dwarves="dwarves".equals(t.culture);
        return switch(v.job){
            case "grower" -> GROWER;
            case "brewer" -> BREWER;
            case "farmer" -> dwarves&&!t.grows()?MINER:FARMER;
            case "builder" -> t.fixedCity||dwarves?MASON:BUILDER;
            case "smith" -> SMITH;
            case "cook" -> COOK;
            case "innkeeper" -> INNKEEPER;
            case "miller" -> MinasBakery.CITY.equals(t.id)?BAKER:dwarves?COOK:MILLER;
            default -> null;
        };
    }
    boolean shift(int hour){int h=Math.floorMod(hour,24);return h>=start&&h<end;}
    String time(){return this==BAKER?"По графику пекарни":start+":00–"+end+":00";}
    String recipe(){return (input==null?"":input.label+" ×"+used+" → ")+output.label+" ×"+made;}
    String status(Town t,Resident v,int hour){
        if(!v.employer.isEmpty())return "Нанят владельцем участка";
        if(v.activity!=null)return v.activity;
        if(v.parcel!=null)return "К сдаче · "+v.parcel.good().label+" ×"+v.parcel.amount();
        if(this==BAKER)return "Городская пекарня";
        if(!shift(hour))return "Вне смены";
        if(this==MILLER&&t.grows()&&!t.millOperating)return "Ждёт постройки мельницы";
        if(v.workplace==null)return "Ищет рабочее место";
        if(v.lastOrderDay==hour/24)return "Заказ на сегодня выполнен";
        if(input!=null&&t.get(input)<used)return "Не хватает сырья · "+input.label;
        if(t.get(output)+made>limit(t))return "Склад заполнен";
        return v.atWorkHour==hour?"На рабочем месте":"В пути или вне поля зрения";
    }
    private int limit(Town t){
        return switch(output){
            case TOOLS -> 80;
            case GRAIN,ORE -> t.granaryOperating?240:180;
            default -> 100;
        };
    }
    // One supplementary order per resident and economic day. The Minas oven owns its own batches.
    boolean order(Town t,Resident v,int hour){
        if(v.parcel!=null||this==BAKER||this==GROWER||this==BREWER||t.external||!v.employer.isEmpty()||!shift(hour)||v.workplace==null
                ||v.atWorkHour!=hour||v.lastOrderDay>=hour/24||of(t,v)!=this
                ||(this==MILLER&&t.grows()&&!t.millOperating)
                ||(input!=null&&t.get(input)<used)||t.get(output)+made>limit(t))return false;
        if(input!=null)t.add(input,-used);
        v.parcel=new Parcel(output,made);v.lastOrderDay=hour/24;
        return true;
    }
}
