package dev.ntmc.mixin;

import com.hbm.items.machine.ItemBlueprints;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=ItemBlueprints.class,remap=false)
abstract class BlueprintNameMixin {
    @Inject(method="make",at=@At("RETURN"))
    private static void ntmc$title(String pool,CallbackInfoReturnable<ItemStack> result){
        if(pool==null||!pool.matches("(alt|discover|secret)\\.ntmc_[a-f0-9]{32}\\.[a-f0-9]{2,512}"))return;
        String hex=pool.substring(pool.lastIndexOf('.')+1);
        if(hex.length()%2!=0)return;
        String name=new String(java.util.HexFormat.of().parseHex(hex),java.nio.charset.StandardCharsets.UTF_8);
        result.getReturnValue().set(DataComponents.CUSTOM_NAME,Component.literal(name));
    }
}
