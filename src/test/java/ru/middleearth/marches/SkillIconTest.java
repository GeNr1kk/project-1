package ru.middleearth.marches;

import java.io.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Compare visible silhouettes, ignoring the frame, color tint and fine engraving lines. */
final class SkillIconTest {
    static void run(){
        try{
            for(boolean magic:new boolean[]{false,true})checkAtlas(magic);
        }catch(IOException e){throw new UncheckedIOException(e);}
        System.out.println("PASS unique skill and magic engravings at both resolutions");
    }
    private static void checkAtlas(boolean magic)throws IOException{
        var icons=SkillIcons.load(magic);
        String base=magic?"magic":"skills";
        for(String file:List.of(base,base+"_small")){
            String path="/assets/marches/textures/gui/destiny/"+file+".png";
            try(var in=SkillIconTest.class.getResourceAsStream(path)){
                var image=ImageIO.read(Objects.requireNonNull(in,path));
                int size=file.equals(base)?100:20;
                EconomyTest.check(image.getWidth()==SkillIcons.COLS*size&&image.getHeight()==SkillIcons.ROWS*size,path);
                var masks=new ArrayList<BitSet>();
                int min=400,left=-1,right=-1;
                for(int i=0;i<Paths.NODES.size();i++){
                    int tile=icons.tile(i);
                    int x=tile%SkillIcons.COLS*size,y=tile/SkillIcons.COLS*size;
                    BitSet mask=new BitSet(400);
                    int step=size/20;
                    for(int u=0;u<20;u++)for(int v=0;v<20;v++){
                        if(Math.hypot(u-9.5,v-9.5)>9.5)continue;
                        int sum=0;
                        for(int a=0;a<step;a++)for(int b=0;b<step;b++)
                            sum+=image.getRGB(x+u*step+a,y+v*step+b)>>8&255;
                        if(sum>90*step*step)mask.set(u*20+v);
                    }
                    EconomyTest.check(mask.cardinality()>14&&mask.cardinality()<251,"blank tile "+i);
                    for(int j=0;j<i;j++){
                        BitSet delta=(BitSet)mask.clone();
                        delta.xor(masks.get(j));
                        if(delta.cardinality()<min){min=delta.cardinality();left=j;right=i;}
                    }
                    masks.add(mask);
                }
                System.out.println(file+" closest "+left+" / "+right+" changed cells "+min);
                EconomyTest.check(min>=24,"indistinct "+file+" "+left+"/"+right);
            }
        }
    }
}
