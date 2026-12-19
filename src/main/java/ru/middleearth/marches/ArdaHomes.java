package ru.middleearth.marches;

import net.minecraft.world.level.block.*;
import static net.minecraft.world.level.block.Blocks.*;
import static ru.middleearth.marches.GondorFeature.Column;

/** Four sheets in reading order. The demonstration district has six rows of six lots. */
final class ArdaHomes {
    static final String[] NAMES={
        "Нора","Дом Шира","Смиал","Дом Бри","Лавка Бри","Дом Дейла","Эсгарот","Лесовики","Пасека",
        "Хутор","Конюшня","Зал Рохана","Ферма","Лавка","Вилла","Порт","Следопыты","Дунланд",
        "Ривенделл","Маллорн","Лесное королевство","Гавани","Эребор","Кузница","Синие горы","Форохель","Север",
        "Барак","Нурн","Изенгард","Гоблины","Кочевье","Рун","Харад","Умбар","Дальний Харад"};
    record Plot(int id,int base){}
    static Plot plot(int x,int z,GondorPlan p,ArdaRelief relief){
        x=(x&~31)+16;z=(z&~31)+16;
        if(x>=992&&x<1184&&z>=992&&z<1184)return new Plot((x-992)/32+6*((z-992)/32),90);
        if(Math.max(Math.abs(x),Math.abs(z))<550||p.noise(x,z,117)!=0)return null;
        int base=relief.height(x,z,true);
        if(base<74||base>120)return null;
        for(int i=-12;i<=12;i+=6)for(int k=-12;k<=12;k+=6)
            if(Math.abs(relief.height(x+i,z+k,true)-base)>2)return null;
        int n=p.noise(z,x,30);
        int id=switch(Westlands.zone(x,z)){
            case "shire"->n%3;
            case "rohan"->9+n%3;
            case "mordor"->z>500?28:27;
            case "lorien"->19;
            case "fangorn"->7;
            case "mirkwood"->n%2==0?7:20;
            case "forochel"->25+n%2;
            case "misty"->n%2==0?24:30;
            case "anduin"->8;
            case "harad"->z>8900?35:33;
            case "rhun"->31+n%2;
            case "belegaer"->-1;
            default->x< -12700?21:z< -11000?(x>3000?23:22):z< -5000?3+n%2:
                z>3200?33:x< -4900?17:12+n%3;
        };
        return id<0?null:new Plot(id,base);
    }
    static boolean place(Column c,Plot plot,int h){
        int x=c.x(),z=c.z();
        if(plot==null)return false;
        int id=plot.id;
        int a=(x&31)-16,b=(z&31)-16;
        int w=switch(id){case 2,11,14,18,21,27,29->8;case 0,4,13,25->4;default->6;};
        int d=5+id%4;
        boolean hill=id==0||id==2||id==16,round=id==17||id==25||id==31;
        boolean rock=id>=22&&id<=24||id==30;
        boolean tower=id==14||id==21,tree=id==19;
        int lift=tree?6:id==20||id==6||id==35?4:id==26?2:0;
        boolean upper=switch(id){case 4,5,13,14,15,18,21,24,26,32,34->true;default->false;};
        int y=plot.base+lift,e=y+(upper?10:5)+(id==13?4:0);
        Block trim=rock||id==27||id==29?POLISHED_BLACKSTONE_BRICKS:id>=12&&id<=15||id==21?QUARTZ_BRICKS:DARK_OAK_LOG;
        Block wall=switch(id){
            case 0,2,7,8,16,17,26,35->SPRUCE_PLANKS;
            case 3,4,24->STONE_BRICKS;case 5,32->BRICKS;
            case 9,10,11,19,20->OAK_PLANKS;
            case 12,13,14,15,18,21,34->CALCITE;case 22,27,29,30->DEEPSLATE_BRICKS;
            case 23->POLISHED_GRANITE;case 25,31->WHITE_WOOL;case 28,33->MUD_BRICKS;
            default->WHITE_TERRACOTTA;};
        Block roof=switch(id){
            case 0,2,16,20->MOSS_BLOCK;case 1,8,9,10,11,17,35->HAY_BLOCK;
            case 5,32->RED_TERRACOTTA;case 7,6,30->SPRUCE_PLANKS;case 18->OXIDIZED_COPPER;
            case 19->YELLOW_TERRACOTTA;case 25->BROWN_WOOL;case 26->SNOW_BLOCK;
            case 28,33,34->SMOOTH_SANDSTONE;case 31->RED_WOOL;default->DEEPSLATE_TILES;};
        int u=Math.abs(a),v=Math.abs(b);
        int base=plot.base;
        for(int i=h-3;i<base;i++)c.put(i,STONE);
        for(int i=base+1;i<h-3;i++)c.put(i,AIR);
        boolean pond=(id==6||id==15||id==21||id==34)&&u<12&&v<12;
        c.put(base,pond?WATER:u>=14||v>=14||u<=1&&b>=d?STONE_BRICKS:GRASS_BLOCK);
        if(pond&&b>=d&&u<=2)c.put(base,OAK_PLANKS);
        if(lift>0&&u<=1&&b>d&&b<=d+lift){
            int step=lift-(b-d)+1;
            for(int i=1;i<step;i++)c.put(base+i,SPRUCE_PLANKS);
            c.put(base+step,SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING,net.minecraft.core.Direction.NORTH));
        }
        double r=Math.hypot(a,b);
        boolean inside=round?r<=w:u<=w&&v<=d;
        boolean edge=round?r>w-1:u==w||v==d;
        if(inside){
            if(lift>0&&u==w&&v==d)for(int i=base;i<y;i++)c.put(i,trim);
            c.put(y,OAK_PLANKS);
            if(edge){
                for(int i=y+1;i<=e;i++){
                    if(a==0&&b>0&&i<=y+2){
                        c.put(i,(id<3?OAK_DOOR:SPRUCE_DOOR).defaultBlockState().setValue(DoorBlock.FACING,net.minecraft.core.Direction.SOUTH)
                            .setValue(DoorBlock.HALF,i==y+1?net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER:net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
                    }else c.put(i,u==w&&v==d||(i-y)%5==0?trim:((i-y)%5==2||(i-y)%5==3)&&(u==2||v==2)&&!(a==1&&b==-d)?GLASS:wall);
                }
            }else{
                if(upper){
                    if(a==1&&b==1-d)for(int i=y+1;i<e;i++)c.put(i,LADDER.defaultBlockState().setValue(LadderBlock.FACING,net.minecraft.core.Direction.SOUTH));
                    else for(int i=y+5;i<e;i+=5)c.put(i,SPRUCE_PLANKS);
                }
                if(a==-2&&(b==-1||b==-2))c.put(y+1,BLUE_BED.defaultBlockState().setValue(BedBlock.FACING,net.minecraft.core.Direction.NORTH)
                    .setValue(BedBlock.PART,b==-2?net.minecraft.world.level.block.state.properties.BedPart.HEAD:net.minecraft.world.level.block.state.properties.BedPart.FOOT));
                if(a==2&&b==-1)c.put(y+1,id==23?BLAST_FURNACE:CRAFTING_TABLE);
                if(a==2&&b==1){c.put(y+1,BARREL);c.put(y+2,LANTERN);}
                if(tree&&a==0&&b==-3)for(int i=base;i<=e+3;i++)c.put(i,OAK_LOG);
            }
            c.put(e,SPRUCE_PLANKS);
        }
        if(round?r<=w+1:u<=w+1&&v<=d+1){
            int rise=round?w+1-(int)r:hill?(w+1-u)/2:id==28||id==33||id==34?0:(w+1-u)*(id==26?3:2)/3;
            if(!round&&v==d)for(int i=1;i<=rise;i++)c.put(e+i,wall);
            c.put(e+1+rise,roof);
        }
        if((hill||rock)&&b<=d&&(u>w+1||b< -d-1)&&u<12&&v<12){
            int top=Math.min(11,2*(12-Math.max(u,v)));
            for(int i=1;i<=top;i++)c.put(base+i,rock?STONE:i==top?GRASS_BLOCK:DIRT);
        }
        if(id==8&&a>7&&a<12&&b%3==0&&v<=6)c.put(base+1,BEEHIVE);
        if(id==10&&a>6&&a<=11&&v<=5){c.put(base+4,HAY_BLOCK);if(a==11&&v==5)for(int i=1;i<4;i++)c.put(base+i,OAK_FENCE);}
        if(tower&&a>=w-3&&a<=w&&b<=-d+3&&b>=-d){
            for(int i=e+1;i<=e+8;i++)c.put(i,i==e+7?GLASS:wall);
            c.put(e+9,roof);
        }
        // Street-facing details are placed inside the same 32-block plot.
        if(id<3&&b==d+1){
            if(u==1){c.put(y+1,OAK_LOG);c.put(y+2,OAK_LOG);}
            if(u<=1)c.put(y+3,SPRUCE_PLANKS);
            if(u==3){c.put(y+1,GRASS_BLOCK);c.put(y+2,POPPY);}
        }
        if((id==4||id==5||id==13||id==32||id==34)&&b>d&&b<=d+3&&a>=1&&a<=w){
            c.put(y+4,a%2==0?BLUE_WOOL:LIGHT_GRAY_WOOL);
            if(b==d+3&&(a==1||a==w))for(int i=1;i<=3;i++)c.put(y+i,SPRUCE_FENCE);
            else if(b==d+2){c.put(y+1,BARREL);if(a==2)c.put(y+2,LANTERN);}
        }
        if(id>=9&&id<=11&&b==d+1){
            if(u==2)for(int i=1;i<=5;i++)c.put(y+i,STRIPPED_SPRUCE_LOG);
            if(u<3)c.put(y+4,DARK_OAK_PLANKS);
            if(u==1){for(int i=e+2;i<=e+4;i++)c.put(i,OAK_LOG);c.put(e+5,STRIPPED_OAK_LOG);c.put(e+6,OAK_FENCE);}
            if(u==2)c.put(e+6,STRIPPED_OAK_WOOD);
        }
        if((id==12||id==14||id==15||id==18||id==21)&&b>d&&b<=d+3&&u<=w){
            c.put(y+5,SMOOTH_QUARTZ_SLAB);
            if(b==d+3&&(u==w||u==2)){
                for(int i=1;i<=4;i++)c.put(y+i,QUARTZ_PILLAR);
                c.put(y+4,CHISELED_QUARTZ_BLOCK);
            }
            if(b==d+3&&u<2)c.put(y+4,SMOOTH_QUARTZ_SLAB);
        }
        if(rock&&b==d+1&&u<=3){
            if(u==3)for(int i=1;i<=5;i++)c.put(y+i,i==4?CHISELED_STONE_BRICKS:POLISHED_ANDESITE);
            c.put(y+6-u/2,id==22?GOLD_BLOCK:POLISHED_ANDESITE);
            if(u==2){c.put(y+1,STONE_BRICKS);c.put(y+2,LANTERN);}
        }
        if((id==27||id==29||id==30)&&u==w+2&&b%3==0&&v<d){
            for(int i=1;i<=3;i++)c.put(base+i,POLISHED_BLACKSTONE_WALL);
            c.put(base+4,IRON_BARS);
        }
        if(id==33&&b>=d+1&&b<=d+4&&u<=w){
            c.put(y+4,ORANGE_TERRACOTTA);
            if(u==w&&b==d+4)for(int i=1;i<=3;i++)c.put(y+i,SANDSTONE_WALL);
        }
        if((id==23||id==29||id==3||id==4||id==12||id==26)&&a==w-1&&b==-d+2){
            for(int i=y+1;i<=e+5;i++)c.put(i,STONE_BRICKS);
            c.put(e+6,STONE_BRICK_WALL);
        }
        if(id==23&&a>=w+2&&a<=w+4&&b==-2){
            c.put(y+1,BLAST_FURNACE);c.put(y+2,a==w+3?MAGMA_BLOCK:ANVIL);
        }
        if((id==1||id==12||id==16||id==17)&&u>=3&&u<11&&b==d+4)
            c.put(base+1,OAK_FENCE);
        if((id==6||id==35)&&u==w&&b>d&&b<=d+3)
            for(int i=1;i<=lift;i++)c.put(base+i,OAK_LOG);
        if(tree&&r<6&&u+v<8)c.put(e+5+Math.max(0,4-(int)r),YELLOW_TERRACOTTA);
        return true;
    }
}