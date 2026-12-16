package dev.ntmc.mixin;

import com.hbm.blockentity.machine.storage.*;
import com.hbm.blockentity.BlockEntityMachineBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={BlockEntityBarrel.class,BlockEntityMachineFluidTank.class},remap=false)
abstract class StorageMixin {
    @Inject(method="tickServer()V",at=@At("HEAD"))
    private void ntmc$selectFluid(CallbackInfo ci){
        dev.ntmc.Storage.select((BlockEntityMachineBase)(Object)this);
    }
}
