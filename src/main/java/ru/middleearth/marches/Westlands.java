package ru.middleearth.marches;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.*;
import static net.minecraft.world.level.block.Blocks.*;
import static ru.middleearth.marches.GondorFeature.Column;

final class Westlands {
    static final int LIMIT=20000;
    static boolean inside(int x,int z){return x>=-LIMIT&&x<LIMIT&&z>=-LIMIT&&z<LIMIT;}
    static boolean edge(int x,int z){return x>=-LIMIT-1&&x<=LIMIT&&z>=-LIMIT-1&&z<=LIMIT&&!inside(x,z);}
    static String zone(int x,int z){
        if(ArdaRelief.ice(x,z))return "forochel";
        if(!ArdaRelief.inside(x,z))return "belegaer";
        double u=x+70*Math.sin(z*.007),v=z+110*Math.sin(x*.005);
        if(u>800&&u<7300&&v> -2150&&v<2200)return "mordor";
        if(ArdaRelief.desert(x,z))return "harad";
        if(u>3950&&v< -2600)return "rhun";
        if(u> -2450&&u<450&&v> -12500&&v< -5900)return "mirkwood";
        if(u> -4220&&u< -3100&&v> -7550&&v< -5680)return "lorien";
        if(u> -12000&&u< -10200&&v> -10000&&v< -7800)return "shire";
        if(u> -4600&&u< -3370&&v> -4920&&v< -3500)return "fangorn";
        if(u> -4800&&u< -700&&v> -3550&&v< -1500)return "rohan";
        if(u> -6330&&u< -4430&&v> -13600&&v< -3900)return "misty";
        if(u> -4200&&u< -1000&&v> -13100&&v< -4100)return "anduin";
        return "gondor";
    }
    static void biomes(WorldGenLevel world,int x,int z){
        var reg=world.registryAccess().registryOrThrow(Registries.BIOME);
        var chunk=world.getChunk(x>>4,z>>4);
        var site=reg.getHolder(ResourceLocation.parse("marches:"+zone(x+8,z+8))).orElseThrow();
        chunk.fillBiomesFromNoise((a,b,c,s)->site,world.getLevel().getChunkSource().randomState().sampler());
    }
    static void underground(Column c,GondorPlan p,int h){
        int x=c.x(),z=c.z();
        double vx=x+14*Math.sin(z*.017+p.noise(12,4,30));
        double vz=z+18*Math.cos(x*.015+p.noise(41,7,30));
        double bend=5*Math.sin(vz*.056)+3*Math.cos(vx*.092);
        double tunnel=6*Math.sin(vx*.054)+3*Math.sin(vz*.078);
        double chamber=Math.cos(vx*.088)+Math.sin(vz*.069);
        // A sloping adit through the hillside rather than a vertical opening.
        int ramp=adit(x,z,h);
        for(int y=-62;y<h-3;y++){
            boolean hollow=y<h-8&&(Math.abs(y+21-bend)<3&&Math.abs(tunnel)<3.1
                ||Math.abs(y-12-tunnel)<4&&Math.abs(bend)<3.6
                ||chamber>1.14&&Math.abs(y+5-bend)<(chamber-1.14)*34
                ||y>9&&Math.abs(bend)<2.8&&Math.abs(tunnel)<2.4&&y<62);
            if(y< -34&&Math.abs(bend)<2&&Math.abs(y+45-tunnel)<3)hollow=true;
            if(ramp>0&&y>=ramp-2&&y<=ramp+4)hollow=y>=ramp;
            if(hollow){
                if(y<=32)c.put(y,CAVE_AIR);
                continue;
            }
            int vein=p.noise((x>>2)+317*(y>>2),(z>>2)-173*(y>>2),1000);
            Block b=y<0?DEEPSLATE:STONE;
            if(vein<40&&p.noise(x+17*y,z-59*y,10)<3){
                if(y< -40&&vein<5)b=DEEPSLATE_DIAMOND_ORE;
                else if(y< -15&&vein<14)b=DEEPSLATE_REDSTONE_ORE;
                else if(y<15&&vein<19)b=y<0?DEEPSLATE_GOLD_ORE:GOLD_ORE;
                else if(y<25&&vein<24)b=y<0?DEEPSLATE_LAPIS_ORE:LAPIS_ORE;
                else if(y<0)b=DEEPSLATE_IRON_ORE;
                else if(y>90&&vein<3)b=EMERALD_ORE;
                else b=vein<13?COPPER_ORE:vein<26?IRON_ORE:COAL_ORE;
            }
            if(y<0||y>32||b!=STONE)c.put(y,b);
        }
    }
    static int adit(int x,int z,int h){
        int i=Math.floorMod(x,256);
        if(i>=196||h<79||Math.abs(Math.floorMod(z,128)-64-5*Math.sin(i*.04))>2.5)return 0;
        return 12+i/2;
    }
    static void surface(Column c,GondorPlan p,int h,ArdaHomes.Plot plot,ArdaRelief relief){
        int x=c.x(),z=c.z();
        if(ArdaHomes.place(c,plot,h))return;
        String zone=zone(x,z);
        boolean ash=zone.equals("mordor"),cold=zone.equals("forochel");
        boolean wood=zone.equals("mirkwood")||zone.equals("fangorn"),gold=zone.equals("lorien");
        int ramp=adit(x,z,h);
        if(ramp>0&&ramp<=h&&ramp+4>=h){
            for(int y=h-3;y<ramp;y++)c.put(y,STONE);
            return;
        }
        Block b=h<67?GRAVEL:h<=70?SAND:ash?ArdaRelief.ash(x,z)?BLACKSTONE:BASALT:
            h>=(cold?77:154)+p.noise(x>>3,z>>3,13)?SNOW_BLOCK:h>=124?STONE:
            zone.equals("harad")?SAND:wood?PODZOL:gold?MOSS_BLOCK:GRASS_BLOCK;
        for(int i=h-3;i<h;i++)c.put(i,b==SAND?SANDSTONE:b==GRASS_BLOCK||wood||gold?DIRT:STONE);
        c.put(h,b);
        for(int i=h+1;i<=68;i++)c.put(i,cold&&i==68?ICE:WATER);
        if(h<72||h>119||cold||ash||b==SAND)return;
        int ax=x&~7,az=z&~7,u=ax+3+p.noise(ax,az,2),v=az+3+p.noise(az,ax,2);
        int radius=Math.max(Math.abs(x-u),Math.abs(z-v));
        if(radius<=3&&p.noise(ax+1,az,wood?1:gold?2:zone.equals("rohan")?30:10)==0){
            int top=relief.height(u,v,true);
            if(Math.abs(top-h)>3||top<72||top>119)return;
            top+= (wood?10:gold?14:5)+p.noise(az,ax,5);
            if(radius==0)for(int y=h+1;y<=top;y++)c.put(y,gold?BIRCH_LOG:wood?DARK_OAK_LOG:OAK_LOG);
            for(int y=radius==0?top+1:top-2;y<=top+3-radius;y++)
                c.put(y,(wood?DARK_OAK_LEAVES:OAK_LEAVES).defaultBlockState().setValue(LeavesBlock.PERSISTENT,true));
        }else if(p.noise(x,z,wood?4:9)==0)c.put(h+1,wood?FERN:SHORT_GRASS);
    }
}