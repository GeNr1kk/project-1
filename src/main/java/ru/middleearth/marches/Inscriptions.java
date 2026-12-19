package ru.middleearth.marches;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Stable external keys bind each saved bit to art and to a condition/action pair. */
final class Inscriptions {
    record Rune(int tile,int trigger,int action,String name,String when,String result) {}
    static final int COUNT=960;
    private static final Map<String,Rune[]> pages=new HashMap<>();
    static {
        var stream=Inscriptions.class.getResourceAsStream("/marches/inscriptions.tsv");
        if(stream==null)throw new IllegalStateException("Missing inscriptions");
        var tiles=new BitSet(COUNT);
        var effects=new BitSet(1024);
        var names=new HashSet<String>();
        try(var reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
            for(String row;(row=reader.readLine())!=null;){
                var v=row.split("\\t");
                int n=Integer.parseInt(v[1]),tile=Integer.parseInt(v[2]);
                int t=Integer.parseInt(v[3]),action=Integer.parseInt(v[4]);
                var list=pages.computeIfAbsent(v[0],k->new Rune[Mastery.SIZE]);
                if(tile<0||tile>=COUNT||t<0||t>=32||action<0||action>=32||list[n]!=null
                    ||tiles.get(tile)||effects.get(t*32+action)||!names.add(v[5])
                    ||!Mastery.of(v[0]).get(n).name().equals(v[8]))throw new IllegalStateException(row);
                tiles.set(tile);effects.set(t*32+action);
                list[n]=new Rune(tile,t,action,v[5],v[6],v[7]);
            }
        }catch(IOException e){throw new UncheckedIOException(e);}
        if(tiles.cardinality()!=COUNT||pages.size()!=Careers.specs.size())throw new IllegalStateException("Incomplete inscriptions");
    }
    static Rune at(String key,int n){return pages.get(key)[n];}
    static int pick(Careers.Record a,int events,long tick){
        int mask=a.mask();
        if(mask==0||events==0||tick<a.nextRune)return -1;
        var list=pages.get(a.chosen);
        for(int offset=0;offset<Mastery.SIZE;offset++){
            int n=(offset+a.cursor)%Mastery.SIZE;
            if((mask&(1<<n))==0||tick<a.runeReady[n]||(events&(1<<list[n].trigger))==0)continue;
            a.nextRune=tick+40;
            a.runeReady[n]=tick+240;
            a.cursor=(n+1)%Mastery.SIZE;
            return n;
        }
        return -1;
    }
    static int bit(int n){return 1<<n;}
    static int strike(boolean direct,boolean night,float ratio,double distance,boolean sprint,boolean sneak,boolean grounded,int charge,int energy){
        return bit(direct?0:1)|bit(night?2:3)|bit(ratio>=.5f?5:4)|(distance<=9?bit(6):distance>=16?bit(7):0)
            |(sprint?bit(8):0)|(sneak?bit(9):0)|(grounded?bit(10):0)|bit(charge<50?11:12)
            |bit(energy>=50?13:14)|(ratio<=0?bit(15):0);
    }
    static int wound(boolean armored,boolean night,boolean low,boolean close){
        return bit(16)|bit(armored?17:18)|bit(night?19:20)|bit(low?21:22)|(close?bit(23):0);
    }
    static int cast(boolean ult,boolean team,boolean enemies,boolean sneak,boolean hurt){
        return bit(ult?25:24)|bit(team?27:26)|(enemies?bit(28):0)|(sneak?bit(29):0)|(hurt?bit(30):0);
    }
}
