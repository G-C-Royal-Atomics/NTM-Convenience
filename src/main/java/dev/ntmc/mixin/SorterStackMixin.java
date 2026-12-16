package dev.ntmc.mixin;

import dev.ntmc.StorageSort;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;

@Pseudo
@Mixin(targets="cpw.mods.inventorysorter.ItemStackHolder",remap=false)
abstract class SorterStackMixin implements StorageSort.StackView {
    @Shadow @Final private ItemStack is;
    public ItemStack ntmc$stack(){return is;}
}
