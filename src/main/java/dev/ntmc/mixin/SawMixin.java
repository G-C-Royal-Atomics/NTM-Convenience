package dev.ntmc.mixin;
import com.hbm.blockentity.machine.BlockEntitySawmill;
import dev.ntmc.SawRecipe;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=BlockEntitySawmill.class,remap=false)
abstract class SawMixin {
    @Inject(method="getOutput",at=@At("HEAD"),cancellable=true)
    private void ntmc$saw(ItemStack input,CallbackInfoReturnable<ItemStack> ci){
        var result=SawRecipe.lookup(((BlockEntitySawmill)(Object)this).getLevel(),input);
        if(result!=null)ci.setReturnValue(result);
    }
}
