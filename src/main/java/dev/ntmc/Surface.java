package dev.ntmc;
import com.hbm.blocks.network.*;
import com.hbm.blocks.network.pneumatic.*;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

record Surface(BlockPos base, Direction face) {
    static boolean grass(BlockState state){
        return state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)
            || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN);
    }
    static boolean open(Level level,BlockPos pos){
        var state=level.getBlockState(pos);
        return state.isAir() || grass(state);
    }
    static Surface hit(Level level,BlockPos pos,Direction side){
        if(!grass(level.getBlockState(pos)))return new Surface(pos,side);
        var base=pos.below();
        if(grass(level.getBlockState(base)))base=base.below();
        return new Surface(base,Direction.UP);
    }
    static boolean supports(Level level,BlockPos p,Direction face,Routes.Kind kind){
        var base=p.relative(face.getOpposite());
        if(!level.hasChunkAt(base) || level.isOutsideBuildHeight(base))return false;
        var state=level.getBlockState(base);
        if(state.canBeReplaced())return false;
        var b=state.getBlock();
        if(b instanceof CableBlock || b instanceof CableConductorBlockBase)return kind.connector();
        if(b instanceof PneumoTubeBlock || b instanceof PneumoTubePaintableBlock)return kind==Routes.Kind.PNEUMATIC;
        if(b instanceof FluidPipeAnchorBlock)return false;
        if(b instanceof FluidDuctBlockBase){
            boolean exhaust=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).getPath().contains("exhaust");
            return kind==(exhaust?Routes.Kind.EXHAUST:Routes.Kind.ANCHOR);
        }
        return state.isFaceSturdy(level,base,face);
    }
    static boolean attached(Level level,BlockPos p,Routes.Kind kind){
        for(Direction d:Direction.values())if(supports(level,p,d,kind))return true;
        return false;
    }
}
