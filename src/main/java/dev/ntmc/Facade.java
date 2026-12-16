package dev.ntmc;

import com.hbm.blockentity.network.BlockEntityPipePaintable;
import com.hbm.blocks.network.PaintableCamoBlock;
import com.hbm.blockentity.network.pneumatic.BlockEntityPneumoTubePaintable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

public final class Facade {
    public static BlockState visible(BlockGetter level, BlockPos pos) {
        var state=level.getBlockState(pos);
        if (state.getBlock() instanceof PaintableCamoBlock paintable
                && state.getValue(paintable.paintedProperty())) {
            var entity=level.getBlockEntity(pos);
            var copy=entity instanceof BlockEntityPipePaintable pipe ? pipe.getCamo()
                : entity instanceof BlockEntityPneumoTubePaintable tube ? tube.getCamo() : null;
            if (copy!=null && !copy.isAir()) return copy;
        }
        return state;
    }
}
