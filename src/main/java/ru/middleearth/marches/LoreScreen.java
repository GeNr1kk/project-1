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
    private static final ResourceLocation[] PAINTINGS=java.util.stream.Stream
        .of("rohan","gondor","ranger","erebor","burglar","dale")
        .map(id->ResourceLocation.parse("marches:textures/gui/paths/"+id+".png"))
        .toArray(ResourceLocation[]::new);

    // The 3x3 sheets have 418px cells. Inset each crop to exclude painted seams.
    private void painting(GuiGraphics g,int index,int x,int y,int size){
        if(index>=Paths.HYBRID){
            var pair=Paths.link(index);
            int tier=(index-Paths.HYBRID)%3;
            index=(tier==1?pair.b():pair.a())*9+tier*4;
        }else if(index>=Paths.SPECIAL){
            index=(index-Paths.SPECIAL)/18*9+(index+3+3*((index-Paths.SPECIAL)/9%2))%9;
        }
        int u=index%3*418+10,v=index%9/3*418+10;
        g.blit(PAINTINGS[index/9],x,y,size,size,u,v,398,398,1254,1254);
    }
    private void frame(GuiGraphics g,int x,int y,int size,int color){
        g.fill(x-2,y-2,x+size+2,y+size+2,color);
        g.renderOutline(x-1,y-1,size+2,size+2,0xffefc373);
    }
    private int plate(){return Math.min(span*2/5,y(.197f));}
    private int plateX(){return right-span/2+2;}
    private int plateY(){return y(.397f)-plate()/2;}
    private boolean overPlate(double x,double y){
        return paths&&x>=plateX()&&x<plateX()+plate()&&y>=plateY()&&y<plateY()+plate();
    }
    private boolean enlarged;
    @Override public boolean mouseClicked(double x,double y,int button){
        if(enlarged){enlarged=false;return true;}
        if(button==0&&overPlate(x,y)){enlarged=true;return true;}
        return super.mouseClicked(x,y,button);
    }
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
    private int mode;
    private int[] pairs=Paths.partners(0);
    private String snapshot="";
    private boolean confirming;
    private Button cancel;
    private final Button[] pages=new Button[4];
    private int state(int n){
        if(!paths)return menu.getSlot(n).getItem().getCount();
        return snapshot.length()==Paths.NODES.size()?snapshot.charAt(n)-'0':0;
    }
    private int index(int cell){
        return switch(mode){
            case 0 -> school*9+cell;
            case 3 -> pairs[cell%2]+cell/2;
            default -> Paths.root(school,mode-1)+cell;
        };
    }
    private String page(int i){
        return switch(i){
            case 0 -> "Основа";
            case 3 -> "Союзы";
            default -> Paths.SPECIALTIES.get(school*2+i-1).title();
        };
    }
    private void turn(int next){
        mode=next;
        for(int i=0;i<9;i++){
            boolean paired=mode==3;
            nodes[i].visible=!paired||i<6;
            nodes[i].setPosition(left+(paired?i%2*2-1:SIDE[i])*span/4-radius,
                y(paired?.47f+.15f*(i/2):paths?.345f+.09f*ROW[i]:.30f+.096f*ROW[i])-radius);
            if(nodes[i].visible)nodes[i].setMessage(Component.literal(name(index(i))));
        }
        if(paths)for(int i=0;i<4;i++)pages[i].setMessage(Component.literal(page(i)));
        select(index(0));
    }
    private int y(float ratio){return Math.round(height*ratio);}
    private int accent(){return color(school);}
    private void select(int n){
        confirming=false;
        if(!paths)school=n/9;
        selected=n;
    }
    @Override protected void init(){
        left=Math.round(width*.32f);right=width-left;span=Math.round(width*.276f);radius=Math.min(y(.039f),span/9);
        for(int i=0;i<6;i++){
            int index=i;
            addRenderableWidget(new Tab(left+(i%3-1)*span/3,y(.135f+.063f*(i/3)),index));
        }
        for(int i=0;i<9;i++)nodes[i]=addRenderableWidget(new Node(left+SIDE[i]*span/4,y(.30f+.096f*ROW[i]),i));
        action=addRenderableWidget(new Action());
        if(paths){
            for(int i=0;i<4;i++)pages[i]=addRenderableWidget(new Page(i));
            cancel=addRenderableWidget(new Cancel());
            cancel.visible=false;
        }
        int keep=selected;
        turn(mode);
        select(keep);
    }
    private void send(){
        if(minecraft.gameMode==null||minecraft.player==null||minecraft.player.containerMenu!=menu)return;
        if(paths){
            if(Paths.decision(selected)&&!confirming){confirming=true;return;}
            confirming=false;
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,selected);
        }else minecraft.gameMode.handleInventoryMouseClick(menu.containerId,selected,0,ClickType.PICKUP,minecraft.player);
    }
    private Component script(String s){return Component.literal(s).withStyle(st->st.withFont(BOOK));}
    private void ink(GuiGraphics g,String s,int x,int cy,int limit,float ratio,int color){
        var text=script(s);int len=font.width(text);
        float size=Math.min(height*ratio,limit/(float)Math.max(1,len));
        g.pose().pushPose();g.pose().translate(x,cy,0);g.pose().scale(size,size,1);
        g.drawString(font,text,-len/2,-4,color,false);g.pose().popPose();
    }
    private void paragraph(GuiGraphics g,String s){
        int space=paths?span-plate()-12:span;
        int cx=paths?right+span/2-space/2:right;
        float scale=Math.min(height*.0035f,space/(paths?75f:108f));
        var lines=font.split(script(s),(int)(space/scale));
        while(lines.size()>4&&scale>.45f){
            scale*=.94f;
            lines=font.split(script(s),(int)(space/scale));
        }
        int step=Math.max(1,Math.min(y(.048f),y(.176f)/lines.size()));
        int yy=y(paths?.397f:.422f)-step*(lines.size()-1)/2;
        for(var line:lines){
            g.pose().pushPose();g.pose().translate(cx,yy,0);g.pose().scale(scale,scale,1);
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
        if(paths)snapshot=menu.getSlot(0).getItem().getHoverName().getString();
        for(int i=0;i<(paths?Paths.NODES.size():Lore.SIZE);i++){
            if(state(i)>=3)learned.add(paths?Paths.NODES.get(i).id():Lore.id(i));
            if(state(i)==4)prepared=i;
        }
        if(first&&state(0)>0){first=false;if(prepared>=0){changeSchool(prepared/9);select(prepared);}}
        if(mode==3){
            for(int i=0;i<2;i++){
                int x=left+(i*2-1)*span/4;
                var pair=Paths.link(pairs[i]);
                ink(g,pair.title(),x,y(.342f),span/2-9,.00365f,RED);
                ink(g,"+ "+Paths.ALL.get(pair.partner(school)).title(),x,y(.385f),span/2-6,.0032f,accent());
            }
            for(int i=2;i<6;i++)branch(g,nodes[i-2],nodes[i],state(index(i))>=3?accent():GOLD);
        }else for(int i=0;i<9;i++)for(int parent:Lore.PARENTS[i])
            branch(g,nodes[parent],nodes[i],state(index(i))>=3?accent():GOLD);
        int status=state(selected),cost=paths?Paths.cost(selected):Lore.COST[selected%9];
        var art=paths?null:Lore.art(selected);boolean known=status>=3;
        int level=value(1);
        boolean free=minecraft.player!=null&&minecraft.player.isCreative();
        boolean canBuy=status==2&&(free||level>=cost);
        action.active=!enlarged&&(canBuy||(status==3&&art!=null));
        String button=status==4?"Подготовлено":known?(art==null?"Изучено":"Подготовить"):status<2?"Закрыто":canBuy?"Изучить":"Мало очков";
        if(paths){
            confirming&=canBuy;
            cancel.visible=confirming;
            action.setX(right-(confirming?span/2:span/3));
            if(confirming)button="Подтвердить";
            else if(canBuy&&Paths.decision(selected))button="Выбрать путь";
        }
        action.setMessage(Component.literal(button));
        ink(g,paths?heading():Lore.SCHOOLS.get(school).subtitle(),right,y(.132f),span*4/5,.0043f,accent());
        ink(g,name(selected),right,y(.209f),span,.0064f,RED);
        rule(g,.268f);
        if(paths){
            frame(g,plateX(),plateY(),plate(),overPlate(mx,my)?RED:INK);
            painting(g,selected,plateX(),plateY(),plate());
            if(overPlate(mx,my)&&!enlarged)setTooltipForNextRenderPass(Component.literal("Рассмотреть иллюстрацию"));
        }else ink(g,art==null?"Пассивное умение":selected%9==8?"Высшее заклинание":"Заклинание",right,y(.303f),span,.00345f,GOLD);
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
            int slot=switch(node.effect()){case BARGAIN -> 2;case RUMOR -> 3;case LOCK -> 4;default -> -1;};
            if(slot>0){
                int bonus=value(slot);
                preview="D20 "+node.format(bonus)+(known?"":"  →  "+node.format(bonus+node.amount()));
            }
            ink(g,preview,right,y(.55f),span,.0037f,accent());
        }else ink(g,known?"Действует постоянно":"После изучения",right,y(.55f),span,.0037f,accent());
        rule(g,.59f);
        String req="Доступно для изучения";
        if(paths&&status<2)req=Paths.missing(selected,i->state(i)>=3);
        else if(paths&&!known&&Paths.decision(selected))req="Навсегда закроется · "+page(3-mode);
        else if(status<2){
            List<String> names=new ArrayList<>();
            for(int n:Lore.PARENTS[selected%9])if(state(school*9+n)<3)names.add(name(school*9+n));
            req="Нужно · "+String.join(" + ",names);
        }else if(known)req=art==null?"Умение действует":"Книга · ПКМ для чар";
        ink(g,req,right,y(.63f),span,.0036f,INK);
        ink(g,known?(paths?"Осталось очков · "+level:"Изучено "+learned.size()+" / "+Lore.SIZE):free?"Творческий режим":"Цена "+cost+ " очк.   ·   У вас "+level,right,y(.686f),span,.00375f,GOLD);
        ink(g,paths?"Пути судьбы  ·  "+learned.size()+" / "+Paths.HERO_MAX:prepared<0?"Выберите заклинание":"Активно · "+Lore.name(prepared),right,y(.842f),span*4/5,.0033f,accent());
        int mastered=0;
        for(int i=0;i<(mode==3?6:9);i++)if(state(index(i))>=3)mastered++;
        ink(g,mastered+(mode==3?" / 6":" / 9"),left,y(.855f),span/3,.00325f,accent());
        super.render(g,enlarged?-1:mx,enlarged?-1:my,delta);
        if(enlarged){
            int size=Math.min(span-4,y(.431f)),x=right-size/2,top=y(.49f)-size/2;
            g.fill(right-span/2-3,y(.268f),right+span/2+3,y(.813f),0xffedcd99);
            frame(g,x,top,size,INK);
            painting(g,selected,x,top,size);
            ink(g,"Нажмите, чтобы вернуться",right,y(.742f),span,.0037f,RED);
        }
    }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){}
    @Override public boolean isPauseScreen(){return false;}
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(enlarged){enlarged=false;return true;}
        boolean talents=TreeKeys.TALENTS.matches(key,scan);
        if(talents||TreeKeys.MAGIC.matches(key,scan)){
            if(talents==paths)onClose();else TreeKeys.request(talents);
            return true;
        }
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public void onClose(){if(minecraft.player!=null)minecraft.player.closeContainer();}
    private String heading(){
        if(mode==3)return Paths.link(selected).title();
        return mode==0?Paths.ALL.get(school).subtitle():Paths.ALL.get(school).title()+" · "+page(mode);
    }
    private void changeSchool(int i){
        school=i;
        pairs=Paths.partners(i);
        turn(0);
    }
    private final class Page extends Button{
        final int number;
        Page(int i){
            super(left-span/2+i*span/4,LoreScreen.this.y(.238f),span/4-1,LoreScreen.this.y(.052f),Component.empty(),
                b->LoreScreen.this.turn(i),DEFAULT_NARRATION);
            number=i;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float d){
            boolean current=number==mode;
            int edge=number==1||number==2?state(Paths.root(school,number-1)):0;
            g.fill(getX(),getY(),getX()+width,getY()+height,current?accent():isHoveredOrFocused()?0x45965725:0x19965725);
            g.renderOutline(getX(),getY(),width,height,edge==3?RED:GOLD);
            ink(g,getMessage().getString(),getX()+width/2,getY()+height/2,width-4,.0035f,current?CREAM:INK);
            if(edge==3)g.fill(getX()+2,getY()+height-2,getX()+width-2,getY()+height,0xffe79d36);
        }
    }
    private final class Tab extends Button{
        final int index;
        Tab(int x,int y,int index){
            super(x-span/6,y-LoreScreen.this.y(.027f),span/3-1,LoreScreen.this.y(.054f),Component.literal(paths?Paths.ALL.get(index).title():Lore.SCHOOLS.get(index).title()),
                b->LoreScreen.this.changeSchool(index),DEFAULT_NARRATION);this.index=index;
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
            super(x-radius,y-radius,2*radius,2*radius,Component.empty(),b->LoreScreen.this.select(LoreScreen.this.index(i)),DEFAULT_NARRATION);idx=i;
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float d){
            int n=index(idx),s=state(n),x=getX()+radius,y=getY()+radius;
            int edge=n==selected||isHoveredOrFocused()?RED:s>=3?accent():GOLD;
            int r=radius-1;
            if(paths){
                int w=2*r-2,px=x-w/2,py=y-w/2;
                frame(g,px,py,w,edge);
                painting(g,n,px,py,w);
                if(s<2)g.fill(px,py,px+w,py+w,0x98503d30);
                if(s>=3){
                    int a=Math.max(2,r/4);
                    for(int j=-a;j<=a;j++){
                        int dx=a-Math.abs(j);
                        g.fill(px+w-dx-2,py+w+j-1,px+w+dx+1,py+w+j+1,INK);
                        g.fill(px+w-dx-1,py+w+j-1,px+w+dx,py+w+j,0xffffd56a);
                    }
                }
                if(n==selected||isHoveredOrFocused())g.renderOutline(px-3,py-3,w+6,w+6,RED);
                if(isHoveredOrFocused())setTooltipForNextRenderPass(getMessage());
                return;
            }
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
            Item item=Lore.art(n)==null?PASSIVES[Lore.PASSIVE[idx]]:GLYPHS[school][Lore.ACTIVE[idx]];
            g.pose().pushPose();g.pose().translate(x,y,0);
            float size=(r-2)/8f;g.pose().scale(size,size,1);g.renderItem(item.getDefaultInstance(),-8,-8);g.pose().popPose();
            if(s==4)g.fill(x-2,y+r,x+3,y+r+2,0xffffd448);
            if(isHoveredOrFocused())setTooltipForNextRenderPass(getMessage());
        }
    }
    private final class Cancel extends Button{
        Cancel(){
            super(right+span/6+2,LoreScreen.this.y(.728f),span/3-2,LoreScreen.this.y(.078f),
                Component.literal("Отмена"),b->confirming=false,DEFAULT_NARRATION);
        }
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float d){
            g.fill(getX(),getY(),getX()+width,getY()+height,isHoveredOrFocused()?GOLD:INK);
            ink(g,getMessage().getString(),getX()+width/2,getY()+height/2,width-5,.004f,CREAM);
        }
    }
    private final class Action extends Button{
        Action(){super(right-span/3,LoreScreen.this.y(.728f),2*span/3,LoreScreen.this.y(.078f),Component.literal("Изучить"),b->LoreScreen.this.send(),DEFAULT_NARRATION);}
        @Override protected void renderWidget(GuiGraphics g,int mx,int my,float d){
            g.fill(getX(),getY(),getX()+width,getY()+height,active?(isHoveredOrFocused()?accent():RED):0x226b451b);
            g.renderOutline(getX(),getY(),width,height,GOLD);
            ink(g,getMessage().getString(),getX()+width/2,getY()+height/2,width-6,.00465f,active?CREAM:INK);
        }
    }
}
