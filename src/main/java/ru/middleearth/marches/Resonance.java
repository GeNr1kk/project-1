package ru.middleearth.marches;

import java.util.*;
import static java.lang.Math.*;

/** Coordinates are in the arena plane. A cast snapshots its target before the first warning. */
final class Resonance {
    enum After { PUSH, DRAW, CHILL, BLIND, DRAIN, BURN, FRAIL, SINK, VENOM, STAGGER }
    record Art(String name,After after,int strength){}
    static final List<Art> ARTS=List.of(
        new Art("Первый набат",After.PUSH,4),new Art("Раскол свода",After.STAGGER,5),new Art("Полночный круг",After.DRAW,6),
        new Art("Марш знамён",After.CHILL,4),new Art("Слепая присяга",After.BLIND,3),new Art("Пустой венец",After.DRAIN,5),
        new Art("Лилейные омуты",After.DRAW,3),new Art("Лунная зыбь",After.CHILL,4),new Art("Венок утопших",After.SINK,5),
        new Art("Обвал пролёта",After.PUSH,5),new Art("Зубья решётки",After.STAGGER,4),new Art("Сломанная арка",After.FRAIL,6),
        new Art("Четыре наковальни",After.BURN,4),new Art("Веер искр",After.PUSH,4),new Art("Белый жар",After.BURN,6),
        new Art("Золотой след",After.VENOM,3),new Art("Хрустальный гребень",After.CHILL,4),new Art("Дрожь жилы",After.STAGGER,5),
        new Art("Галоп",After.PUSH,5),new Art("Двойная подкова",After.DRAIN,4),new Art("Курганный вихрь",After.BLIND,4),
        new Art("Взмах крыльев",After.CHILL,3),new Art("Шёлковый узел",After.SINK,4),new Art("Пыльца луны",After.VENOM,4),
        new Art("Крабьи клещи",After.STAGGER,5),new Art("Обратный прилив",After.DRAW,4),new Art("Гребни прибоя",After.PUSH,5),
        new Art("Сплетение корней",After.SINK,4),new Art("Чёрный дым",After.BLIND,3),new Art("Разлом печи",After.BURN,6));
    static final List<UUID> MARKS=java.util.stream.IntStream.range(0,10)
        .mapToObj(i->UUID.nameUUIDFromBytes(("marches:echo:"+i).getBytes(java.nio.charset.StandardCharsets.UTF_8))).toList();
    record Cast(int id,double cx,double cz,double tx,double tz,double angle){
        static Cast aim(int id,double cx,double cz,double x,double z){
            return new Cast(id,cx,cz,x,z,atan2(x-cx,z-cz));
        }
        Art art(){return ARTS.get(id);}
        boolean hit(double px,double pz){
            double x=px-cx,z=pz-cz,r=hypot(x,z),a=atan2(x,z)-angle;
            double side=x*cos(angle)-z*sin(angle),front=x*sin(angle)+z*cos(angle);
            double dx=px-tx,dz=pz-tz,d=hypot(dx,dz);
            return switch(id){
                case 0->r<=5;
                case 1->abs(side)<1.55||abs(front)<1.55;
                case 2->r>=4&&r<=10;
                case 3->abs(side)<1.2||abs(abs(side)-6)<1.2;
                case 4->front>0&&abs(side)<front*.72+1;
                case 5->abs(d-4)<1.6;
                case 6->min(d,min(hypot(x-5,z),hypot(x+5,z)))<3;
                case 7->abs(z-3*sin(x*.55))<2;
                case 8->abs(r-6-2*cos(5*a))<1.5;
                case 9->abs(dx)<3.2&&abs(dz)<6;
                case 10->abs(sin((x+z)*PI/6))<.49;
                case 11->abs(hypot(side,front-5)-6)<2&&front>0;
                case 12->hypot(abs(x)-4,abs(z)-4)<3;
                case 13->front>0&&abs(sin(5*a))*r<1.1;
                case 14->r<3||abs(r-8)<1.4;
                case 15->abs(side-2*sin(front*.8))<1.8;
                case 16->abs(abs(dx)-abs(dz))<1.8;
                case 17->d<2.5||abs(d-6)<1.2;
                case 18->abs(side)<2.2&&front>=-1;
                case 19->abs(hypot(abs(x)-4,z)-3.3)<1.3&&z<2;
                case 20->abs(sin(2*a+r*.55))<.5;
                case 21->abs(front)<abs(side)*.65&&r<11;
                case 22->min(abs(dx),abs(dz))<1.5&&d<8;
                case 23->hypot(abs(side)-4,abs(front)-3)<2.8||r<2;
                case 24->abs(abs(side)-abs(6-front)*.65)<1.4&&front>0;
                case 25->r>7&&r<14;
                case 26->abs(cos((front+sin(side*.6))*PI/5))<.55;
                case 27->abs(sin(x*.56)*cos(z*.52))<.22;
                case 28->d<4.5;
                case 29->abs(sin(3*a))*r<1.3||r<3;
                default->false;
            };
        }
    }
}
