package dev.ntmc;

import com.hbm.inventory.recipes.PedestalRecipes.ExtraCondition;
import com.hbm.inventory.recipes.ingredient.CountIngredient;
import com.mojang.serialization.*;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.bus.api.IEventBus;
import java.util.*;
import java.util.function.Supplier;

public record WideRitual(List<Cell> cells,ExtraCondition extra,ItemStack result,float chance) implements Recipe<RecipeInput> {
    static final String ID="ntmconvenience:altar_5x5";
    public record Cell(int index,CountIngredient input){
        static final Codec<Cell> CODEC=RecordCodecBuilder.create(i->i.group(
            Codec.intRange(0,24).fieldOf("slot").forGetter(Cell::index),
            CountIngredient.CODEC.fieldOf("input").forGetter(Cell::input)).apply(i,Cell::new));
    }
    private static final DeferredRegister<RecipeType<?>> TYPES=DeferredRegister.create(Registries.RECIPE_TYPE,"ntmconvenience");
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS=DeferredRegister.create(Registries.RECIPE_SERIALIZER,"ntmconvenience");
    public static final Supplier<RecipeType<WideRitual>> TYPE=TYPES.register("altar_5x5",()->new RecipeType<WideRitual>(){
        public String toString(){return ID;}
    });
    private static final Supplier<RecipeSerializer<WideRitual>> SERIALIZER=SERIALIZERS.register("altar_5x5",()->new RecipeSerializer<WideRitual>(){
        final MapCodec<WideRitual> codec=RecordCodecBuilder.mapCodec(i->i.group(
            Cell.CODEC.listOf().validate(c->c.isEmpty()||c.stream().map(Cell::index).distinct().count()!=c.size()
                ?DataResult.error(()->"Empty or duplicate altar slots"):DataResult.success(c)).fieldOf("cells").forGetter(WideRitual::cells),
            Codec.STRING.xmap(s->ExtraCondition.valueOf(s.toUpperCase(Locale.ROOT)),e->e.name().toLowerCase(Locale.ROOT))
                .optionalFieldOf("extra",ExtraCondition.NONE).forGetter(WideRitual::extra),
            ItemStack.CODEC.fieldOf("result").forGetter(WideRitual::result),
            Codec.floatRange(0,1).optionalFieldOf("chance",1f).forGetter(WideRitual::chance)).apply(i,WideRitual::new));
        public MapCodec<WideRitual> codec(){return codec;}
        public StreamCodec<RegistryFriendlyByteBuf,WideRitual> streamCodec(){return ByteBufCodecs.fromCodecWithRegistries(codec.codec());}
    });
    static void register(IEventBus bus){TYPES.register(bus);SERIALIZERS.register(bus);}
    public boolean accepts(ItemStack[] stacks,int occupied){
        if(occupied!=cells.size())return false;
        for(var cell:cells){
            var s=stacks[cell.index];
            if(s.isEmpty()||s.getCount()!=cell.input.count()||!cell.input.matchesItem(s))return false;
        }
        return true;
    }
    public boolean matches(RecipeInput input,Level level){return false;}
    public boolean canCraftInDimensions(int w,int h){return false;}
    public boolean isSpecial(){return true;}
    public ItemStack assemble(RecipeInput input,HolderLookup.Provider registry){return result.copy();}
    public ItemStack getResultItem(HolderLookup.Provider registry){return result.copy();}
    public RecipeSerializer<WideRitual> getSerializer(){return SERIALIZER.get();}
    public RecipeType<WideRitual> getType(){return TYPE.get();}
}
