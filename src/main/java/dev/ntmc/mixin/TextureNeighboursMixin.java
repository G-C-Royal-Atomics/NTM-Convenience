package dev.ntmc.mixin;

import dev.ntmc.ConnectedFacade;
import dev.ntmc.Facade;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(targets="com.hbm.backport.client.ct.CtBakedModel",remap=false)
abstract class TextureNeighboursMixin implements ConnectedFacade.Connected {
    @Redirect(method="getModelData",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/BlockAndTintGetter;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState ntmc$visibleNeighbour(BlockAndTintGetter view, BlockPos pos) {
        return Facade.visible(view,pos);
    }
}
