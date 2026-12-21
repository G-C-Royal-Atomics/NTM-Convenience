package dev.ntmc;

import dev.ntmc.mixin.CreativeTabsAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RecipesUpdatedEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import java.util.Comparator;
import java.util.List;

public final class CastPartsTab {
    private static final ResourceLocation PARTS=ResourceLocation.parse("hbm:parts");
    private static List<ItemStack> entries=List.of();

    @SubscribeEvent public static void recipes(RecipesUpdatedEvent event){
        var part=BuiltInRegistries.ITEM.get(ResourceLocation.parse(Casting.PART));
        var items=event.getRecipeManager().getAllRecipesFor(Casting.TYPE.get()).stream()
            .map(holder->holder.value().result())
            .filter(stack->stack.is(part)&&!stack.isEmpty())
            .map(stack->stack.copyWithCount(1))
            .sorted(Comparator.comparing(stack->stack.getHoverName().getString(),String.CASE_INSENSITIVE_ORDER))
            .toList();
        replace(items);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event){
        replace(List.of());
    }

    private static void replace(List<ItemStack> items){
        if(entries.isEmpty()&&items.isEmpty())return;
        entries=items;
        CreativeTabsAccess.ntmc$setCachedParameters(null);
    }

    static void build(BuildCreativeModeTabContentsEvent event){
        if(!PARTS.equals(event.getTabKey().location()))return;
        for(var stack:entries)if(!event.getParentEntries().contains(stack))event.accept(stack.copy());
    }
}
