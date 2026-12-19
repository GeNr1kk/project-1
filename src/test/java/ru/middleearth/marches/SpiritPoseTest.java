package ru.middleearth.marches;

import java.util.HashSet;
import org.joml.Vector3f;

/** Standalone pose test on the full game classpath, without opening a world. */
public final class SpiritPoseTest {
    public static void main(String[] args) {
        int samples=0;
        for(int kind=0; kind<10; kind++){
            var mesh=SpiritMesh.of(kind);
            var bones=new HashSet<Integer>();
            for(var face:mesh.faces)bones.add(face.bone());
            if(!bones.contains(0)||bones.size()<3)throw new AssertionError("Missing bones "+kind);
            var signatures=new HashSet<String>();
            for(int art=0;art<3;art++){
                var signature=new StringBuilder();
                for(int frame=-40;frame<=30;frame++){
                    var pose=new SpiritMotion(kind,240+frame,art,frame);
                    for(int bone:bones){
                        var matrix=pose.matrix(bone);
                        if(!matrix.isFinite()||matrix.determinant()<.01f)throw new AssertionError("Invalid pose");
                        var sample=new Vector3f(7,16,11);
                        var moved=matrix.transformPosition(new Vector3f(sample));
                        if(frame==0||frame==-9)signature.append(moved);
                        if(matrix.invert().transformPosition(moved).distance(sample)>.001f)
                            throw new AssertionError("Pose inverse "+kind+"/"+art+"/"+bone);
                        samples++;
                    }
                }
                if(!signatures.add(signature.toString()))throw new AssertionError("Duplicate attack "+kind);
            }
            System.out.println(kind+" bones="+bones.size()+" faces="+mesh.faces.size());
        }
        System.out.println("PASS 30 attacks, pose samples "+samples);
    }
}
