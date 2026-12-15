package dev.ntmc;

import com.hbm.blockentity.network.BlockEntityPipePaintable;
import com.hbm.blocks.network.PaintableCamoBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

public final class Facade {
    public static BlockState visible(BlockGetter level, BlockPos pos) {
        var state=level.getBlockState(pos);
        if (state.getBlock() instanceof PaintableCamoBlock paintable
                && state.getValue(paintable.paintedProperty())
                && level.getBlockEntity(pos) instanceof BlockEntityPipePaintable pipe) {
            var copy=pipe.getCamo();
            if (copy!=null && !copy.isAir()) return copy;
        }
        return state;
    }
}
