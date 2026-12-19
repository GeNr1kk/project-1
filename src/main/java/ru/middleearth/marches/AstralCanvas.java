package ru.middleearth.marches;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import static java.lang.Math.*;

/** One gradient mesh for the orbits, trails and settings, then one portrait batch per sheet. */
final class AstralCanvas {
    private final GuiGraphics g;
    private final Matrix4f matrix;
    private BufferBuilder out;
    private static final SkillIcons ICONS=SkillIcons.load();
    private static final ResourceLocation FULL=ResourceLocation.parse("marches:textures/gui/destiny/skills.png");
    private static final ResourceLocation SMALL=ResourceLocation.parse("marches:textures/gui/destiny/skills_small.png");
    private static final SkillIcons SPELLS=SkillIcons.load(true);
    private static final ResourceLocation MAGIC=ResourceLocation.parse("marches:textures/gui/destiny/magic.png");
    private static final ResourceLocation MINI=ResourceLocation.parse("marches:textures/gui/destiny/magic_small.png");
    private final boolean magic;
    private static final ResourceLocation RUNES=ResourceLocation.parse("marches:textures/gui/destiny/inscriptions.png");
    private float inset;
    void beginRunes(){begin(RUNES);inset=.49f;}
    private static final int STEPS=32;
    private static final float[] C=new float[STEPS+1],S=new float[STEPS+1];
    static {
        for(int i=0;i<=STEPS;i++){
            C[i]=(float)cos(i*2*PI/STEPS);S[i]=(float)sin(i*2*PI/STEPS);
        }
    }
    AstralCanvas(GuiGraphics g,boolean magic){this.magic=magic;this.g=g;matrix=g.pose().last().pose();}
    void begin(){begin(null);}
    void beginIcons(boolean small){begin(magic?(small?MINI:MAGIC):(small?SMALL:FULL));}
    private void begin(ResourceLocation texture){
        g.flush();
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.disableCull();
        if(texture==null){
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            out=Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
        }else{
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderTexture(0,texture);
            // Inset by half a source pixel to keep bilinear sampling inside each tile.
            inset=texture==SMALL||texture==MINI?.475f:.495f;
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
    void icon(int n,float x,float y,float r,int col){
        int tile=(magic?SPELLS:ICONS).tile(n);
        engraving(tile,x,y,r,col,SkillIcons.COLS,SkillIcons.ROWS);
    }
    void rune(int tile,float x,float y,float r,int col){engraving(tile,x,y,r,col,32,30);}
    private void engraving(int tile,float x,float y,float r,int col,int cols,int rows){
        float u=(tile%cols+.5f)/cols;
        float v=(tile/cols+.5f)/rows;
        for(int i=0;i<STEPS;i++){
            out.addVertex(matrix,x,y,0).setUv(u,v).setColor(col);
            for(int j=i;j<=i+1;j++){
                out.addVertex(matrix,x+C[j]*r,y+S[j]*r,0).setUv(u+C[j]*inset/cols,v+S[j]*inset/rows).setColor(col);
            }
        }
    }
}
