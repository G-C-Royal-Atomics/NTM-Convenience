package dev.ntmc.mixin;
import com.hbm.blockentity.machine.BlockEntityFoundryCastingBase;
import com.hbm.inventory.material.NTMMaterial;
import com.hbm.items.machine.ItemMold;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.ntmc.Casting;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=BlockEntityFoundryCastingBase.class,remap=false)
abstract class CastingMixin {
    @WrapOperation(method={"tickServer","standardCheck"},at=@At(value="INVOKE",target="Lcom/hbm/items/machine/ItemMold$Mold;getOutput(Lcom/hbm/inventory/material/NTMMaterial;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack ntmc$cast(ItemMold.Mold mold,NTMMaterial material,Operation<ItemStack> original){
        var custom=Casting.find(((BlockEntityFoundryCastingBase)(Object)this).getLevel(),mold,material);
        return custom!=null?custom:original.call(mold,material);
    }
}
