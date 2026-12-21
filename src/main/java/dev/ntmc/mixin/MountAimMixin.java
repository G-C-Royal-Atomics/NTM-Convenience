package dev.ntmc.mixin;
import dev.ntmc.Turrets;
import net.minecraft.world.phys.Vec3;
import com.hbm.blockentity.turret.BlockEntityTurretBaseNT;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;

@Mixin(value=BlockEntityTurretBaseNT.class,remap=false)
abstract class MountAimMixin {
    @ModifyReturnValue(method="getTurretPos",at=@At("RETURN"))
    private Vec3 ntmc$pivot(Vec3 pos){
        var turret=(BlockEntityTurretBaseNT)(Object)this;
        var state=turret.getBlockState();
        return Turrets.down(state)?new Vec3(pos.x,2.0*turret.getBlockPos().getY()+Turrets.height(state)-pos.y,pos.z):pos;
    }
}
