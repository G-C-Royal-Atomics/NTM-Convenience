package dev.ntmc.mixin;

import dev.ntmc.StorageSort;
import java.util.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="invtweaks.util.Sorting",remap=false)
abstract class RefoxedMixin {
    @Inject(method="externalSlots",at=@At("RETURN"),cancellable=true,require=0)
    private static void ntmc$cargo(Player player,String screen,CallbackInfoReturnable<List<Slot>> cir){
        var menu=player.containerMenu;
        if(!StorageSort.managed(menu))return;
        var allowed=new ArrayList<Slot>();
        if(!player.isSpectator() && menu.getCarried().isEmpty() && (player.level().isClientSide || menu.stillValid(player))){
            var indices=new HashSet<Integer>();
            for(var slot:cir.getReturnValue()){
                if(!StorageSort.cargo(menu,slot) || !slot.mayPickup(player))continue;
                if(!allowed.isEmpty() && slot.container!=allowed.getFirst().container){allowed.clear();break;}
                if(indices.add(slot.getSlotIndex()))allowed.add(slot);
            }
        }
        cir.setReturnValue(allowed);
    }

    @Redirect(method={"lambda$externalSlots$4","nextAcceptingSlot"},at=@At(value="INVOKE",target="Lnet/minecraft/world/inventory/Slot;mayPlace(Lnet/minecraft/world/item/ItemStack;)Z"),require=0)
    private static boolean ntmc$existing(Slot slot,ItemStack stack){
        return slot.mayPlace(stack) || StorageSort.casingSlot(slot,stack);
    }
}
