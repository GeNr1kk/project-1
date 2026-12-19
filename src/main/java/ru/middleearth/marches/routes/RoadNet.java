package ru.middleearth.marches.routes;

import java.util.*;
import java.io.*;
import com.google.gson.Gson;

/** Waypoint graph in block coordinates. A transfer is a coach link, never a paving instruction. */
public final class RoadNet {
    public record P(int x,int z){
        public int dist(P p){return (int)Math.round(Math.hypot((double)x-p.x,(double)z-p.z));}
        public P towards(P b,double t){return new P((int)Math.round(x+(b.x-x)*t),(int)Math.round(z+(b.z-z)*t));}
    }
    public record Edge(P a,P b){
        public int length(){return a.dist(b);}
        public double fraction(P p){
            double x=b.x-a.x,z=b.z-a.z;
            return Math.clamp(((p.x-a.x)*x+(p.z-a.z)*z)/(x*x+z*z),0,1);
        }
        public P project(P p){return a.towards(b,fraction(p));}
        P cross(Edge e){
            double x=b.x-a.x,z=b.z-a.z,u=e.b.x-e.a.x,v=e.b.z-e.a.z;
            double d=x*v-z*u;
            if(d==0)return null;
            double dx=e.a.x-a.x,dz=e.a.z-a.z;
            double t=(dx*v-dz*u)/d,s=(dx*z-dz*x)/d;
            return t>=0&&t<=1&&s>=0&&s<=1?a.towards(b,t):null;
        }
    }
    public record Path(int distance,int transfers,P next){}
    record Line(int[][] points){}
    public final Map<String,P> stops;
    final Map<P,Map<P,Boolean>> graph=new LinkedHashMap<>();
    public final List<Edge> tracks=new ArrayList<>();
    final Map<String,Map<P,Path>> paths=new HashMap<>();
    public int transfers;
    public static RoadNet active;
    public static RoadNet read(Reader in,Map<String,P> stops){
        var edges=new ArrayList<Edge>();
        for(var line:new Gson().fromJson(in,Line[].class)){
            P last=null;
            for(var pair:line.points){
                var p=new P(pair[0],pair[1]);
                if(last!=null&&!last.equals(p))edges.add(new Edge(last,p));
                last=p;
            }
        }
        return new RoadNet(edges,stops);
    }
    private void join(P a,P b,boolean transfer){
        if(a.equals(b))return;
        graph.computeIfAbsent(a,k->new LinkedHashMap<>());
        graph.computeIfAbsent(b,k->new LinkedHashMap<>());
        if(graph.get(a).containsKey(b))return;
        graph.get(a).put(b,transfer);graph.get(b).put(a,transfer);
        if(transfer)transfers++;
        else tracks.add(new Edge(a,b));
    }
    public RoadNet(List<Edge> lines,Map<String,P> towns){
        stops=new TreeMap<>(towns);
        if(lines.isEmpty())throw new IllegalArgumentException("Missing road lines");
        var cuts=new LinkedHashMap<Edge,Set<P>>();
        for(Edge e:lines){
            var points=new LinkedHashSet<P>();points.add(e.a);points.add(e.b);
            for(Edge other:lines){
                P p=e.cross(other);
                if(p!=null)points.add(p);
                if(e.project(other.a).equals(other.a))points.add(other.a);
                if(e.project(other.b).equals(other.b))points.add(other.b);
            }
            cuts.put(e,points);
        }
        for(P p:stops.values()){
            Edge e=lines.stream().min(Comparator.comparingInt(l->l.project(p).dist(p))).orElseThrow();
            P foot=e.project(p);
            cuts.get(e).add(foot);
            int len=p.dist(foot);
            if(len>1024){
                // A local approach at each end, with a coach transfer across unsurveyed land.
                P start=p.towards(foot,160.0/len),end=foot.towards(p,160.0/len);
                join(p,start,false);
                join(start,end,true);
                join(end,foot,false);
            }else join(p,foot,false);
        }
        cuts.forEach((e,pts)->{
            var list=pts.stream().sorted(Comparator.comparingDouble(e::fraction)).toList();
            for(int i=1;i<list.size();i++)join(list.get(i-1),list.get(i),false);
        });
        // Join disconnected networks across map gaps. Never bulldoze a pass or a river.
        var seen=new LinkedHashSet<P>();
        P seed=graph.keySet().iterator().next();
        while(true){
            var todo=new ArrayDeque<P>();todo.add(seed);
            while(!todo.isEmpty()){
                var p=todo.removeFirst();
                if(seen.add(p))todo.addAll(graph.get(p).keySet());
            }
            if(seen.size()==graph.size())break;
            int best=Integer.MAX_VALUE;P head=null;
            for(P p:seen)for(P q:graph.keySet())if(!seen.contains(q)&&p.dist(q)<best){
                best=p.dist(q);head=p;seed=q;
            }
            join(head,seed,best>384);
        }
        stops.forEach((key,p)->paths.put(key,tree(p)));
    }
    private Map<P,Path> tree(P end){
        record Step(P p,int d){}
        var queue=new PriorityQueue<Step>(Comparator.comparingInt(Step::d));
        var dist=new HashMap<P,Path>();
        queue.add(new Step(end,0));dist.put(end,new Path(0,0,end));
        while(!queue.isEmpty()){
            Step s=queue.remove();Path current=dist.get(s.p);
            if(current.distance!=s.d)continue;
            graph.get(s.p).forEach((other,gap)->{
                int value=s.d+s.p.dist(other);
                if(!dist.containsKey(other)||dist.get(other).distance>value){
                    dist.put(other,new Path(value,current.transfers+(gap?1:0),s.p));
                    queue.add(new Step(other,value));
                }
            });
        }
        return dist;
    }
    public Path between(String from,String to){
        return paths.containsKey(to)?paths.get(to).get(stops.get(from)):null;
    }
    public P position(String from,String to,double progress){
        Path path=between(from,to);
        if(path==null)return null;
        P at=stops.get(from);
        int left=(int)Math.round(path.distance*Math.clamp(progress,0,1));
        while(path.distance>0){
            int len=at.dist(path.next);
            if(left<=len)return at.towards(path.next,(double)left/len);
            left-=len;
            at=path.next;
            path=paths.get(to).get(at);
        }
        return at;
    }
    public record Guide(String id,int distance,P next,int transfers){}
    public Guide towards(P pos,Edge edge,String id){
        var tree=paths.get(id);
        if(tree==null)return null;
        P foot=edge.project(pos);
        Guide best=null;
        for(P end:List.of(edge.a,edge.b)){
            Path path=tree.get(end);
            int distance=pos.dist(foot)+foot.dist(end)+path.distance;
            if(best==null||distance<best.distance)
                best=new Guide(id,distance,pos.dist(foot)>6?foot:foot.dist(end)>3?end:path.next,path.transfers);
        }
        return best;
    }
    public List<Guide> directions(P pos,Edge e){
        List<Guide> list=new ArrayList<>();
        P foot=e.project(pos);
        for(var endpoint:List.of(e.a,e.b)){
            Guide nearest=null;
            for(var entry:stops.entrySet()){
                var d=paths.get(entry.getKey()).get(endpoint);
                if(d.next.equals(endpoint.equals(e.a)?e.b:e.a))continue;
                int blocks=d.distance+foot.dist(endpoint)+pos.dist(foot);
                if(blocks<4)continue;
                if(nearest==null||nearest.distance>blocks)
                    nearest=new Guide(entry.getKey(),blocks,foot.dist(endpoint)<3?d.next:endpoint,d.transfers);
            }
            if(nearest!=null)list.add(nearest);
        }
        return list;
    }
    public Edge nearest(P p){
        return tracks.stream().min(Comparator.comparingInt(e->e.project(p).dist(p))).orElseThrow();
    }
}
