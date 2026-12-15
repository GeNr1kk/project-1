package ru.middleearth.marches;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Stable save keys select the same engraving in both resolutions regardless of menu order. */
final class SkillIcons {
    static final int COLS=20, ROWS=18;
    private final int[] tiles;

    SkillIcons(List<String> keys){this(keys,false);}
    private SkillIcons(List<String> keys,boolean magic){
        if(keys.size()!=COLS*ROWS||keys.size()!=Paths.NODES.size())
            throw new IllegalArgumentException("Wrong skill atlas size: "+keys.size());
        Map<String,Integer> index=new HashMap<>();
        for(int i=0;i<keys.size();i++)
            if(index.put(keys.get(i),i)!=null)throw new IllegalArgumentException("Duplicate icon "+keys.get(i));
        tiles=new int[Paths.NODES.size()];
        for(int n=0;n<tiles.length;n++){
            String id=magic?Lore.id(n):Paths.NODES.get(n).id();
            Integer tile=index.remove(id);
            if(tile==null)throw new IllegalArgumentException("Missing engraving for "+id);
            tiles[n]=tile;
        }
    }
    static SkillIcons load(){return load(false);}
    static SkillIcons load(boolean magic){
        String path=magic?"/marches/magic-icons.txt":"/marches/skill-icons.txt";
        var data=SkillIcons.class.getResourceAsStream(path);
        if(data==null)throw new IllegalStateException("Missing "+path);
        try(var reader=new BufferedReader(new InputStreamReader(data,StandardCharsets.UTF_8))){
            return new SkillIcons(reader.lines().toList(),magic);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    int tile(int node){return tiles[node];}
}
