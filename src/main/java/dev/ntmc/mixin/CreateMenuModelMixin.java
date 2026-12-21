package dev.ntmc.mixin;

import dev.ntmc.RecipePreview;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.foundation.item.render.CustomRenderedItemModel", remap = false)
abstract class CreateMenuModelMixin {
    @Inject(method = "isCustomRenderer()Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void ntmc$previewBaseModel(CallbackInfoReturnable<Boolean> result) {
        var client = Minecraft.getInstance();
        if (client != null && client.player == null && client.screen instanceof RecipePreview) {
            result.setReturnValue(false);
        }
    }
}
