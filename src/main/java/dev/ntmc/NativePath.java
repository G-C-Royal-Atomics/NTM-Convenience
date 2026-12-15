package dev.ntmc;

import com.hbm.items.tool.*;
import net.minecraft.core.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import java.util.*;

final class NativePath implements ConveyorPlacer {
    private final Level level;
    private final Map<BlockPos,BlockState> cells=new LinkedHashMap<>();
    private NativePath(Level level){this.level=level;}
    public void place(BlockPos p,BlockState state){cells.put(p.immutable(),state);}
    public BlockState getBlockState(BlockPos p){return cells.containsKey(p)?cells.get(p):level.getBlockState(p);}
    public FluidState getFluidState(BlockPos p){return getBlockState(p).getFluidState();}
    public BlockEntity getBlockEntity(BlockPos p){return null;}
    public int getHeight(){return level.getHeight();}
    public int getMinBuildHeight(){return level.getMinBuildHeight();}

    static List<BlockPos> plan(Level level,Player player,BlockPos a,Direction face,BlockPos b,Direction side,Routes.Kind kind){
        var from=a.relative(face);
        var to=b.relative(side);
        if(from.distManhattan(to)>=256 || !level.hasChunkAt(from) || !level.hasChunkAt(to))return List.of();
        if(kind!=Routes.Kind.LINE)return Spans.plan(level,from,to,kind,new Mounts(from,face,to,side,kind));
        if(from.getY()==to.getY() && level.hasChunksAt(Math.min(from.getX(),to.getX()),Math.min(from.getZ(),to.getZ()),Math.max(from.getX(),to.getX()),Math.max(from.getZ(),to.getZ()))){
            var route=new NativePath(level);
            int size=ConveyorRoute.construct(level,route,ItemConveyorWand.ConveyorType.REGULAR,player,a,face,b,side,256);
            if(size>0 && !route.cells.isEmpty()){
                var path=new ArrayList<>(route.cells.keySet());
                if(path.getFirst().equals(from) && path.getLast().equals(to) && path.size()==from.distManhattan(to)+1){
                    boolean ok=true;
                    for(int i=0;i<path.size();i++){
                        if(!Routes.free(level,path.get(i),kind) || (i>0 && path.get(i-1).distManhattan(path.get(i))!=1)){ok=false;break;}
                    }
                    if(ok)return path;
                }
            }
        }
        return Routes.path(level,from,to,kind);
    }
}
