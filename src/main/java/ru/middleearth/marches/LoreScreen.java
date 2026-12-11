package ru.middleearth.marches;

import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.joml.Quaternionf;

@EventBusSubscriber(modid="marches",value=Dist.CLIENT)
public final class LoreScreen extends Screen {
    private static final ResourceLocation PAGES=ResourceLocation.parse("marches:textures/gui/origin.png");
    private static final ResourceLocation BOOK=ResourceLocation.parse("marches:book");
    private static final int INK=0xff372012,RED=0xff792518,GOLD=0xff98602e,CREAM=0xffffe5af;
    private static final int[] SIDE={0,-1,1,-1,1,-1,1,0,0},ROW={0,1,1,2,2,3,3,4,5};
    private static final Item[][] GLYPHS={
        {Items.AMETHYST_SHARD,Items.LANTERN,Items.GLOW_BERRIES,Items.NETHER_STAR},
        {Items.GLISTERING_MELON_SLICE,Items.LILY_OF_THE_VALLEY,Items.HONEY_BOTTLE,Items.GOLDEN_APPLE},
        {Items.IRON_INGOT,Items.MAGMA_CREAM,Items.RAW_GOLD,Items.DIAMOND},
        {Items.MANGROVE_ROOTS,Items.OAK_SAPLING,Items.SWEET_BERRIES,Items.DARK_OAK_SAPLING},
        {Items.FEATHER,Items.WIND_CHARGE,Items.RABBIT_FOOT,Items.BLUE_ICE},
        {Items.ECHO_SHARD,Items.ENDER_PEARL,Items.SPIDER_EYE,Items.WITHER_ROSE}
    };
    private static final Item[] PASSIVES={Items.LAPIS_LAZULI,Items.QUARTZ,Items.GLOWSTONE_DUST,Items.PRISMARINE_CRYSTALS,Items.ENDER_EYE};
    private static final Item[][] PATH_ICONS={
        {Items.RED_DYE,Items.LEATHER,Items.FEATHER,Items.FLINT,Items.RED_BANNER,Items.IRON_INGOT,Items.SADDLE,Items.GOLDEN_HORSE_ARMOR,Items.GOAT_HORN},
        {Items.LANTERN,Items.STONE,Items.APPLE,Items.STONE_BRICKS,Items.CHAINMAIL_CHESTPLATE,Items.SHIELD,Items.GOLDEN_CARROT,Items.IRON_BARS,Items.BEACON},
        {Items.COMPASS,Items.LEATHER_BOOTS,Items.SPYGLASS,Items.HAY_BLOCK,Items.PAPER,Items.FEATHER,Items.OAK_SAPLING,Items.MAP,Items.ENDER_EYE},
        {Items.CRAFTING_TABLE,Items.STONECUTTER,Items.PRISMARINE,Items.SCAFFOLDING,Items.WATER_BUCKET,Items.GRANITE,Items.SEA_LANTERN,Items.CHISELED_STONE_BRICKS,Items.ANVIL},
        {Items.TRIPWIRE_HOOK,Items.RABBIT_FOOT,Items.CLOCK,Items.OAK_LEAVES,Items.IRON_NUGGET,Items.BLACK_WOOL,Items.STRING,Items.INK_SAC,Items.BARREL},
        {Items.CHEST,Items.IRON_NUGGET,Items.CLOCK,Items.COMPASS,Items.WRITABLE_BOOK,Items.EMERALD,Items.PAPER,Items.LEAD,Items.GOLD_BLOCK}
    };
    private final boolean paths;
    private final ChestMenu menu;
    private final Set<String> learned=new HashSet<>();
    private final Node[] nodes=new Node[9];
    private int school,selected,left,right,span,radius;
    private Action action;
    private boolean first=true;
    @SubscribeEvent public static void open(ScreenEvent.Opening e){
        if(e.getNewScreen() instanceof ContainerScreen s&&s.getTitle().getContents() instanceof TranslatableContents t
            && (t.getKey().equals("marches.lore")||t.getKey().equals("marches.paths")))
            e.setNewScreen(new LoreScreen(s.getMenu(),t.getKey().equals("marches.paths")));
    }
    private LoreScreen(ChestMenu menu,boolean paths){
        super(Component.literal(paths?"Пути судьбы":"Древо магии"));this.menu=menu;this.paths=paths;
    }
    private String name(int n){return paths?Paths.NODES.get(n).name():Lore.name(n);}
    private int color(int i){return paths?Paths.ALL.get(i).color():Lore.SCHOOLS.get(i).color();}
    private int value(int n){
        var stack=menu.getSlot(n).getItem();
        if(stack.isEmpty())return 0;
        try{return Integer.parseInt(stack.getHoverName().getString());}catch(NumberFormatException ex){return 0;}
    }
    private int state(int n){return menu.getSlot(n).getItem().getCount();}
    private int y(float ratio){return Math.round(height*ratio);}
    private int accent(){return color(school);}
    private void select(int n){
        school=n/9;selected=n;
        for(int i=0;i<9;i++)nodes[i].setMessage(Component.literal(name(school*9+i)));
    }
    @Override protected void init(){
        left=Math.round(width*.32f);right=width-left;span=Math.round(width*.276f);radius=Math.min(y(.039f),span/9);
        for(int i=0;i<6;i++){
            int index=i;
            addRenderableWidget(new Tab(left+(i%3-1)*span/3,y(.135f+.063f*(i/3)),index));
        }
        for(int i=0;i<9;i++)nodes[i]=addRenderableWidget(new Node(left+SIDE[i]*span/4,y(.30f+.096f*ROW[i]),i));
        action=addRenderableWidget(new Action());
        select(selected);
    }
    private void send(){
        if(minecraft.gameMode!=null&&minecraft.player!=null&&minecraft.player.containerMenu==menu)
            minecraft.gameMode.handleInventoryMouseClick(menu.containerId,selected,0,ClickType.PICKUP,minecraft.player);
    }
    private Component script(String s){return Component.literal(s).withStyle(st->st.withFont(BOOK));}
    private void ink(GuiGraphics g,String s,int x,int cy,int limit,float ratio,int color){
        var text=script(s);int len=font.width(text);
        float size=Math.min(height*ratio,limit/(float)Math.max(1,len));
        g.pose().pushPose();g.pose().translate(x,cy,0);g.pose().scale(size,size,1);
        g.drawString(font,text,-len/2,-4,color,false);g.pose().popPose();
    }
    private void paragraph(GuiGraphics g,String s){
        float scale=Math.min(height*.0035f,span/108f);
        var lines=font.split(script(s),(int)(span/scale));
        while(lines.size()>4&&scale>.45f){
            scale*=.94f;
            lines=font.split(script(s),(int)(span/scale));
        }
        int step=Math.max(1,Math.min(y(.048f),y(.176f)/lines.size()));
        int yy=y(.422f)-step*(lines.size()-1)/2;
        for(var line:lines){
            g.pose().pushPose();g.pose().translate(right,yy,0);g.pose().scale(scale,scale,1);
            g.drawString(font,line,-font.width(line)/2,-4,INK,false);g.pose().popPose();yy+=step;
        }
    }
    private void rule(GuiGraphics g,float fraction){
        int cy=y(fraction);
        g.fill(right-span/3,cy,right+span/3,cy+1,GOLD);
        for(int i=-2;i<=2;i++)g.fill(right-2+Math.abs(i),cy+i,right+3-Math.abs(i),cy+i+1,RED);
    }
    private void branch(GuiGraphics g,Node a,Node b,int color){
        int dx=b.getX()-a.getX(),dy=b.getY()-a.getY();
        g.pose().pushPose();g.pose().translate(a.getX()+radius,a.getY()+radius,0);
        g.pose().mulPose(new Quaternionf().rotationZ((float)Math.atan2(dy,dx)));
        int len=(int)Math.ceil(Math.hypot(dx,dy));
        g.fill(0,-1,len,1,0xffb78d58);g.fill(0,0,len,1,color);g.pose().popPose();
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        g.blit(PAGES,0,0,width,height,0,0,1672,941,1672,941);
        learned.clear();int prepared=-1;
        for(int i=0;i<Lore.SIZE;i++){
            if(state(i)>=3)learned.add(paths?Paths.NODES.get(i).id():Lore.id(i));
            if(state(i)==4)prepared=i;
        }
        if(first&&state(0)>0){first=false;if(prepared>=0)select(prepared);}
        for(int i=0;i<9;i++)for(int parent:Lore.PARENTS[i])
            branch(g,nodes[parent],nodes[i],state(school*9+i)>=3?accent():GOLD);
        int status=state(selected),cost=(paths?Paths.COST:Lore.COST)[selected%9];
        var art=paths?null:Lore.art(selected);boolean known=status>=3;
        int level=value(1);
        boolean free=minecraft.player!=null&&minecraft.player.isCreative();
        boolean canBuy=status==2&&(free||level>=cost);
        action.active=canBuy||(status==3&&art!=null);
        String button=status==4?"Подготовлено":known?(art==null?"Изучено":"Подготовить"):status<2?"Закрыто":canBuy?"Изучить":"Мало очков";
        action.setMessage(Component.literal(button));
        ink(g,paths?Paths.ALL.get(school).subtitle():Lore.SCHOOLS.get(school).subtitle(),right,y(.132f),span*4/5,.0043f,accent());
        ink(g,name(selected),right,y(.209f),span,.0064f,RED);
        rule(g,.268f);
        ink(g,art==null?"Пассивное умение":selected%9==8?"Высшее заклинание":"Заклинание",right,y(.303f),span,.00345f,GOLD);
        paragraph(g,paths?Paths.NODES.get(selected).description():Lore.description(selected));
        if(art!=null){
            int bonus=value(school*9)+Lore.bonus(learned,art);
            String seconds=String.format(Locale.ROOT,"%.2f",Lore.ticks(learned,art)/20.0).replaceAll("0+$","").replaceAll("\\.$","");
            ink(g,"D20 + "+bonus+"   /   "+art.dc+"      ·      "+seconds+" с",right,y(.55f),span,.0039f,accent());
        }else if(paths){
            var node=Paths.NODES.get(selected);
            double total=0;
            for(var other:Paths.NODES)if(other.effect()==node.effect()&&learned.contains(other.id()))total+=other.amount();
            String preview="От путей "+node.format(total)+(known?"":"  →  "+node.format(total+node.amount()));
            ink(g,preview,right,y(.55f),span,.0037f,accent());
        }else ink(g,known?"Действует постоянно":"После изучения",right,y(.55f),span,.0037f,accent());
        rule(g,.59f);
        String req="Доступно для изучения";
        if(status<2){
            List<String> names=new ArrayList<>();
            for(int n:Lore.PARENTS[selected%9])if(state(school*9+n)<3)names.add(name(school*9+n));
            req="Нужно · "+String.join(" + ",names);
        }else if(known)req=art==null?"Умение действует":"Книга · ПКМ для чар";
        ink(g,req,right,y(.63f),span,.0036f,INK);
        ink(g,known?"Изучено "+learned.size()+" / "+Lore.SIZE:free?"Творческий режим":"Цена "+cost+ " очк.   ·   У вас "+level,right,y(.686f),span,.00375f,GOLD);
        ink(g,paths?"Пути судьбы  ·  "+learned.size()+" / "+Paths.NODES.size():prepared<0?"Выберите заклинание":"Активно · "+Lore.name(prepared),right,y(.842f),span*4/5,.0033f,accent());
        int mastered=0;
        for(int i=0;i<9;i++)if(state(school*9+i)>=3)mastered++;
        ink(g,mastered+" / 9",left,y(.855f),span/3,.00325f,accent());
        super.render(g,mx,my,delta);
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(minecraft.player!=null)minecraft.player.closeContainer();}
    private final class Tab extends Button{
        final int index;
        Tab(int x,int y,int index){
            super(x-span/6,y-LoreScreen.this.y(.027f),span/3-1,LoreScreen.this.y(.054f),Component.literal(paths?Paths.ALL.get(index).title():Lore.SCHOOLS.get(index).title()),
                b->LoreScreen.this.select(index*9),DEFAULT_NARRATION);this.index=index;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float d){
            int color=LoreScreen.this.color(index);boolean active=index==school;
            g.fill(getX(),getY(),getX()+width,getY()+height,active?color:isHoveredOrFocused()?0x35965725:0x11965725);
            g.renderOutline(getX(),getY(),width,height,0x99734523);
            ink(g,getMessage().getString(),getX()+width/2,getY()+height/2,width-4,.0037f,active?CREAM:color);
        }
    }
    private final class Node extends Button {
        final int idx;
        Node(int x,int y,int i){
            super(x-radius,y-radius,2*radius,2*radius,Component.empty(),b->LoreScreen.this.select(school*9+i),DEFAULT_NARRATION);idx=i;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float d){
            int n=school*9+idx,s=state(n),x=getX()+radius,y=getY()+radius;
            int edge=n==selected||isHoveredOrFocused()?RED:s>=3?accent():GOLD;
            int r=radius-1;
            int inside=s>=3?accent():s==2?0xfffce2a9:0xffc7a980;
            int trim=s>=3?0xffefc973:edge;
            int cut=Math.max(2,r/3);
            for(int j=-r;j<=r;j++){
                int dx=r-Math.max(0,Math.abs(j)-r+cut);
                if(n==selected||isHoveredOrFocused())g.fill(x-dx-2,y+j-1,x+dx+3,y+j+2,RED);
            }
            for(int j=-r;j<=r;j++){
                int dx=r-Math.max(0,Math.abs(j)-r+cut);
                g.fill(x-dx,y+j,x+dx+1,y+j+1,trim);
                if(Math.abs(j)<r)g.fill(x-dx+1,y+j,x+dx,y+j+1,inside);
            }
            Item item=paths?PATH_ICONS[school][idx]:Lore.art(n)==null?PASSIVES[Lore.PASSIVE[idx]]:GLYPHS[school][Lore.ACTIVE[idx]];
            g.pose().pushPose();g.pose().translate(x,y,0);
            float size=(r-2)/8f;g.pose().scale(size,size,1);g.renderItem(item.getDefaultInstance(),-8,-8);g.pose().popPose();
            if(s==4)g.fill(x-2,y+r,x+3,y+r+2,0xffffd448);
            if(isHoveredOrFocused())setTooltipForNextRenderPass(getMessage());
        }
    }
    private final class Action extends Button{
        Action(){super(right-span/3,LoreScreen.this.y(.728f),2*span/3,LoreScreen.this.y(.078f),Component.literal("Изучить"),b->LoreScreen.this.send(),DEFAULT_NARRATION);}
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float d){
            g.fill(getX(),getY(),getX()+width,getY()+height,active?(isHoveredOrFocused()?accent():RED):0x226b451b);
            g.renderOutline(getX(),getY(),width,height,GOLD);
            ink(g,getMessage().getString(),right,getY()+height/2,width-6,.00465f,active?CREAM:INK);
        }
    }
}
