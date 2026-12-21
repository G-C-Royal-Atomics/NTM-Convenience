package dev.ntmc;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredRegister;
import java.util.function.Supplier;

public final class SawRecipe extends SingleItemRecipe {
    public static final String ID="ntmconvenience:sawing";
    private static final DeferredRegister<RecipeType<?>> TYPES=DeferredRegister.create(Registries.RECIPE_TYPE,"ntmconvenience");
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS=DeferredRegister.create(Registries.RECIPE_SERIALIZER,"ntmconvenience");
    private static final Supplier<RecipeType<SawRecipe>> TYPE=TYPES.register("sawing",()->new RecipeType<SawRecipe>(){
        public String toString(){return ID;}
    });
    private static final Supplier<RecipeSerializer<SawRecipe>> SERIALIZER=SERIALIZERS.register("sawing",()->new SingleItemRecipe.Serializer<SawRecipe>(SawRecipe::new){});
    static void register(net.neoforged.bus.api.IEventBus bus){TYPES.register(bus);SERIALIZERS.register(bus);}
    private SawRecipe(String group,Ingredient ingredient,ItemStack result){super(TYPE.get(),SERIALIZER.get(),group,ingredient,result);}
    public boolean matches(SingleRecipeInput input,Level level){return ingredient.test(input.item())&&input.item().getComponentsPatch().isEmpty();}
    public boolean isSpecial(){return true;}
    public static ItemStack lookup(Level level,ItemStack input){
        if(level==null||input.isEmpty())return null;
        var in=new SingleRecipeInput(input);
        return level.getRecipeManager().getRecipeFor(TYPE.get(),in,level).map(r->r.value().assemble(in,level.registryAccess())).orElse(null);
    }
}
