package dev.ntmc;

import net.minecraft.core.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

record Mounts(BlockPos start, Direction first, BlockPos end, Direction last, Routes.Kind kind) {
    Direction face(Level level,BlockPos p){
        if(!kind.connector())return Direction.UP;
        if(p.equals(start))return first;
        if(p.equals(end))return last;
        if(supported(level,p,first))return first;
        for(Direction d:Direction.values())if(supported(level,p,d))return d;
        return first;
    }
    private boolean supported(Level level,BlockPos p,Direction d){
        var base=p.relative(d.getOpposite());
        return level.hasChunkAt(base) && level.getBlockState(base).isFaceSturdy(level,base,d);
    }
    Vec3 point(Level level,BlockPos p){
        var center=Vec3.atCenterOf(p);
        return kind==Routes.Kind.SUPER_CONNECTOR ?
            center.relative(face(level,p),0.375) : center;
    }
    double distanceSqr(Level level,BlockPos a,BlockPos b){
        return kind==Routes.Kind.SUPER_CONNECTOR ? point(level,a).distanceToSqr(point(level,b)) : a.distSqr(b);
    }
}
