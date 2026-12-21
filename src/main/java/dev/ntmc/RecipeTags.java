package dev.ntmc;

import com.google.gson.*;
import java.util.*;
import net.minecraft.core.registries.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluids;

final class RecipeTags {
    static List<String> fluids(String tag){
        var key=TagKey.create(Registries.FLUID,ResourceLocation.parse(tag.substring(1)));
        return BuiltInRegistries.FLUID.getTag(key).stream().flatMap(set->set.stream())
            .map(h->h.value()).filter(f->f!=Fluids.EMPTY&&f.defaultFluidState().isSource())
            .map(f->BuiltInRegistries.FLUID.getKey(f).toString()).distinct().sorted().toList();
    }

    static String result(String tag,boolean fluid){
        if(fluid)return fluids(tag).stream().findFirst().orElse("");
        var key=TagKey.create(Registries.ITEM,ResourceLocation.parse(tag.substring(1)));
        return BuiltInRegistries.ITEM.getTag(key).stream().flatMap(set->set.stream())
            .map(h->BuiltInRegistries.ITEM.getKey(h.value()).toString())
            .filter(id->!id.equals("minecraft:air")&&!id.equals(Casting.PART))
            .sorted().findFirst().orElse("");
    }

    private static void outputs(JsonObject data,boolean save){
        for(String field:List.of("output_items","output_fluids","result","milestones")){
            if(!data.has(field))continue;
            boolean fluid=field.equals("output_fluids");
            String key=fluid?"type":"id";
            var value=data.get(field);
            Iterable<JsonElement> list=value.isJsonArray()?value.getAsJsonArray():List.of(value);
            for(var e:list){
                if(!e.isJsonObject())continue;
                var obj=e.getAsJsonObject();
                if(field.equals("milestones")){
                    if(!obj.has("payout")||!obj.get("payout").isJsonObject())continue;
                    obj=obj.getAsJsonObject("payout");
                }
                if(!obj.has(key)||!obj.get(key).isJsonPrimitive())continue;
                String id=obj.get(key).getAsString();
                if(!id.startsWith("#"))continue;
                if(save){
                    String resolved=result(id,fluid);
                    if(resolved.isEmpty())throw new IllegalArgumentException("Нет результата для "+id);
                    obj.addProperty("ntmc_result",resolved);
                }else{
                    var resolved=obj.remove("ntmc_result");
                    if(resolved==null)throw new IllegalArgumentException("Пересохраните тег "+id);
                    obj.add(key,resolved);
                }
            }
        }
    }

    static void snapshot(JsonObject data){
        outputs(data,true);
        if(!data.has("input_fluids"))return;
        for(var element:data.getAsJsonArray("input_fluids")){
            var input=element.getAsJsonObject();
            input.remove("ntmc_sources");
            String id=input.get("type").getAsString();
            if(!id.startsWith("#"))continue;
            var values=fluids(id);
            if(values.isEmpty())throw new IllegalArgumentException("Нет источников жидкости в "+id);
            input.add("ntmc_sources",MachineBook.JSON.toJsonTree(values));
        }
    }

    static List<JsonObject> variants(JsonObject recipe){
        recipe=recipe.deepCopy();
        outputs(recipe,false);
        List<JsonObject> result=List.of(recipe);
        if(!recipe.has("input_fluids"))return result;
        var inputs=recipe.getAsJsonArray("input_fluids");
        for(int i=0;i<inputs.size();i++){
            var entry=inputs.get(i).getAsJsonObject();
            if(!entry.get("type").getAsString().startsWith("#"))continue;
            var sources=entry.getAsJsonArray("ntmc_sources");
            if(sources==null||sources.isEmpty())throw new IllegalArgumentException("Пустой тег жидкости");
            if((long)result.size()*sources.size()>512)throw new IllegalArgumentException("Больше 512 сочетаний. Выберите более узкий тег");
            var next=new ArrayList<JsonObject>();
            for(var old:result)for(var source:sources){
                var copy=old.deepCopy();
                var input=copy.getAsJsonArray("input_fluids").get(i).getAsJsonObject();
                input.remove("ntmc_sources");
                input.addProperty("type",source.getAsString());
                next.add(copy);
            }
            result=next;
        }
        return result;
    }
}
