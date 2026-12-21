package dev.ntmc.mixin;
import dev.ntmc.Turrets;
import com.hbm.blockentity.turret.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;

@Mixin(value={BlockEntityTurretBaseNT.class,BlockEntityTurretRadarCommandBase.class},remap=false)
abstract class MountArcMixin {
    @ModifyExpressionValue(method="entityInLOS",at=@At(value="INVOKE",target="Ljava/lang/Math;toDegrees(D)D"))
    private double ntmc$arc(double angle){
        return Turrets.down(((BlockEntityTurretBaseNT)(Object)this).getBlockState())?-angle:angle;
    }
}
