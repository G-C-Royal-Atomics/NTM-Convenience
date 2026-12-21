package dev.ntmc;

import com.hbm.inventory.material.NTMMaterial;
import com.hbm.items.machine.ItemMold;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.*;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;
import java.util.function.Supplier;

public record Casting(Item mold,NTMMaterial material,ItemStack result) implements Recipe<RecipeInput> {
    public static final String ID="ntmconvenience:casting";
    public static final String PART="ntmconvenience:cast_part";
    private static final DeferredRegister<RecipeType<?>> TYPES=DeferredRegister.create(Registries.RECIPE_TYPE,"ntmconvenience");
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS=DeferredRegister.create(Registries.RECIPE_SERIALIZER,"ntmconvenience");
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("ntmconvenience");
    static final Supplier<RecipeType<Casting>> TYPE=TYPES.register("casting",()->new RecipeType<Casting>(){
        public String toString(){return ID;}
    });
    private static final Supplier<RecipeSerializer<Casting>> SERIALIZER=SERIALIZERS.register("casting",()->new RecipeSerializer<Casting>(){
        final MapCodec<Casting> codec=RecordCodecBuilder.mapCodec(i->i.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("mold").forGetter(Casting::mold),
            NTMMaterial.CODEC.fieldOf("material").forGetter(Casting::material),
            ItemStack.CODEC.fieldOf("result").forGetter(Casting::result)).apply(i,Casting::new));
        final StreamCodec<RegistryFriendlyByteBuf,Casting> stream=StreamCodec.composite(
            ByteBufCodecs.registry(Registries.ITEM),Casting::mold,NTMMaterial.STREAM_CODEC,Casting::material,
            ItemStack.STREAM_CODEC,Casting::result,Casting::new);
        public MapCodec<Casting> codec(){return codec;}
        public StreamCodec<RegistryFriendlyByteBuf,Casting> streamCodec(){return stream;}
    });
    static void register(IEventBus bus){
        ITEMS.registerSimpleItem("cast_part",new Item.Properties());
        ITEMS.register(bus);TYPES.register(bus);SERIALIZERS.register(bus);
    }
    public static ItemStack find(Level level,ItemMold.Mold mold,NTMMaterial metal){
        if(level!=null&&metal!=null)for(var holder:level.getRecipeManager().getAllRecipesFor(TYPE.get())){
            var recipe=holder.value();
            if(recipe.material==metal&&recipe.mold instanceof ItemMold item&&item.mold==mold)return recipe.result.copy();
        }
        return null;
    }
    public boolean matches(RecipeInput input,Level level){return false;}
    public boolean canCraftInDimensions(int w,int h){return false;}
    public boolean isSpecial(){return true;}
    public ItemStack assemble(RecipeInput input,HolderLookup.Provider registry){return result.copy();}
    public ItemStack getResultItem(HolderLookup.Provider registry){return result;}
    public RecipeSerializer<Casting> getSerializer(){return SERIALIZER.get();}
    public RecipeType<Casting> getType(){return TYPE.get();}
}
