package dev.ntmc.mixin;
import com.hbm.inventory.recipes.CrucibleRecipes;
import com.hbm.inventory.recipes.loader.RecipeSource;
import com.hbm.inventory.material.Mats;
import com.hbm.items.machine.ItemMold;
import com.hbm.items.machine.ItemScraps;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.ntmc.Casting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import java.util.*;

@Mixin(value=CrucibleRecipes.class,remap=false)
abstract class CastingListMixin {
    @ModifyReturnValue(method="moldRecipes",at=@At("RETURN"))
    private static List<CrucibleRecipes.Cast> ntmc$append(List<CrucibleRecipes.Cast> nativeRows){
        var rows=new ArrayList<>(nativeRows);
        for(var holder:RecipeSource.recipes()){
            if(!(holder.value() instanceof Casting cast)||!(cast.mold() instanceof ItemMold item))continue;
            var mold=item.mold;
            var metal=ItemScraps.create(new Mats.MaterialStack(cast.material(),mold.getCost()),true);
            var block=BuiltInRegistries.ITEM.get(ResourceLocation.parse(mold.size==0?"hbm:foundry_mold":"hbm:foundry_basin"));
            rows.removeIf(row->row.mold().is(item)&&net.minecraft.world.item.ItemStack.isSameItemSameComponents(row.metal(),metal));
            rows.add(new CrucibleRecipes.Cast(metal,item.getDefaultInstance(),block.getDefaultInstance(),cast.result().copy()));
        }
        return rows;
    }
}
