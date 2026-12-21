package dev.ntmc.mixin;
import dev.ntmc.Turrets;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
@Mixin(value=com.hbm.blocks.turret.TurretBaseNT.class,remap=false)
abstract class MountShapeMixin {
    @ModifyReturnValue(method={"getShape","getCollisionShape"},at=@At("RETURN"))
    private VoxelShape ntmc$top(VoxelShape shape,BlockState state){
        return Turrets.down(state)?shape.move(0,.5,0):shape;
    }
}
