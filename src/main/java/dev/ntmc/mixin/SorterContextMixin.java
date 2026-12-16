package dev.ntmc.mixin;

import dev.ntmc.StorageSort;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo
@Mixin(targets="cpw.mods.inventorysorter.ContainerContext",remap=false)
abstract class SorterContextMixin implements StorageSort.Context {
    @Shadow @Final private ServerPlayer player;
    @Shadow @Final private Slot slot;
    public ServerPlayer ntmc$player(){return player;}
    public Slot ntmc$slot(){return slot;}

    @Redirect(method="<init>",at=@At(value="INVOKE",target="Ljava/util/stream/Stream;filter(Ljava/util/function/Predicate;)Ljava/util/stream/Stream;"))
    private Stream<Slot> ntmc$filter(Stream<Slot> slots,Predicate<Slot> valid,Slot clicked,ServerPlayer owner){
        var menu=owner.containerMenu;
        if(!StorageSort.managed(menu))return slots.filter(valid);
        boolean allowed=menu.slots.stream().filter(s->StorageSort.cargo(menu,s)).allMatch(valid);
        return slots.filter(s->s.container instanceof Inventory ? valid.test(s) : allowed && StorageSort.cargo(menu,s));
    }
}
