package dev.ntmc.mixin;
import com.hbm.inventory.recipes.loader.GenericRecipe;
import net.minecraft.world.item.crafting.*;
import net.minecraft.resources.*;
import net.minecraft.core.registries.Registries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RecipeHolder.class)
abstract class CraftRecipeMixin {
    @Inject(method="<init>",at=@At("RETURN"))
    private void ntmc$bind(ResourceLocation id,Recipe<?> recipe,CallbackInfo ci){
        if(id.getNamespace().equals("crafttweaker") && recipe instanceof GenericRecipe machine)
            machine.bind(ResourceKey.create(Registries.RECIPE,id));
    }
}
