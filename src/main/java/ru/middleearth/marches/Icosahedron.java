package ru.middleearth.marches;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Vector3f;
import java.util.*;

final class Icosahedron {
    private static final Vector3f[] V=new Vector3f[12];
    private static final List<int[]> F=new ArrayList<>();
    static {
        float phi=(float)((1+Math.sqrt(5))/2);
        int n=0;
        for(int a:new int[]{-1,1})for(int b:new int[]{-1,1}){
            V[n++]=new Vector3f(0,a,b*phi);
            V[n++]=new Vector3f(a,b*phi,0);
            V[n++]=new Vector3f(b*phi,0,a);
        }
        for(int i=0;i<12;i++)for(int j=i+1;j<12;j++)for(int k=j+1;k<12;k++)
            if(V[i].distance(V[j])<2.01f&&V[j].distance(V[k])<2.01f&&V[k].distance(V[i])<2.01f)
                F.add(new int[]{i,j,k});
        for(var v:V)v.normalize();
    }
    static void draw(GuiGraphics g,int x,int y,int radius,float t,int face,boolean good){
        float spin=(1-t)*(1-t);
        Vector3f[] v=new Vector3f[12];
        for(int i=0;i<12;i++)v[i]=new Vector3f(V[i]).rotateY(.36486f+spin*11).rotateX(spin*7).rotateZ(1.5707963f).mul(radius);
        g.flush();
        var pose=g.pose().last().pose();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.disableCull();
        var out=Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES,DefaultVertexFormat.POSITION_COLOR);
        for(int[] f:F){
            var a=v[f[0]];var b=v[f[1]];var c=v[f[2]];
            var normal=new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).normalize();
            if(normal.dot(a)<0)normal.negate();
            if(normal.z<=0)continue;
            float shade=.5f+.5f*normal.z-.24f*normal.y-.12f*normal.x;
            int rgb=t<1?0x455771:good?0x216750:0x90382a;
            int col=0xff000000|((int)((rgb>>16)*shade)<<16)|((int)((rgb>>8&255)*shade)<<8)|(int)((rgb&255)*shade);
            for(int layer=0;layer<2;layer++)for(int idx:f){
                var vertex=v[idx];
                float inset=layer==0?0:Math.min(.21f,2.5f/radius);
                out.addVertex(pose,x+vertex.x*(1-inset)+(a.x+b.x+c.x)*inset/3,
                    y+vertex.y*(1-inset)+(a.y+b.y+c.y)*inset/3,layer).setColor(layer==0?0xffe9c483:col);
            }
        }
        BufferUploader.drawWithShader(out.buildOrThrow());
        RenderSystem.enableCull();
        g.pose().pushPose();
        g.pose().translate(x,y,4);
        float size=radius/19f;
        g.pose().scale(size,size,1);
        g.drawCenteredString(net.minecraft.client.Minecraft.getInstance().font,
            String.valueOf(t<1?1+((int)(t*32)*7+face)%20:face),0,-4,0xffffedbc);
        g.pose().popPose();
    }
}
