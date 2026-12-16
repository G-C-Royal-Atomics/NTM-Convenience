package dev.ntmc.mixin;

import com.hbm.inventory.container.MenuPneumoStorageAccess;
import dev.ntmc.StorageSort;
import dev.ntmc.compat.Compatibility;
import java.util.*;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Pseudo
@Mixin(targets="invtweaks.events.ClientEvents",remap=false)
abstract class RefoxedClientMixin {
    @Inject(method="getDefaultButtonPlacement",at=@At("HEAD"),cancellable=true,require=0)
    private static void ntmc$button(Collection<Slot> slots,Predicate<Slot> filter,CallbackInfoReturnable<Slot> cir){
        var mc=Minecraft.getInstance();
        if(mc.player==null)return;
        var menu=mc.screen instanceof AbstractContainerScreen<?> screen ? screen.getMenu() : mc.player.containerMenu;
        if(menu.slots!=slots || !StorageSort.managed(menu))return;
        if(slots.stream().anyMatch(s->s.container instanceof Inventory && filter.test(s)))return;
        boolean network=menu instanceof MenuPneumoStorageAccess && Compatibility.enabled("terminal");
        var cargo=slots.stream().filter(filter).filter(s->network?s.index<MenuPneumoStorageAccess.GRID_SIZE:StorageSort.cargo(menu,s)).toList();
        cir.setReturnValue(cargo.size()<2?null:cargo.stream().max(Comparator.comparingInt((Slot s)->s.x).thenComparingInt(s->-s.y)).orElse(null));
    }

    @Inject(method="requestSort",at=@At("HEAD"),cancellable=true,require=0)
    private static void ntmc$terminal(boolean inventory,String screen,CallbackInfo ci){
        var mc=Minecraft.getInstance();
        if(inventory || mc.player==null || !(mc.player.containerMenu instanceof MenuPneumoStorageAccess menu))return;
        ci.cancel();
        if(!mc.player.isSpectator() && menu.getCarried().isEmpty() && Compatibility.enabled("terminal")
                && mc.screen instanceof PneumoSortAccess terminal)terminal.ntmc$sort(0);
    }
}
