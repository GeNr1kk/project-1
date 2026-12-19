package ru.middleearth.marches;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.ChestMenu;
import static java.lang.Math.*;
import static ru.middleearth.marches.DestinyMap.*;

/** Full-screen client view of the same authoritative LoreMenu snapshot as the old book. */
final class DestinyScreen extends Screen {
    private static final ResourceLocation SKY=ResourceLocation.parse("marches:textures/gui/destiny/firmament.png");
    private static final ResourceLocation TREE=ResourceLocation.parse("marches:textures/gui/destiny/tree.png");
    private static final ResourceLocation FONT=ResourceLocation.parse("marches:book");
    private static final int GOLD=0xffc1a583,IVORY=0xffded1b7,SILVER=0xffc1c2bf,FAINT=0xff949697,BRASS=0xff75634d;
    private static final int LOCKED=1,OPEN=2,KNOWN=3;
    private final ChestMenu menu;
    private final float[] xx=new float[NODES.length],yy=new float[NODES.length];
    private final int[] states=new int[NODES.length];
    private String snapshot="";
    private int mastered,points,selected=-1,hover=-1;
    private boolean confirming,pressed,dragging;
    // Coordinates in the UI are relative to a 720-unit-high viewport, independent of GUI scale.
    private float scale,w,zoom=1,panX,panY,downX,downY,mx,my;
    private final boolean magic;
    private final java.util.Set<String> learned=new java.util.HashSet<>();
    private int prepared=-1,previous=-1;
    DestinyScreen(ChestMenu menu,boolean magic){
        super(Component.literal(magic?"Древо магии":"Пути судьбы"));
        this.menu=menu;this.magic=magic;jump=!magic&&TreeKeys.focusCareer;TreeKeys.focusCareer=false;
    }
    @Override protected void init(){
        scale=height/720f;w=width/scale;
        pressed=dragging=false;
        if(path>=0)showPath(path);else if(selected>=0)focus(selected);else reset();
    }
    private float fit(){return min(1,w/1280);}
    private float z(){return (magic?.72f:.53f)*fit()*zoom;}
    private float cx(){return w/2+panX;}
    private float cy(){return 360+panY;}
    private float card(){return min(336,w*.39f);}
    private float cardX(){return w-22-card()/2;}
    private int value(int i){
        try{return Integer.parseInt(menu.getSlot(i).getItem().getHoverName().getString());}
        catch(NumberFormatException ex){return 0;}
    }
    private void sync(){
        String next=menu.getSlot(0).getItem().getHoverName().getString();
        points=value(1);
        if(next.length()!=NODES.length)return;
        if(!magic&&!menu.getSlot(5).getItem().isEmpty()){
            active=value(5);
            if(active<0||active>=SPECS.length)active=-1;
            if(jump){jump=false;showPath(active<0?0:active);}
        }
        if(magic){prepared=value(8);previous=value(9);}
        if(next.equals(snapshot))return;
        learned.clear();
        snapshot=next;mastered=0;confirming=false;
        for(int i=0;i<NODES.length;i++){
            if(states[i]==OPEN&&next.charAt(i)=='3'){bought=i;boughtAt=time;}
            states[i]=next.charAt(i)-'0';
            if(states[i]==KNOWN){mastered++;if(magic)learned.add(Lore.id(i));}
        }
    }
    private boolean free(){return minecraft.player!=null&&minecraft.player.isCreative();}
    private int price(int n){return magic?Lore.cost(n):Paths.cost(n);}
    private boolean canBuy(){
        if(selected<0)return false;
        if(magic&&states[selected]==KNOWN)return prepared!=selected&&Lore.art(selected)!=null;
        return states[selected]==OPEN&&(free()||points>=price(selected));
    }
    private void buy(){
        if(!canBuy()||minecraft.gameMode==null||minecraft.player==null||minecraft.player.containerMenu!=menu)return;
        if(!magic&&Paths.decision(selected)&&!confirming){confirming=true;return;}
        confirming=false;minecraft.gameMode.handleInventoryButtonClick(menu.containerId,selected);
    }
    private void reset(){zoom=1;panX=panY=0;dismiss();}
    private void dismiss(){talent=-1;selected=-1;path=-1;confirming=false;}
    private void focus(int n){
        talent=-1;path=-1;selected=n;confirming=false;
        zoom=max(zoom,2.25f/((magic?.72f:.53f)*fit()));
        panX=-NODES[n].x()*z()-card()/2;panY=-NODES[n].y()*z();
    }
    private void limit(){
        float extent=(magic?790:1100)*z()+card()/2;
        panX=clamp(panX,-extent,extent);float reach=(magic?390:550)*z();panY=clamp(panY,-reach,reach);
    }
    private void magnify(float x,float y,double factor){
        float before=z();
        zoom=clamp((float)(zoom*factor),1f,5.5f/((magic?.72f:.53f)*fit()));
        panX+=(x-cx())*(1-z()/before);panY+=(y-cy())*(1-z()/before);
        if(zoom==1&&selected<0)panX=panY=0;
        limit();
    }
    private boolean over(float x,float y,float a,float b){return abs(mx-x)<=a/2&&abs(my-y)<=b/2;}
    private boolean inCard(){return (path>=0||selected>=0)&&over(cardX(),360,card()+6,540);}
    private int hit(){
        if(inCard()||my<74||my>648)return -1;
        float best=Float.MAX_VALUE;int match=-1;
        for(int i=0;i<NODES.length;i++){
            var p=NODES[i];
            float dx=mx-cx()-p.x()*z(),dy=my-cy()-p.y()*z(),d=dx*dx+dy*dy;
            if(d<best&&d<=pow(max(10,p.r()*z()+2),2)){best=d;match=i;}
        }
        return match;
    }
    private boolean labelHit(int school){
        var a=LABELS[school];
        return over(cx()+a.x()*z(),cy()+a.y()*z(),137*fit(),29*fit());
    }
    private void pos(double x,double y){mx=(float)x/scale;my=(float)y/scale;}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        pos(x,y);if(talent<0&&!inCard())magnify(mx,my,pow(1.2,dy));return true;
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        pos(x,y);
        if(button==1){back();return true;}
        if(button!=0)return false;
        if(over(w-41,38,50,48)){onClose();return true;}
        if(over(w/2,685,121,40)){reset();return true;}
        if(talent>=0){if(my>655&&mx>w/2+120)showPath(active<0?0:active);else talentClick();return true;}
        if(over(w/2-86,685,42,42)){magnify(w/2,360,.75);return true;}
        if(over(w/2+86,685,42,42)){magnify(w/2,360,1.33);return true;}
        if(magic&&my>655&&mx>w/2+120&&prepared>=0){focus(prepared);return true;}
        if(!magic&&my>655&&mx>w/2+120){showPath(active<0?0:active);return true;}
        if(inCard()){
            if(path>=0){branchClick();return true;}
            if(over(cardX()+card()/2-23,119,36,36)){dismiss();return true;}
            if(over(cardX(),554,card()-44,46))buy();
            else if(magic&&over(cardX(),457,card()-44,42))follow();
            else if(confirming&&over(cardX(),598,card()-44,34))confirming=false;
            return true;
        }
        if(my>73&&my<648){pressed=true;dragging=false;downX=mx;downY=my;}
        return true;
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(!pressed||button!=0)return false;
        pos(x,y);
        if(!dragging&&hypot(mx-downX,my-downY)>5)dragging=true;
        if(dragging){panX+=dx/scale;panY+=dy/scale;limit();}
        return true;
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        if(button!=0||!pressed)return false;
        pos(x,y);pressed=false;
        if(dragging){dragging=false;return true;}
        if(inCard())return true;
        int spec=branchHit();if(spec>=0){showPath(spec);return true;}
        int n=hit();
        if(n>=0){focus(n);return true;}
        for(int i=0;i<6;i++)if(labelHit(i)){focus(i*9);return true;}
        if(hypot(mx-cx(),my-cy())<44*z())reset();else dismiss();
        return true;
    }
    private void back(){
        if(talent>=0)talent=-1;
        else if(confirming)confirming=false;
        else if(selected>=0||path>=0)dismiss();
        else reset();
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        if(TreeKeys.CAREER.matches(key,scan)){if(magic)TreeKeys.requestCareer();else showPath(active<0?0:active);return true;}
        if(TreeKeys.TALENTS.matches(key,scan)){if(magic)TreeKeys.request(true);else onClose();return true;}
        if(TreeKeys.MAGIC.matches(key,scan)){if(magic)onClose();else TreeKeys.request(false);return true;}
        if(talent>=0){
            switch(key){
                case 256 -> back();
                case 257,335 -> train();
                case 258 -> talent=floorMod(talent+(hasShiftDown()?-1:1),15);
                case 262,263 -> talent=floorMod(talent+(key==262?5:-5),15);
                case 264,265 -> talent=talent/5*5+floorMod(talent%5+(key==264?1:-1),5);
                case 32,268 -> reset();
                default -> {return super.keyPressed(key,scan,mods);}
            }
            return true;
        }
        switch(key){
            case 256 -> {if(selected>=0||path>=0)back();else onClose();}
            case 32,268 -> reset();
            case 82 -> {if(magic&&prepared>=0)focus(prepared);}
            case 80 -> {animate=!animate;bought=-1;}
            case 61,334 -> magnify(w/2,360,1.25);
            case 45,333 -> magnify(w/2,360,.8);
            case 257,335 -> {if(path>=0)choosePath();else buy();}
            case 258 -> {
                int n=path>=0?NODES.length+path:selected;
                n=floorMod(n+(hasShiftDown()?-1:1),NODES.length+(magic?0:SPECS.length));
                if(n>=NODES.length)showPath(n-NODES.length);else focus(n);
            }
            case 262 -> panX-=45;
            case 263 -> panX+=45;
            case 264 -> panY-=45;
            case 265 -> panY+=45;
            default -> {return super.keyPressed(key,scan,mods);}
        }
        limit();return true;
    }
    @Override public void onClose(){if(minecraft.player!=null)minecraft.player.closeContainer();}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float delta){}
    @Override public boolean isPauseScreen(){return false;}
    private void text(GuiGraphics g,String s,float x,float y,float maxWidth,float size,int color){
        var c=Component.literal(s).withStyle(st->st.withFont(FONT));
        int length=font.width(c);
        float factor=min(size/10,maxWidth/max(1,length));
        g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(factor,factor,1);
        g.drawString(font,c,-length/2,-4,color,false);
        g.pose().popPose();
    }
    private void caption(GuiGraphics g,String line,float x,float y,float space,float size,int color){
        var styled=Component.literal(line).withStyle(st->st.withFont(FONT));
        if(font.width(styled)*size/10<=space){
            text(g,line,x,y,space,size,color);
            return;
        }
        int left=line.lastIndexOf(' ',line.length()/2),right=line.indexOf(' ',line.length()/2);
        int cut=left<0?right:right<0?left:line.length()/2-left<=right-line.length()/2?left:right;
        if(cut<=0){text(g,line,x,y,space,size,color);return;}
        text(g,line.substring(0,cut),x,y-size*.56f,space,size,color);
        text(g,line.substring(cut+1),x,y+size*.56f,space,size,color);
    }
    private final long opened=net.minecraft.Util.getMillis();
    private float time,boughtAt;
    private int bought=-1;
    private boolean animate=true;
    private static int alpha(int rgb,float intensity){
        return (rgb&0xffffff)|(clamp(round(intensity*255),0,255)<<24);
    }
    private void ember(AstralCanvas a,float x,float y,float size,float strength){
        a.disk(x,y,size*3.4f,alpha(0xff8627,strength*.65f),0x00ed6821);
        a.star(x,y,size,alpha(0xffe9b1,strength));
    }
    private void flowing(AstralCanvas a,int b,int c){
        float phase=(time*.24f+(b*137+c*13)%47/47f)%1;
        if(!animate||phase>.42f)return;
        float t=phase/.42f;
        float x=xx[b]+(xx[c]-xx[b])*t,y=yy[b]+(yy[c]-yy[b])*t;
        float r=clamp(z()*3,2.5f,6f);
        ember(a,x,y,r,(float)sin(t*PI));
    }
    private void seal(AstralCanvas a,float x,float y,float r,boolean learned){
        int color=learned?0xeed79354:0xbeb2aaa1;
        a.orbit(x,y,r,r,1.2f,color);
        a.orbit(x,y,r*.91f,r*.91f,1,alpha(color,.44f));
        for(int i=0;i<48;i++){
            double angle=i*PI/24+time*.08;
            float dx=(float)cos(angle),dy=(float)sin(angle);
            float f=i%4==0?.82f:.94f;
            a.line(x+dx*r*f,y+dy*r*f,x+dx*r,y+dy*r,1,color);
            if(i%8==0){
                float u=x+r*dx,v=y+r*dy;
                a.star(u,v,4.5f,IVORY);
                if(learned)ember(a,u,v,4,.7f);
            }
        }
    }
    private void reveal(AstralCanvas a,int n,float x,float y,float r){
        float t=(time-boughtAt)/1.12f;
        if(!animate||n!=bought||t<0||t>=1)return;
        float size=r*(1.15f+1.4f*t);
        a.disk(x,y,size,alpha(0xffc370,.72f*(1-t)),0x00ca5710);
        a.orbit(x,y,size,size,1.8f,alpha(0xffdd91,.8f*(1-t)));
        for(int i=0;i<12;i++){
            double angle=i*PI/6+t*.18;
            float dist=size*(1+.08f*(i%3));
            ember(a,x+dist*(float)cos(angle),y+dist*(float)sin(angle),4,1-t);
        }
    }
    private void atmosphere(AstralCanvas a){
        for(int i=0;i<67;i++){
            float x=(i*271.73f+31*(float)sin(time*.24+i)+w)%w;
            float y=675-((i*139.23f+time*(3+i%9))%620);
            float flicker=.35f+.23f*(float)sin(time*.9+i*5);
            ember(a,x,y,1.2f+(i%4)*.54f,flicker);
        }
    }
    private void chain(AstralCanvas a,float x,float y,float u,float v,int state,boolean trace){
        float s=min(2,z());
        boolean known=state==KNOWN;
        if(known){
            a.line(x,y,u,v,13*s,0x10ed6115);
            a.line(x,y,u,v,8*s,0x25e67b25);
        }
        if(known||trace)a.line(x,y,u,v,7*s,trace?0x409b958d:0x2ebe521c);
        a.line(x,y,u,v,3.4f*s,known?0xff6e3d23:0xdd08090b);
        a.line(x,y,u,v,(known||trace?1.85f:1.42f)*s,trace?0xfff2e8ce:known?0xffe2a665:state==OPEN?0xff8d9193:0xff414348);
    }
    private void setting(AstralCanvas a,float x,float y,float r,int state,boolean marked,boolean ornate){
        boolean known=state==KNOWN,open=state==OPEN;
        int base=known?0xff7a3b1a:open?0xff5e605f:0xff323234;
        int light=known?0xffefb576:open?0xffbabbb9:0xff636362;
        if(known||open||marked){
            float pulse=.5f+.5f*(float)sin(time*1.6+x*.012+y*.007);
            if(known)a.disk(x,y,(2.55f+.36f*pulse)*r,alpha(0xe06510,.34f+.18f*pulse),0x00c04206);
            int halo=marked?0xa6fffff0:known?0xc3e4812a:0x545d6065;
            a.disk(x,y,r*2.06f,halo,halo&0xffffff);
        }
        if(marked){
            a.disk(x,y,r*1.27f,0xffe4dbcc,0xffe9dbc1);
            a.disk(x,y,r*1.19f,0xff242220,0xff242220);
        }
        a.disk(x,y,r*1.07f,0xff050c13,0xff050c13);
        a.disk(x,y,r,base,light);
        a.disk(x,y,r*.90f,base,base);
        a.disk(x,y,r*.825f,0xff15100e,0xff060912);
        if(ornate||marked){
            int accent=marked?0xffffffff:light;
            a.star(x,y-r,r*.39f,accent);a.star(x,y+r,r*.39f,accent);
            a.star(x-r,y,r*.30f,accent);a.star(x+r,y,r*.30f,accent);
        }
    }
    private boolean visible(int n){
        float pad=NODES[n].r()*z()*2;
        return xx[n]>-pad&&xx[n]<w+pad&&yy[n]>70-pad&&yy[n]<650+pad;
    }
    private void graph(GuiGraphics g,AstralCanvas a){
        float z=z(),x=cx(),y=cy();
        int highlight=hover<0?selected:hover;
        a.begin();
        atmosphere(a);
        a.disk(x,y,85*z,0x87d58028,0x00b36325);
        seal(a,x,y,44*z,true);
        for(int r:new int[]{53,110,175,265,372,381,390}){
            a.orbit(x,y,r*z*STRETCH,r*z,r==381?1.7f:1, r>=372?0xa6766757:0x44717275);
        }
        for(int i=0;i<180;i++){
            double theta=i*PI/90;
            float dx=STRETCH*z*(float)cos(theta),dy=z*(float)sin(theta);
            float r=i%5==0?372:377;
            a.line(x+r*dx,y+r*dy,x+386*dx,y+386*dy,1,0xa597806a);
            if(i%15==0)a.star(x+381*dx,y+381*dy,8*z,GOLD);
        }
        for(int n=0;n<NODES.length;n++){
            xx[n]=x+NODES[n].x()*z;yy[n]=y+NODES[n].y()*z;
        }
        for(int n=0;n<54;n+=9)chain(a,x,y,xx[n],yy[n],states[n],n==highlight);
        for(var e:EDGES){
            int b=e.from(),c=e.to();
            if(!visible(b)&&!visible(c))continue;
            chain(a,xx[b],yy[b],xx[c],yy[c],states[c],b==highlight||c==highlight);
            if(states[c]==KNOWN)flowing(a,b,c);
        }
        for(int n=0;n<NODES.length;n++)if(visible(n)){
            float radius=NODES[n].r()*z;
            if(n==selected)seal(a,xx[n],yy[n],radius*1.58f,states[n]==KNOWN);
            if(n==prepared){
                a.orbit(xx[n],yy[n],radius*1.43f,radius*1.43f,2,IVORY);
                ember(a,xx[n],yy[n]-radius*1.43f,5,1);
            }
            reveal(a,n,xx[n],yy[n],radius);
            setting(a,xx[n],yy[n],NODES[n].r()*z,states[n],n==selected||n==hover,
                n>=Paths.CROWN?NODES[n].r()>9:n>=Paths.HYBRID||n%9==0||n%9==8);
        }
        a.end();
        int d=round(121*z);
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        g.blit(TREE,round(x-d*.5f),round(y-d*.5f),d,d,0,0,640,640,640,640);
        a.beginIcons(z<1.55f);
        for(int n=0;n<NODES.length;n++)if(visible(n)){
            int tint=n==hover||n==selected?0xfff6ede0:states[n]==KNOWN?0xfff2c89d:states[n]==OPEN?0xffd9d7cf:0xff8f8d89;
            a.icon(n,xx[n],yy[n],NODES[n].r()*z*.79f,tint);
        }
        a.end();
        if(!magic)branchArt(g,a);
        float f=fit();
        a.begin();
        for(int i=0;i<6;i++){
            var p=LABELS[i];float u=x+p.x()*z,v=y+p.y()*z;
            if(u< -82||u>w+82||v<47||v>670)continue;
            a.panel(u,v,137*f,29*f,12*f,labelHit(i)?IVORY:BRASS,0xf40b0b0b);
            a.star(u-64*f,v,6*f,GOLD);a.star(u+64*f,v,6*f,GOLD);
        }
        a.end();
        for(int i=0;i<6;i++){
            var p=LABELS[i];float u=x+p.x()*z,v=y+p.y()*z;
            if(u> -82&&u<w+82&&v>47&&v<670)
                text(g,magic?Lore.SCHOOLS.get(i).title():Paths.ALL.get(i).title(),u,v-1,108*f,17*f,labelHit(i)?IVORY:GOLD);
        }
    }
    private void crown(AstralCanvas a,float x,float y,float half){
        for(int sign:new int[]{-1,1}){
            a.line(x+sign*7,y,x+sign*half,y,1,BRASS);
            a.line(x+sign*11,y-4,x+sign*half*.6f,y-2,1,0x99c6964e);
            a.star(x+sign*half,y,4,GOLD);
        }
        a.star(x,y,8,GOLD);
    }
    private void bars(GuiGraphics g,AstralCanvas a){
        float mid=w/2;
        a.begin();
        a.panel(mid,34,w+6,72,0,BRASS,0xff0b0b0c);
        a.panel(mid,686,w+6,72,0,BRASS,0xff0b0b0c);
        a.line(0,65,w,65,1,0x65675a4d);
        a.line(0,655,w,655,1,0x65675a4d);
        for(int side:new int[]{-1,1}){
            float l=mid+side*145,r=mid+side*min(340,w*.22f);
            for(int j=0;j<2;j++){
                float ox=side<0?3:w-3,oy=j==0?73:647;
                float dx=-side,dy=j==0?1:-1;
                a.line(ox,oy,ox+dx*115,oy,1,GOLD);
                a.line(ox,oy,ox,oy+dy*107,1,GOLD);
                for(int q=0;q<3;q++){
                    float t=9+q*4;
                    a.line(ox+dx*t,oy+dy*2,ox+dx*t,oy+dy*39,1,BRASS);
                    a.line(ox+dx*2,oy+dy*t,ox+dx*39,oy+dy*t,1,BRASS);
                    a.line(ox+dx*t,oy+dy*39,ox+dx*39,oy+dy*t,1,BRASS);
                }
                a.star(ox+dx*31,oy+dy*31,9,GOLD);
                a.star(ox+dx*48,oy+dy*9,5,GOLD);
                a.star(ox+dx*9,oy+dy*48,5,GOLD);
            }
            a.line(l,34,r,34,1.1f,BRASS);
            for(int j:new int[]{-1,1}){
                a.line(l+side*13,34,l+side*39,34+j*6,1,GOLD);
                a.line(l+side*39,34+j*6,r,34,1,BRASS);
                a.line(l+side*29,34,l+side*39,34+j*6,1,BRASS);
            }
            a.star(l+side*39,34,7,GOLD);
            a.star(l,34,8,GOLD);a.star(l+side*12,34,4,GOLD);a.star(r,34,4,BRASS);
            if(talent>=0)continue;
            float pos=mid+side*86;
            a.panel(pos,685,38,38,9,over(pos,685,40,40)?IVORY:BRASS,0xff1b1917);
            a.line(pos-8,685,pos+8,685,2,GOLD);
            if(side>0)a.line(pos,677,pos,693,2,GOLD);
        }
        a.disk(42,35,52,0x85cc7225,0x00be6411);
        a.panel(42,35,48,48,15,GOLD,0xff191716);
        a.star(42,11,6,IVORY);
        for(int sign:new int[]{-1,1}){
            float x=mid+sign*145;
            ember(a,x,34,7,.86f);
            for(int j=0;j<3;j++){
                float u=x+sign*(36+j*18);
                a.star(u,34,j==0?6:3,j==0?IVORY:BRASS);
            }
        }
        a.panel(w-41,35,37,37,10,BRASS,over(w-41,35,40,40)?0xff39221b:0xff111110);
        a.line(w-48,28,w-34,42,2,GOLD);a.line(w-48,42,w-34,28,2,GOLD);
        a.panel(mid,685,122,38,8,over(mid,685,124,40)?GOLD:BRASS,0xff1b1917);
        a.end();
        text(g,getTitle().getString(),mid,33,min(w*.3f,255),34,IVORY);
        text(g,String.valueOf(talent<0?points:Mastery.free(progress(8),progress(10))),42,34,37,22,SILVER);
        text(g,magic?"Общие очки":talent>=0?"Очки специализации":"Очки навыков",160,33,170,17,GOLD);
        if(talent>=0){
            text(g,"Изучено   "+Integer.bitCount(progress(10))+" / 15",w-165,22,165,17,GOLD);
            text(g,"Специализация",w-165,46,165,14,FAINT);
        }else{
        text(g,"Изучено  "+mastered+" / "+(magic?Lore.SIZE:Paths.HERO_MAX),w-165,22,165,17,GOLD);
        text(g,magic?"90 чар · 270 усилений":"Всего навыков · "+NODES.length,w-165,46,165,13,FAINT);
        }
        text(g,"Обзор",mid,684,98,19,IVORY);
        if(talent>=0){
            text(g,"Стрелки · выбор     Enter · изучить",w/4,684,w/2-130,16,SILVER);
        }else if(w>1040){
            a.begin();
            setting(a,32,685,8,KNOWN,false,false);setting(a,167,685,8,OPEN,false,false);
            setting(a,305,685,8,LOCKED,false,false);a.end();
            text(g,"Изучено",93,684,95,16,GOLD);
            text(g,"Доступно",230,684,96,16,SILVER);
            text(g,"Закрыто",366,684,95,16,FAINT);
            if(magic&&prepared>=0){
                text(g,"R  ·  "+Lore.name(prepared),w-208,674,min(w/2-126,375),17,IVORY);
                String key=TreeKeys.SWAP.getTranslatedKeyMessage().getString();
                text(g,previous<0?"Подготовлено":key+"  ·  "+Lore.name(previous),w-208,697,min(w/2-126,375),14,GOLD);
            }else if(magic)text(g,"Колесо · масштаб     ЛКМ · перетащить",w-208,684,min(w/2-126,375),16,FAINT);
        }else{
            text(g,"Колесо · масштаб",w/4-45,684,w/2-134,16,FAINT);
            if(magic)text(g,"ЛКМ · перетащить",w*.75f+45,684,w/2-134,16,FAINT);
        }
        if(!magic){
            float span=w/2-143,u=w-span/2-15;
            a.begin();a.panel(u,685,span,43,10,GOLD,over(u,685,span,43)?0xff4c3222:0xff231b17);a.end();
            String label=active<0?"Выбрать класс":Careers.specs.get(active).role().name()+"  ·  "+Careers.specs.get(active).name();
            text(g,TreeKeys.CAREER.getTranslatedKeyMessage().getString()+"   /   "+label+"   ›",u,684,span-20,18,GOLD);
        }
    }
    private String bonus(int n){
        var node=Paths.NODES.get(n);
        int slot=switch(node.effect()){case BARGAIN->2;case RUMOR->3;case LOCK->4;default->-1;};
        double sum=0;
        if(slot>0)sum=value(slot);
        else for(int i=0;i<NODES.length;i++){
            var other=Paths.NODES.get(i);
            if(states[i]==KNOWN&&other.effect()==node.effect())sum+=other.amount();
        }
        return (slot>0?"D20 ":"От путей ")+node.format(sum)+(states[n]==KNOWN?"":"  →  "+node.format(sum+node.amount()));
    }
    private void details(GuiGraphics g,AstralCanvas a){
        int n=selected,state=states[n],cost=price(n);
        float x=cardX(),b=card(),space=b-44;
        boolean known=state==KNOWN;
        a.begin();
        a.panel(x,360,b+6,542,23,0xff080708,0xe0080808);
        a.panel(x,360,b,536,21,GOLD,0xfb0f0e0d);
        a.panel(x,360,b-12,524,19,0xff4a433a,0xf3111112);
        a.disk(x,238,133,0x377b6049,0x007b6049);
        crown(a,x,153,space*.41f);crown(a,x,425,space*.41f);
        float close=x+b/2-23;
        a.line(close-5,114,close+5,124,1.7f,GOLD);
        a.line(close-5,124,close+5,114,1.7f,GOLD);
        seal(a,x,236,69,state==KNOWN);
        for(int sign:new int[]{-1,1}){
            float left=x+sign*72,end=x+sign*(space*.5f-6);
            a.line(left,236,end,236,1.1f,BRASS);
            a.star(end,236,6,GOLD);
            for(int k=0;k<3;k++){
                float u=left+sign*k*7;
                a.line(u,228,u+sign*9,236,1,BRASS);
                a.line(u,244,u+sign*9,236,1,BRASS);
            }
        }
        reveal(a,n,x,236,46);
        setting(a,x,236,48,state,false,true);
        a.panel(x,554,space,46,11,canBuy()?GOLD:0xff534839,canBuy()?
            (over(x,554,space,46)?0xff613d26:0xff392418):0xff191718);
        a.end();
        a.beginIcons(false);a.icon(n,x,236,38,0xfffff6e6);a.end();
        if(magic){magicDetails(g,n,x,space);return;}
        var node=Paths.NODES.get(n);
        String type=n>=Paths.CONCORD?"Союз":n>=Paths.MASTERY?"Мастерство":n>=Paths.CROWN?"Вершина":
            n>=Paths.HYBRID?"Союз":n<Paths.SPECIAL?"Основа":Paths.ALL.get((n-Paths.SPECIAL)/18).title();
        text(g,type+"  ·  "+DestinyMap.title(n),x,129,space-27,17,GOLD);
        text(g,node.name(),x,327,space,26,IVORY);
        caption(g,node.description(),x,363,space,15,0xffc2b7a4);
        text(g,bonus(n),x,396,space,20,SILVER);
        String req=known?"Умение действует":state==OPEN?"Доступно для изучения":Paths.missing(n,i->states[i]==KNOWN);
        if(!known&&state==OPEN&&Paths.decision(n))
            req="Навсегда закроется · "+DestinyMap.title(Paths.opposite(n));
        caption(g,req,x,458,space,15,confirming?0xffffa87d:IVORY);
        text(g,known?"Осталось очков · "+points:free()?"Творческий режим":"Цена "+cost+" очк.    ·    У вас "+points,x,497,space,17,GOLD);
        String button=known?"Изучено":state!=OPEN?"Закрыто":!canBuy()?"Не хватает очков":
            confirming?"Подтвердить":Paths.decision(n)?"Выбрать путь":"Изучить";
        text(g,button,x,553,space-14,21,canBuy()?IVORY:known?GOLD:FAINT);
        text(g,confirming?"Отмена":"ПКМ · назад",x,598,space,15,confirming?GOLD:FAINT);
    }
    private int missing(int n){
        for(int p:Lore.parents(n))if(states[p]!=KNOWN)return p;
        return -1;
    }
    private void follow(){
        int p=missing(selected);
        if(p>=0)focus(p);
        else if(Lore.art(selected)==null&&Lore.source(selected)!=null)focus(Lore.node(Lore.source(selected)));
    }
    private static String seconds(int ticks){
        int fraction=ticks%20*5;
        if(fraction==0)return ticks/20+" с";
        return ticks/20+","+(fraction<10?"0":"")+(fraction%10==0?fraction/10:fraction)+" с";
    }
    private Council.Plan prediction(Lore.Art a){
        boolean low=minecraft.player!=null&&minecraft.player.getHealth()<=minecraft.player.getMaxHealth()/2;
        return Council.plan(learned,a,s->value(2+s),low,value(35));
    }
    private static String signed(int n){return n<0?""+n:"+"+n;}
    private String spellInfo(Lore.Art a){
        var v=prediction(a);
        return "D20 "+signed(v.bonus())+" / "+a.dc+" · "+v.chance()+"% · Откат "+seconds(v.cooldown())+
            (v.duration()==0?"":" · "+seconds(v.duration()));
    }
    private String breakdown(Lore.Art a){
        var v=prediction(a);int s=v.school();
        int taint=value(2+s)-value(10+s)-value(16+s)-value(22+s)-value(28+s);
        return "Основа "+value(10+s)+" · Черта "+signed(value(16+s))+" · Путь "+signed(value(22+s))+
            " · Предмет "+signed(value(28+s))+" · Порча "+signed(taint)+" · Руны "+signed(v.bonus()-value(2+s));
    }
    private String reserve(Lore.Art a){
        var v=prediction(a);
        var times=menu.getSlot(36).getItem().getHoverName().getString().split(",");
        int wait=0;
        if(a.ordinal()<times.length)try{wait=Integer.parseInt(times[a.ordinal()]);}catch(NumberFormatException ignored){}
        return "Средоточие "+value(34)+"/100 · Расход "+v.cost()+
            (wait>0?" · Ждать "+seconds(wait):value(34)<v.cost()?" · Не хватает":a.targeted?" · Цель до 24 м":"");
    }
    private void magicDetails(GuiGraphics g,int n,float x,float space){
        boolean known=states[n]==KNOWN,active=Lore.art(n)!=null;
        int p=missing(n),s=Lore.school(n),other=Lore.partner(n);
        var art=Lore.source(n);
        String school=Lore.SCHOOLS.get(s).title()+(other<0?"":" + "+Lore.SCHOOLS.get(other).title());
        text(g,(active?"Чары":"Усиление")+"  ·  "+Lore.title(n),x,129,space-27,17,GOLD);
        text(g,Lore.name(n),x,325,space,25,IVORY);
        caption(g,Lore.description(n),x,360,space,15,0xffd2c6b4);
        text(g,active?spellInfo(art):school,x,400,space,17,SILVER);
        if(active){
            text(g,breakdown(art),x,416,space,14,IVORY);
            text(g,reserve(art),x,433,space,15,value(34)<prediction(art).cost()?0xffff9675:GOLD);
        }
        String req=p>=0?"Нужно › "+Lore.name(p):!active&&art!=null?"К чарам › "+art.title:
            n==prepared?"Подготовлено  ·  "+school:active?school:known?"Усиление действует":"Доступно для изучения";
        caption(g,req,x,active?464:456,space,16,p>=0||!active&&art!=null?GOLD:IVORY);
        text(g,known?"Осталось очков · "+points:free()?"Творческий режим":"Цена "+price(n)+" очк.    ·    У вас "+points,x,496,space,17,GOLD);
        String action=known?(active?(prepared==n?"Подготовлено":"Подготовить"):"Изучено"):
            states[n]!=OPEN?"Закрыто":!canBuy()?"Не хватает очков":active?"Изучить и подготовить":"Изучить";
        text(g,action,x,553,space-14,20,canBuy()?IVORY:known?GOLD:FAINT);
        text(g,known&&active&&Lore.echo(learned,art)?"Эхо · "+art.weave.echo().label+" на 6 с":active?"Левая рука · "+Council.FOCUS[prediction(art).school()]:"ПКМ · назад",x,598,space,15,FAINT);
    }
    private void tooltip(GuiGraphics g,AstralCanvas a){
        int n=hover;
        float x=clamp(mx+136,128f,w-128),y=clamp(my-55,124f,596f);
        if(x<mx+115||selected>=0&&x+125>w-card()-22)x=mx-136;
        x=max(128,x);
        a.begin();a.panel(x,y,248,108,12,BRASS,0xf9100f0e);a.end();
        text(g,magic?Lore.title(n):DestinyMap.title(n),x,y-26,218,14,GOLD);
        text(g,magic?Lore.name(n):Paths.NODES.get(n).name(),x,y-3,218,19,IVORY);
        caption(g,magic?Lore.description(n):Paths.NODES.get(n).description(),x,y+24,222,13,SILVER);
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float delta){

        time=animate?(net.minecraft.Util.getMillis()-opened)*.001f:0;
        sync();pos(mouseX,mouseY);hot=dragging?-1:branchHit();hover=dragging||hot>=0?-1:hit();
        g.blit(SKY,0,0,width,height,0,0,1920,1080,1920,1080);
        g.pose().pushPose();g.pose().scale(scale,scale,1);
        AstralCanvas a=new AstralCanvas(g,magic);
        g.enableScissor(0,round(70*scale),width,round(650*scale));
        if(talent<0)graph(g,a);
        g.disableScissor();
        bars(g,a);
        if(talent>=0)talentView(g,a);else if(path>=0)branchCard(g,a);
        if(hot>=0&&path<0&&selected<0){
            var spec=Careers.specs.get(hot);
            float u=clamp(mx+130,128f,w-128),v=clamp(my-53,122f,598f);
            a.begin();a.panel(u,v,241,83,10,BRASS,0xfa100e0c);a.end();
            text(g,spec.role().name()+" · "+spec.name(),u,v-17,217,18,GOLD);
            text(g,spec.trait().text,u,v+6,217,15,IVORY);
            text(g,spec.gift().text,u,v+25,217,13,SILVER);
        }
        if(selected>=0)details(g,a);
        if(talent<0&&hover>=0&&hover!=selected)tooltip(g,a);
        g.pose().popPose();
    }
    private static final int[] EMBLEMS={358,17,186,71,332,325,41,285,331,179,252,197,24,89,356,93,354,60};
    private int path=-1,active=-1,hot=-1;
    private boolean jump;
    private int member(int role){
        if(active>=0&&PARENT[active]==role)return active;
        for(int i=0;i<PARENT.length;i++)if(PARENT[i]==role)return i;
        throw new IllegalArgumentException();
    }
    private void showPath(int id){
        dismiss();path=id;
        var p=ROLES[PARENT[id]];
        zoom=1.52f/(.53f*fit());
        panX=-p.x()*z()-card()/2;panY=-p.y()*z();
    }
    private int near(Point[] points){
        int match=-1;float best=Float.MAX_VALUE;
        for(int i=0;i<points.length;i++){
            var p=points[i];
            float d=(float)hypot(mx-cx()-p.x()*z(),my-cy()-p.y()*z());
            if(d<best&&d<=max(10,p.r()*z()+3)){best=d;match=i;}
        }
        return match;
    }
    private int branchHit(){
        if(magic||inCard()||my<74||my>648)return -1;
        int n=near(ROLES);
        return n>=0?member(n):near(SPECS);
    }
    private void branchArt(GuiGraphics g,AstralCanvas a){
        var v=z();
        a.begin();
        for(int i=0;i<ROLES.length;i++){
            int n=ANCHORS[i];
            var p=ROLES[i];float x=cx()+p.x()*v,y=cy()+p.y()*v;
            boolean own=active>=0&&PARENT[active]==i;
            boolean mark=hot>=0&&PARENT[hot]==i||path>=0&&PARENT[path]==i;
            chain(a,xx[n],yy[n],x,y,own?KNOWN:OPEN,mark);
            for(int k=0;k<SPECS.length;k++)if(PARENT[k]==i){
                var q=SPECS[k];float u=cx()+q.x()*v,b=cy()+q.y()*v;
                chain(a,x,y,u,b,k==active?KNOWN:OPEN,k==path||k==hot);
                setting(a,u,b,q.r()*v,k==active?KNOWN:OPEN,k==hot||k==path,false);
                if(k==active)seal(a,u,b,18*v,true);
            }
            setting(a,x,y,p.r()*v,own?KNOWN:OPEN,mark,true);
            if(own||mark)seal(a,x,y,31*v,own);
        }
        a.end();a.beginIcons(v<1.4);
        for(int i=0;i<ROLES.length;i++){
            var p=ROLES[i];a.icon(EMBLEMS[i],cx()+p.x()*v,cy()+p.y()*v,19*v,active>=0&&PARENT[active]==i?0xffffce83:IVORY);
        }
        for(int i=0;i<SPECS.length;i++){
            var p=SPECS[i];a.icon(200+i,cx()+p.x()*v,cy()+p.y()*v,10*v,i==active?0xffffd88d:IVORY);
        }
        a.end();
        for(int i=0;i<ROLES.length;i++){
            var p=ROLES[i];
            float x=cx()+p.x()*v,y=cy()+p.y()*v;
            float f=min(1.25f,v*1.6f);
            text(g,Careers.roles.get(i).name(),x,y+30*v+6*f,102*f,16*f,active>=0&&PARENT[active]==i?0xffffce83:IVORY);
        }
        if(v>=1.1f)for(int i=0;i<SPECS.length;i++){
            var q=SPECS[i];
            if(path>=0&&PARENT[i]==PARENT[path]&&abs(q.x())>600){
                int dir=q.x()>0?1:-1;
                text(g,Careers.specs.get(i).name(),cx()+q.x()*v+dir*103,cy()+q.y()*v,150,15,i==active?GOLD:IVORY);
            }
        }
    }
    private void choosePath(){
        if(path<0||path==active||value(7)>0||value(9)==0||minecraft.gameMode==null||minecraft.player.containerMenu!=menu)return;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId,NODES.length+path);
    }
    private void branchCard(GuiGraphics g,AstralCanvas a){
        int id=PARENT[path];
        var s=Careers.specs.get(path);var r=s.role();
        int school=Careers.school(r),count=0;
        for(int n=school*9;n<school*9+9;n++)if(states[n]==KNOWN)count++;
        String xp=menu.getSlot(8).getItem().getHoverName().getString();
        int score=xp.length()==SPECS.length?xp.charAt(path)-256:0;
        float x=cardX(),space=card()-44;
        boolean own=active==path;
        a.begin();a.panel(x,360,card(),540,15,GOLD,0xfc0e0e12);
        a.panel(x,554,space,42,8,own?GOLD:BRASS,over(x,554,space,42)?0xff563322:0xff261e18);
        a.panel(x,600,space,36,6,GOLD,over(x,600,space,36)?0xff704225:0xff352317);
        a.panel(x,492,space,43,7,BRASS,over(x,492,space,43)?0xff303237:0xff1c1c21);
        int b=0;
        for(int i=0;i<SPECS.length;i++)if(PARENT[i]==id){
            float u=x+(b%2==0?-.255f:.255f)*space,y=181+b/2*39;
            a.panel(u,y,space*.49f,34,6,path==i?GOLD:BRASS,over(u,y,space*.49f,34)||path==i?0xff483320:0xff1b1918);
            b++;
        }
        a.end();
        text(g,"‹",x-space/2+6,121,20,28,GOLD);text(g,"›",x+space/2-34,121,20,28,GOLD);
        text(g,"×",x+space/2,120,20,23,IVORY);
        text(g,r.name(),x-12,120,space-100,26,IVORY);
        text(g,"Специализация   ·   "+s.name(),x,148,space,16,GOLD);
        b=0;
        for(int i=0;i<SPECS.length;i++)if(PARENT[i]==id){
            text(g,Careers.specs.get(i).name(),x+(b%2==0?-.255f:.255f)*space,181+b/2*39,space*.45f,15,i==active?0xff97e2ba:IVORY);b++;
        }
        text(g,"Мастерство "+Careers.rank(score)+"   ·   "+score+" / 160",x,257,space,17,GOLD);
        text(g,s.trait().text,x,282,space,16,IVORY);
        text(g,s.gift().text,x,303,space,15,SILVER);
        text(g,TreeKeys.INVOKE.getTranslatedKeyMessage().getString()+"  ·  "+r.skill()+"   /   "+(trained(Mastery.Perk.COST)?12:15)+" сил",x,338,space,19,GOLD);
        caption(g,r.detail(),x,366,space,15,IVORY);
        text(g,TreeKeys.ULTIMATE.getTranslatedKeyMessage().getString()+"  ·  "+r.ultimate()+"   /   "+(trained(Mastery.Perk.RESERVE)?20:25)+" сил",x,402,space,19,GOLD);
        text(g,r.extra(),x,427,space,16,IVORY);
        text(g,r.resource()+"   "+(own?value(6):0)+" / 100",x,451,space,15,SILVER);
        text(g,Paths.ALL.get(school).title()+"   "+count+"/9   ·   +"+count/3+" к заряду  ›",x,491,space-12,16,GOLD);
        text(g,own?"Активная специализация":value(9)==0?"Выберите происхождение":value(7)>0?"Смена через "+value(7)+" с":"Принять путь",x,553,space-12,19,IVORY);
        text(g,"Навыки  "+Integer.bitCount(progress(10))+"/15    ·    Очки  "+Mastery.free(score,progress(10))+"   ›",x,600,space-10,17,GOLD);
    }
    private void branchClick(){
        float x=cardX(),space=card()-44;
        if(over(x+space/2,120,30,34)){dismiss();return;}
        int role=PARENT[path];
        if(over(x-space/2+6,121,38,36)){showPath(member(floorMod(role-1,ROLES.length)));return;}
        if(over(x+space/2-34,121,32,36)){showPath(member((role+1)%ROLES.length));return;}
        if(over(x,600,space,36)){talents();return;}
        if(over(x,554,space,43)){choosePath();return;}
        if(over(x,492,space,43)){focus(Careers.school(Careers.roles.get(role))*9);return;}
        int b=0;
        for(int i=0;i<SPECS.length;i++)if(PARENT[i]==role){
            if(over(x+(b%2==0?-.255f:.255f)*space,181+b/2*39,space*.49f,34)){path=i;return;}
            b++;
        }
    }
    private int talent=-1;
    private int progress(int slot){
        var v=menu.getSlot(slot).getItem().getHoverName().getString();
        return v.length()==SPECS.length?v.charAt(path)-256:0;
    }
    private boolean trained(Mastery.Perk perk){
        int n=Mastery.of(Careers.specs.get(path).key()).indexOf(perk);
        return n>=0&&(progress(10)&(1<<n))!=0;
    }
    private void talents(){
        int mask=progress(10);talent=0;
        for(int i=0;i<15;i++)if(Mastery.available(i,mask)){talent=i;break;}
    }
    private boolean canTrain(){
        return path==active&&value(9)==1&&Mastery.free(progress(8),progress(10))>0&&Mastery.available(talent,progress(10));
    }
    private void train(){
        if(!canTrain()||minecraft.gameMode==null||minecraft.player.containerMenu!=menu)return;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId,Mastery.start()+path*15+talent);
    }
    private float laneW(){return (w-card()-84)/3;}
    private float nodeX(int i){return 34+(i/5+.5f)*laneW();}
    private float nodeY(int i){return 207+i%5*85;}
    private int perkHit(){
        for(int i=0;i<15;i++)if(over(nodeX(i),nodeY(i)+8,laneW()-6,80))return i;
        return -1;
    }
    private void talentClick(){
        int n=perkHit();
        if(n>=0)talent=n;
        else if(over(cardX(),554,card()-44,45))train();
        else if(over(cardX(),600,card()-24,36)||over(cardX()+card()/2-22,120,36,36))talent=-1;
    }
    private void talentView(GuiGraphics g,AstralCanvas a){
        int xp=progress(8),mask=progress(10),available=Mastery.free(xp,mask),hovered=perkHit();
        var s=Careers.specs.get(path);
        var list=Mastery.of(s.key());
        float x=cardX(),space=card()-44,mid=34+laneW()*1.5f;
        boolean known=(mask&(1<<talent))!=0,ready=Mastery.available(talent,mask);
        a.begin();
        a.panel(mid,360,laneW()*3+14,540,16,BRASS,0xff090b10);
        a.panel(x,360,card(),540,15,GOLD,0xfc0e0e12);
        a.panel(x,554,space,42,8,canTrain()?GOLD:BRASS,canTrain()?over(x,554,space,42)?0xff794024:0xff492818:0xff19191a);
        for(int i=0;i<15;i++){
            int state=(mask&(1<<i))!=0?KNOWN:Mastery.available(i,mask)?OPEN:LOCKED;
            float u=nodeX(i),v=nodeY(i);
            if(i%5>0)chain(a,u,v-40,u,v-21,state,talent==i);
            else a.line(u,167,u,192,1,BRASS);
            setting(a,u,v,21,state,talent==i||hovered==i,i%5==4);
            if(talent==i)seal(a,u,v,28,state==KNOWN);
        }
        a.disk(x,229,86,0x70cf7733,0x00b56830);seal(a,x,229,63,known);
        setting(a,x,229,51,known?KNOWN:OPEN,true,true);
        a.end();
        a.beginRunes();
        var rune=Inscriptions.at(s.key(),talent);
        for(int i=0;i<15;i++)a.rune(Inscriptions.at(s.key(),i).tile(),nodeX(i),nodeY(i),17,
            (mask&(1<<i))!=0?0xffffce89:i==talent||i==hovered||Mastery.available(i,mask)?IVORY:0xff807a74);
        a.rune(rune.tile(),x,229,41,IVORY);a.end();
        text(g,s.role().name()+"   /   "+s.name(),mid,118,laneW()*3-32,26,IVORY);
        for(int i=0;i<3;i++)text(g,Mastery.LANES[i],nodeX(i*5),155,laneW()-8,18,GOLD);
        for(int i=0;i<15;i++)text(g,Inscriptions.at(s.key(),i).name(),nodeX(i),nodeY(i)+35,laneW()-10,16,
            (mask&(1<<i))!=0||i==talent?GOLD:IVORY);

        text(g,"×",x+card()/2-22,120,22,23,IVORY);
        text(g,Mastery.LANES[talent/5]+"   ·   "+(talent%5+1)+" / 5",x,126,space-34,18,GOLD);
        text(g,rune.name(),x,309,space,22,IVORY);
        caption(g,list.get(talent).desc,x,340,space,15,SILVER);
        caption(g,rune.when(),x,374,space,15,GOLD);
        caption(g,rune.result(),x,406,space,16,IVORY);
        text(g,"Мастерство  "+xp+" / 160",x,438,space,15,IVORY);
        text(g,"Очки специализации   ·   "+available,x,457,space,15,GOLD);
        text(g,xp>=160?"Высшее мастерство":"Следующее очко при "+Mastery.next(xp)+" мастерства",x,478,space,14,SILVER);
        text(g,known?"Откат 12 с  ·  Общая пауза 2 с":!ready?"Нужно  ·  "+Inscriptions.at(s.key(),talent-1).name():"Цена  ·  1 очко специализации",x,507,space,16,GOLD);
        text(g,known?"Изучено":path!=active?"Сначала выберите путь":!ready?"Закрыто":!canTrain()?"Нет очков":"Изучить",x,553,space-12,19,canTrain()?IVORY:FAINT);
        text(g,"‹   Назад к специализации",x,600,space,17,over(x,600,space,36)?IVORY:GOLD);
    }
}
