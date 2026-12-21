package dev.ntmc.mixin;
import dev.ntmc.Turrets;
import com.hbm.blockentity.turret.BlockEntityTurretSentry;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

@Mixin(value=com.hbm.blocks.turret.TurretSentry.class,remap=false)
abstract class MountSentryMixin {
    @ModifyReturnValue(method="lambda$caps$0",at=@At("RETURN"))
    private static boolean ntmc$input(boolean allowed,BlockEntityTurretSentry turret,Direction face){
        return Turrets.down(turret.getBlockState())?face==Direction.UP:allowed;
    }
}
