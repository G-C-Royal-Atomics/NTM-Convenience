package dev.ntmc;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import java.util.*;

final class Spans {
    private static boolean clear(Level world,BlockPos a,BlockPos b,Routes.Kind kind){
        int dx=b.getX()-a.getX(),dy=b.getY()-a.getY(),dz=b.getZ()-a.getZ();
        double tx=dx==0?Double.POSITIVE_INFINITY:1.0/Math.abs(dx);
        double ty=dy==0?Double.POSITIVE_INFINITY:1.0/Math.abs(dy);
        double tz=dz==0?Double.POSITIVE_INFINITY:1.0/Math.abs(dz);
        double x=tx/2,y=ty/2,z=tz/2;
        BlockPos p=a;
        int height=kind==Routes.Kind.LARGE?12:kind.pole()?3:0;
        while(!p.equals(b)){
            double t=Math.min(x,Math.min(y,z))+1e-9;
            if(x<=t){p=p.offset(Integer.signum(dx),0,0);x+=tx;}
            if(y<=t){p=p.offset(0,Integer.signum(dy),0);y+=ty;}
            if(z<=t){p=p.offset(0,0,Integer.signum(dz));z+=tz;}
            if(!world.hasChunkAt(p)||!world.getWorldBorder().isWithinBounds(p)||!world.isEmptyBlock(p.above(height)))return false;
        }
        return true;
    }
    static List<BlockPos> plan(Level world,BlockPos start,BlockPos end,Routes.Kind kind,Mounts mounts){
        if(!Routes.free(world,start,kind)||!Routes.free(world,end,kind))return List.of();
        if(start.equals(end))return List.of(start);
        int range=switch(kind){case ANCHOR,CONNECTOR->10;case LARGE,SUPER_CONNECTOR->100;case MEDIUM->45;default->25;};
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
            if((kind.pole() && horizontalSqr(prev,p)<min*min) || mounts.distanceSqr(world,prev,p)>range*range || !Routes.free(world,p,kind)||!clear(world,prev,p,kind))break;
            direct.add(p);
        }
        if(direct.getLast().equals(end))return direct;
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
        return compress(world,Routes.path(world,start,end,kind),kind,mounts,range,min);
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
            if(!clear(world,a,b,kind))continue;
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
