package dev.ntmc.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.legacy.ChromaticCompoundColor", remap = false)
abstract class ChromaticCompoundMixin {
    @Inject(method = "getColor(Lnet/minecraft/world/item/ItemStack;I)I", at = @At("HEAD"), cancellable = true, require = 0)
    private void ntmc$menuTint(ItemStack stack, int layer, CallbackInfoReturnable<Integer> result) {
        if (Minecraft.getInstance().player != null) return;
        result.setReturnValue(switch (layer) {
            case 0 -> 0xff6d4474;
            case 1 -> 0xffa15a76;
            case 2 -> 0xffdf7780;
            default -> -1;
        });
    }
}
