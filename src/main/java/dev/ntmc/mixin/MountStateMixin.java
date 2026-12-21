package dev.ntmc.mixin;
import dev.ntmc.Turrets;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import com.llamalad7.mixinextras.injector.wrapoperation.*;

@Mixin(Block.class)
abstract class MountStateMixin {
    @WrapOperation(method="<init>",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/Block;createBlockStateDefinition(Lnet/minecraft/world/level/block/state/StateDefinition$Builder;)V"))
    private void ntmc$mount(Block b,StateDefinition.Builder<Block,BlockState> builder,Operation<Void> original){
        original.call(b,builder);
        if(Turrets.supports(b))builder.add(Turrets.MOUNT);
    }
}
