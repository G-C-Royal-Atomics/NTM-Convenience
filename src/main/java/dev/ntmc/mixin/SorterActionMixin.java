package dev.ntmc.mixin;

import com.hbm.inventory.container.MenuPneumoStorageAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="cpw.mods.inventorysorter.Action",remap=false)
abstract class SorterActionMixin {
    @Inject(method="message",at=@At("HEAD"))
    private void ntmc$display(Slot slot,CallbackInfoReturnable<?> cir){
        if(!((Enum<?>)(Object)this).name().equals("SORT"))return;
        var mc=Minecraft.getInstance();
        if(mc.screen instanceof PneumoSortAccess terminal && mc.player!=null && !mc.player.isSpectator()
                && mc.player.containerMenu instanceof MenuPneumoStorageAccess menu && menu.getCarried().isEmpty()
                && slot.index>=0 && slot.index<MenuPneumoStorageAccess.GRID_SIZE && menu.getSlot(slot.index)==slot)
            terminal.ntmc$sort(0);
    }
}
