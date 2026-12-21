package dev.ntmc;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import java.util.*;

final class Spans {
    private static boolean clear(Level world,BlockPos a,BlockPos b,Mounts mounts){
        var kind=mounts.kind();
        var start=mounts.point(world,a);
        var delta=mounts.point(world,b).subtract(start);
        int sx=Integer.compare(b.getX(),a.getX()),sy=Integer.compare(b.getY(),a.getY()),sz=Integer.compare(b.getZ(),a.getZ());
        double tx=sx==0?Double.POSITIVE_INFINITY:1/Math.abs(delta.x);
        double ty=sy==0?Double.POSITIVE_INFINITY:1/Math.abs(delta.y);
        double tz=sz==0?Double.POSITIVE_INFINITY:1/Math.abs(delta.z);
        double x=(sx>0?a.getX()+1-start.x:start.x-a.getX())*tx;
        double y=(sy>0?a.getY()+1-start.y:start.y-a.getY())*ty;
        double z=(sz>0?a.getZ()+1-start.z:start.z-a.getZ())*tz;
        BlockPos p=a;
        int height=kind==Routes.Kind.LARGE?12:kind.pole()?3:0;
        int allowance=kind.anchor() && Features.on("fourBlocks")?4:kind.mounted()?2:0;
        while(!p.equals(b)){
            double t=Math.min(x,Math.min(y,z))+1e-9;
            if(x<=t){p=p.offset(sx,0,0);x+=tx;}
            if(y<=t){p=p.offset(0,sy,0);y+=ty;}
            if(z<=t){p=p.offset(0,0,sz);z+=tz;}
            if(!world.hasChunkAt(p)||!world.getWorldBorder().isWithinBounds(p))return false;
            if(!Surface.open(world,p.above(height)) && --allowance<0)return false;
        }
        return true;
    }
    private record Step(BlockPos pos,double cost,double score,Step prev){}
    private static List<BlockPos> surfacePath(Level level,BlockPos from,BlockPos to,Routes.Kind kind,Mounts mounts){
        var queue=new PriorityQueue<Step>(Comparator.comparingDouble(Step::score).thenComparingDouble(s->-s.cost));
        var costs=new HashMap<BlockPos,Double>();
        var free=new HashMap<BlockPos,Boolean>();
        queue.add(new Step(from,0,0,null));
        costs.put(from,0.0);
        for(int visited=0;!queue.isEmpty() && visited<3000;visited++){
            var current=queue.remove();
            if(current.cost>costs.get(current.pos))continue;
            if(current.pos.equals(to)){
                var path=new ArrayList<BlockPos>();
                for(var step=current;step!=null;step=step.prev)path.add(step.pos);
                Collections.reverse(path);
                return path;
            }
            for(int x=-1;x<=1;x++)for(int y=-1;y<=1;y++)for(int z=-1;z<=1;z++){
                var next=current.pos.offset(x,y,z);
                double cost=current.cost+Math.sqrt(x*x+y*y+z*z);
                if(cost>=256 || cost>=costs.getOrDefault(next,Double.MAX_VALUE))continue;
                if(!free.computeIfAbsent(next,p->Routes.free(level,p,kind)))continue;
                if(!Surface.supports(level,next,mounts.first(),kind))cost+=0.0000001;
                if(cost>=costs.getOrDefault(next,Double.MAX_VALUE))continue;
                costs.put(next,cost);
                queue.add(new Step(next,cost,cost+Math.sqrt(next.distSqr(to)),current));
            }
        }
        return List.of();
    }
    static List<BlockPos> plan(Level world,BlockPos start,BlockPos end,Routes.Kind kind,Mounts mounts){
        if(!Routes.free(world,start,kind)||!Routes.free(world,end,kind))return List.of();
        if(kind.mounted() && (!Surface.supports(world,start,mounts.first(),kind) || !Surface.supports(world,end,mounts.last(),kind)))return List.of();
        if(start.equals(end))return List.of(start);
        int range=switch(kind){case ANCHOR,EXHAUST,PNEUMATIC,CONNECTOR->10;case LARGE,SUPER_CONNECTOR->100;case MEDIUM->45;default->25;};
        int min=kind==Routes.Kind.LARGE?6:1;
        if(kind.pole() && horizontalSqr(start,end)<min*min)return List.of();
        double distance=Math.sqrt(mounts.distanceSqr(world,start,end));
        if(distance<min && !kind.connector())return List.of();
        int count=(int)Math.ceil(distance/range);
        var direct=new ArrayList<BlockPos>();
        direct.add(start);
        for(int i=1;i<=count;i++){
            double f=(double)i/count;
            var p=BlockPos.containing(start.getX()+0.5+f*(end.getX()-start.getX()),
                start.getY()+0.5+f*(end.getY()-start.getY()),start.getZ()+0.5+f*(end.getZ()-start.getZ()));
            var prev=direct.getLast();
            if((kind.pole() && horizontalSqr(prev,p)<min*min) || mounts.distanceSqr(world,prev,p)>range*range || !Routes.free(world,p,kind)||!clear(world,prev,p,mounts))break;
            direct.add(p);
        }
        if(direct.getLast().equals(end))return direct;
        if(kind.mounted() && count>1){
            var line=new ArrayList<BlockPos>();
            line.add(start);
            int steps=Math.max(Math.abs(start.getY()-end.getY()),Math.max(Math.abs(start.getX()-end.getX()),Math.abs(start.getZ()-end.getZ())));
            for(int i=1;i<steps;i++){
                double f=(double)i/steps;
                var p=BlockPos.containing(start.getX()+0.5+f*(end.getX()-start.getX()),
                    start.getY()+0.5+f*(end.getY()-start.getY()),start.getZ()+0.5+f*(end.getZ()-start.getZ()));
                if(Routes.free(world,p,kind))line.add(p);
            }
            line.add(end);
            var spans=compress(world,line,kind,mounts,range,min);
            if(!spans.isEmpty())return spans;
        }
        if(kind.pole()){
            var terrain=new ArrayList<BlockPos>();
            terrain.add(start);
            int dx=end.getX()-start.getX(),dz=end.getZ()-start.getZ();
            int steps=Math.max(Math.abs(dx),Math.abs(dz));
            for(int i=1;i<steps;i++){
                double f=(double)i/steps;
                var p=BlockPos.containing(start.getX()+0.5+dx*f,start.getY()+0.5+(end.getY()-start.getY())*f,start.getZ()+0.5+dz*f);
                if(!world.hasChunkAt(p))continue;
                for(int h=0;h<=range;h++){
                    if(Routes.free(world,p.below(h),kind)){terrain.add(p.below(h));break;}
                    if(h>0 && Routes.free(world,p.above(h),kind)){terrain.add(p.above(h));break;}
                }
            }
            terrain.add(end);
            var spans=compress(world,terrain,kind,mounts,range,min);
            if(!spans.isEmpty())return spans;
        }
        var path=kind.mounted()?surfacePath(world,start,end,kind,mounts):Routes.path(world,start,end,kind);
        return compress(world,path,kind,mounts,range,min);
    }
    private static double horizontalSqr(BlockPos a,BlockPos b){
        double dx=a.getX()-b.getX(),dz=a.getZ()-b.getZ();
        return dx*dx+dz*dz;
    }
    private static List<BlockPos> compress(Level world,List<BlockPos> path,Routes.Kind kind,Mounts mounts,int range,int min){
        int n=path.size();
        if(n<2)return List.of();
        int[] best=new int[n],back=new int[n];
        double[] length=new double[n];
        Arrays.fill(best,Integer.MAX_VALUE);
        best[0]=0;
        for(int j=1;j<n;j++)for(int i=0;i<j;i++){
            if(best[i]>=best[j] || best[i]==Integer.MAX_VALUE)continue;
            var a=path.get(i);var b=path.get(j);
            double d=mounts.distanceSqr(world,a,b);
            if((!kind.connector() && (kind.pole()?horizontalSqr(a,b):d)<min*min)||d>range*range)continue;
            double cost=length[i]+Math.sqrt(d);
            if(best[i]+1==best[j] && cost>=length[j])continue;
            if(!clear(world,a,b,mounts))continue;
            best[j]=best[i]+1;
            length[j]=cost;
            back[j]=i;
        }
        if(best[n-1]==Integer.MAX_VALUE)return List.of();
        var result=new ArrayList<BlockPos>();
        for(int i=n-1;i>0;i=back[i])result.add(path.get(i));
        result.add(path.getFirst());
        Collections.reverse(result);
        return result;
    }
}
