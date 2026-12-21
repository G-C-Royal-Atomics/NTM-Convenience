package dev.ntmc.mixin;
import dev.ntmc.Turrets;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
@Mixin(BlockItem.class)
abstract class MountItemMixin {
    @ModifyReturnValue(method="getPlacementState",at=@At("RETURN"))
    private BlockState ntmc$face(BlockState state,BlockPlaceContext ctx){
        return state!=null && state.hasProperty(Turrets.MOUNT)?state.setValue(Turrets.MOUNT,ctx.getClickedFace()==Direction.DOWN?1:0):state;
    }
}
