package dev.ntmc.mixin;
import dev.ntmc.Turrets;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import com.hbm.blocks.multiblock.BlockMultiblockCore;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
@Mixin(value=BlockMultiblockCore.class,remap=false)
abstract class MountCoreMixin {
    @ModifyArg(method="setPlacedBy",at=@At(value="INVOKE",target="Lnet/minecraft/core/BlockPos;offset(III)Lnet/minecraft/core/BlockPos;",ordinal=0),index=1)
    private int ntmc$lower(int y,@Local(argsOnly=true) BlockState state){
        return Turrets.down(state)?y+1-Turrets.height(state):y;
    }
    @ModifyArg(method="setPlacedBy",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z",ordinal=1),index=1)
    private BlockState ntmc$restore(BlockState core,@Local(argsOnly=true) BlockState state){
        return Turrets.down(state)?core.setValue(Turrets.MOUNT,1):core;
    }
}
