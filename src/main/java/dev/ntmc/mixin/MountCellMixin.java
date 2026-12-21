package dev.ntmc.mixin;

import dev.ntmc.Turrets;
import com.hbm.blocks.multiblock.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

@Mixin(value=BlockMultiblockGeometryCell.class,remap=false)
abstract class MountCellMixin {
    @ModifyReturnValue(method={"getShape","getCollisionShape"},at=@At("RETURN"))
    private VoxelShape ntmc$mirror(VoxelShape shape,BlockState state,BlockGetter level,BlockPos pos){
        if(shape.isEmpty()||shape.bounds().maxY!=.5||shape.bounds().minY!=0)return shape;
        var core=MultiblockSurface.coreOfAny(level,pos,state);
        if(core==null)return shape;
        var owner=level.getBlockState(core);
        return Turrets.down(owner)&&Turrets.height(owner)==1?shape.move(0,.5,0):shape;
    }
}
