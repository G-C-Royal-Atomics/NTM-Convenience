package dev.ntmc;

import com.google.gson.*;
import java.util.*;
import static dev.ntmc.MachineBook.*;
import static dev.ntmc.MetalSlots.*;

final class StageRecipes {
    static boolean mode528(){return com.hbm.inventory.recipes.loader.RecipeConditions.test("enable_528");}

    static List<JsonObject> compile(Row row){
        var result=new ArrayList<JsonObject>();
        for(var d:RecipeTags.variants(row.compiled())){
            if(wide(row)){
                var recipe=new JsonObject();recipe.addProperty("type",WideRitual.ID);
                if(d.has("extra"))recipe.add("extra",d.get("extra"));
                var cells=new JsonArray();
                for(int i=0;i<25;i++){
                    var input=part(row,0,i);if(input==null)continue;
                    var cell=new JsonObject();cell.addProperty("slot",i);cell.add("input",input);cells.add(cell);
                }
                recipe.add("cells",cells);
                var output=d.getAsJsonArray("output_items").get(0);
                var stack=new JsonObject();
                if(output.isJsonPrimitive())stack.addProperty("id",output.getAsString());
                else if(output.isJsonObject())stack=output.getAsJsonObject();
                else throw new IllegalArgumentException("Для 5×5 выберите один результат");
                if(stack.has("chance"))recipe.add("chance",stack.remove("chance"));
                recipe.add("result",stack);result.add(recipe);
            }else if(row.type().equals(GAS)&&d.has("ntmc_steps")){
                int steps=d.remove("ntmc_steps").getAsInt();
                if(steps<1||steps>256)throw new IllegalArgumentException("Укажите от 1 до 256 ступеней");
                String stage=d.get("stage").getAsString();
                for(int i=1;i<steps;i++){
                    var link=new JsonObject();
                    for(var key:List.of("type","stage","feed","duration","power","consumed","order","icon"))
                        if(d.has(key))link.add(key,d.get(key));
                    String next=row.key()+"_step_"+(i+1);
                    link.addProperty("next",next);
                    link.add("produced",d.get("consumed"));
                    link.add("output_items",JsonParser.parseString("[[{\"data\":{},\"weight\":1}]]"));
                    result.add(link);
                    d.remove("feed");d.addProperty("stage",next);
                }
                result.add(d);
            }else result.add(d);
        }
        return result;
    }

    static List<Row> gasRows(MachineBook book,Row active){
        var map=new LinkedHashMap<>(book.base);map.putAll(book.edits);map.put(active.key(),active);
        return map.values().stream().filter(r->r.type().equals(GAS)&&r.data().has("stage")).toList();
    }
    static int before(MachineBook book,Row active){
        var rows=gasRows(book,active);var stage=active.data().get("stage");
        Set<JsonElement> seen=new HashSet<>();int count=0;
        while(stage!=null&&seen.add(stage)){
            Row prev=null;
            for(var r:rows)if(stage.equals(r.data().get("next"))){prev=r;break;}
            if(prev==null)break;
            count+=steps(prev);stage=prev.data().get("stage");
        }
        return count;
    }
    static int steps(Row r){return r.data().has("ntmc_steps")?r.data().get("ntmc_steps").getAsInt():1;}
    static void validateGas(MachineBook book,Row row){
        var d=row.data();
        if(!d.has("feed")&&before(book,row)==0)throw new IllegalArgumentException("Выберите исходную жидкость");
        if(d.has("feed"))for(var r:gasRows(book,row))if(!r.key().equals(row.key())&&d.get("feed").equals(r.data().get("feed")))
            throw new IllegalArgumentException("Жидкость занята. Измените ступень "+r.data().get("stage").getAsString());
        int use=d.get("consumed").getAsInt();
        if(use<1||use>8000)throw new IllegalArgumentException("Расход от 1 до 8000 мБ");
    }
    static JsonObject blueprint(String pool,String title){
        var output=new JsonObject();output.addProperty("id","hbm:blueprints");output.addProperty("count",1);
        var c=new JsonObject();c.addProperty("hbm:blueprint_pool",pool);c.addProperty("minecraft:custom_name",JSON.toJson(title));
        output.add("components",c);return output;
    }
    static String pool(JsonElement item){
        if(item==null||!item.isJsonObject()||!item.getAsJsonObject().has("components"))return "";
        var c=item.getAsJsonObject().getAsJsonObject("components");
        return c.has("hbm:blueprint_pool")?c.get("hbm:blueprint_pool").getAsString():"";
    }
    static Map<String,JsonObject> plans(MachineBook book){
        var map=new LinkedHashMap<>(book.base);map.putAll(book.edits);
        Map<String,JsonObject> plans=new TreeMap<>();
        for(var r:map.values())if(r.type().equals(ANN)&&r.data().has("milestones"))
            for(var step:r.data().getAsJsonArray("milestones")){
                var out=step.getAsJsonObject().get("payout");String p=pool(out);
                if(p.startsWith("528."))plans.put(p,out.getAsJsonObject());
            }
        return plans;
    }
}
