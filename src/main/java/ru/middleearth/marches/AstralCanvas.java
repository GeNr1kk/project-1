package ru.middleearth.marches;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.server.packs.resources.ResourceManager;
import java.io.IOException;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import static java.lang.Math.*;

/** One gradient mesh for the orbits, trails and settings, then one portrait batch per sheet. */
final class AstralCanvas {
    private final GuiGraphics g;
    private final Matrix4f matrix;
    private BufferBuilder out;
    private static final ResourceLocation[] SHEETS=java.util.stream.Stream
        .of("rohan","gondor","ranger","erebor","burglar","dale")
        .map(id->ResourceLocation.parse("marches:textures/gui/paths/"+id+".png"))
        .toArray(ResourceLocation[]::new);
    // Keep the original paintings intact. Reload these monochrome views with the resource pack.
    private static final class Etching extends SimpleTexture {
        Etching(ResourceLocation sheet){super(sheet);}
        @Override protected TextureImage getTextureImage(ResourceManager resources){
            var texture=super.getTextureImage(resources);
            try{
                texture.getImage().applyToAllPixels(abgr->{
                    int luma=(54*(abgr&255)+183*(abgr>>8&255)+19*(abgr>>16&255))>>8;
                    int tone=min(255,12+luma*11/10);
                    return (abgr&0xff000000)|tone*0x010101;
                });
                return texture;
            }catch(IOException ex){
                texture.close();
                return new TextureImage(ex);
            }
        }
    }
    private static final ResourceLocation[] ETCHINGS=new ResourceLocation[SHEETS.length];
    private static ResourceLocation etching(int sheet){
        if(ETCHINGS[sheet]==null){
            var id=ResourceLocation.parse("marches:destiny/engraving_"+sheet);
            Minecraft.getInstance().getTextureManager().register(id,new Etching(SHEETS[sheet]));
            ETCHINGS[sheet]=id;
        }
        return ETCHINGS[sheet];
    }
    private static final int STEPS=32;
    private static final float[] C=new float[STEPS+1],S=new float[STEPS+1];
    static {
        for(int i=0;i<=STEPS;i++){
            C[i]=(float)cos(i*2*PI/STEPS);S[i]=(float)sin(i*2*PI/STEPS);
        }
    }
    AstralCanvas(GuiGraphics g){this.g=g;matrix=g.pose().last().pose();}
    void begin(){begin(-1);}
    void begin(int sheet){
        g.flush();
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.disableCull();
        if(sheet<0){
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            out=Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
        }else{
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0,etching(sheet));
            out=Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_TEX_COLOR);
        }
    }
    void end(){
        var mesh=out.build();
        if(mesh!=null)BufferUploader.drawWithShader(mesh);
        RenderSystem.enableCull();RenderSystem.disableBlend();
    }
    private void point(float x,float y,int col){out.addVertex(matrix,x,y,0).setColor(col);}
    void line(float x,float y,float a,float b,float width,int col){
        float dx=a-x,dy=b-y,k=width*.5f/max(.001f,(float)hypot(dx,dy));
        float u=-dy*k,v=dx*k;
        point(x+u,y+v,col);point(a+u,b+v,col);point(a-u,b-v,col);
        point(a-u,b-v,col);point(x-u,y-v,col);point(x+u,y+v,col);
    }
    void star(float x,float y,float r,int color){
        for(int j=0;j<4;j++){
            int k=j*8;
            point(x+C[k]*r,y+S[k]*r,color);
            point(x+C[k+4]*r*.37f,y+S[k+4]*r*.37f,color);
            point(x,y,color);
            point(x+C[k+4]*r*.37f,y+S[k+4]*r*.37f,color);
            point(x+C[k+8]*r,y+S[k+8]*r,color);
            point(x,y,color);
        }
    }
    void disk(float x,float y,float r,int center,int edge){
        for(int j=0;j<STEPS;j++){
            point(x,y,center);
            point(x+r*C[j],y+r*S[j],edge);
            point(x+r*C[j+1],y+r*S[j+1],edge);
        }
    }
    void orbit(float x,float y,float rx,float ry,float w,int col){
        float a=x+rx,b=y;
        for(int j=1;j<=192;j++){
            float u=x+rx*(float)cos(j*PI/96),v=y+ry*(float)sin(j*PI/96);
            line(a,b,u,v,w,col);a=u;b=v;
        }
    }
    void panel(float x,float y,float w,float h,float cut,int edge,int fill){
        for(int pass=0;pass<2;pass++){
            int col=pass==0?edge:fill;
            float a=w*.5f-pass*1.3f,b=h*.5f-pass*1.3f,c=cut-pass*.5f;
            float[] xx={-a+c,a-c,a,a,a-c,-a+c,-a,-a};
            float[] yy={-b,-b,-b+c,b-c,b,b,b-c,-b+c};
            for(int i=0;i<8;i++){
                point(x,y,col);point(x+xx[i],y+yy[i],col);point(x+xx[(i+1)%8],y+yy[(i+1)%8],col);
            }
        }
    }
    static int painting(int n){
        if(n>=Paths.CROWN){
            int origin=painting(Paths.trail(n).parent());
            return origin/9*9+(origin+1+n-Paths.start(n))%9;
        }
        if(n>=Paths.HYBRID){
            var pair=Paths.link(n);
            int tier=(n-Paths.HYBRID)%3;
            return (tier==1?pair.b():pair.a())*9+tier*4;
        }
        if(n>=Paths.SPECIAL)return (n-Paths.SPECIAL)/18*9+(n+3+3*((n-Paths.SPECIAL)/9%2))%9;
        return n;
    }
    void icon(int n,float x,float y,float r,int col){
        int tile=painting(n)%9;
        float u=(tile%3+.5f)/3,v=(tile/3+.5f)/3;
        for(int i=0;i<STEPS;i++){
            out.addVertex(matrix,x,y,0).setUv(u,v).setColor(col);
            for(int j=i;j<=i+1;j++){
                out.addVertex(matrix,x+C[j]*r,y+S[j]*r,0).setUv(u+C[j]*.157f,v+S[j]*.157f).setColor(col);
            }
        }
    }
}
