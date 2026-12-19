package ru.middleearth.paths;

/** Run with only the packaged Paths JAR on the classpath. */
public class PathsTest {
    public static void main(String[] args){
        if(Paths.NODES.size()!=360 || Careers.roles.size()!=18 || Careers.specs.size()!=64)
            throw new AssertionError("Catalog mismatch");
        int count=0;
        for(var spec:Careers.specs){
            var career=new Hero().career;
            if(!career.choose(spec.key(),0))throw new AssertionError(spec.key());
            career.practice.put(spec.key(),160);
            for(int i=0;i<15;i++){
                int id=count++;
                if(Inscriptions.at(spec.key(),i)==null||!Mastery.buy(career,id)||Mastery.buy(career,id))
                    throw new AssertionError(spec.key()+" "+i);
            }
        }
        System.out.println("PASS Paths standalone · 360/18/64/"+count);
    }
}
