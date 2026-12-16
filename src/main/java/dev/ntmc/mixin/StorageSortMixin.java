package dev.ntmc.mixin;

import com.google.common.collect.Multiset;
import dev.ntmc.StorageSort;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets="cpw.mods.inventorysorter.SortingHandler",remap=false)
abstract class StorageSortMixin {
    @Inject(method="compactInventory",at=@At(value="INVOKE",target="Lcom/google/common/collect/Multisets;copyHighestCountFirst(Lcom/google/common/collect/Multiset;)Lcom/google/common/collect/ImmutableMultiset;"),cancellable=true)
    private void ntmc$apply(@Coerce Object raw,Multiset<?> counts,CallbackInfo ci){
        var context=(StorageSort.Context)raw;
        var menu=context.ntmc$player().containerMenu;
        var slot=context.ntmc$slot();
        if(!StorageSort.managed(menu) || slot.container instanceof Inventory)return;
        ci.cancel();
        if(StorageSort.cargo(menu,slot) && StorageSort.apply(context,counts))menu.broadcastChanges();
    }
}
