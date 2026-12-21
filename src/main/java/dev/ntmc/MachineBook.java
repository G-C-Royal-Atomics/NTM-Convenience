package dev.ntmc;

import com.google.gson.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;

final class MachineBook {
    static final String[] KEYS={"input_items","output_items","input_fluids","output_fluids"};
    static final Path FILE=FMLPaths.GAMEDIR.get().resolve("scripts/ntmconvenience.zs");
    static final Gson JSON=new GsonBuilder().disableHtmlEscaping().create();
    static final String HEADER="// NTM Convenience 1\n";
    record Blueprint(String title,String ingredient,String folder,Boolean both) {
        boolean craft(){return folder==null||Boolean.TRUE.equals(both);}
        String pool(String key){
            if(folder==null)return key;
            if(!Set.of("alt","discover","secret").contains(folder))throw new IllegalArgumentException("Неизвестный буклет");
            return folder+"."+key+"."+HexFormat.of().formatHex(title.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        JsonObject crafting(String pool){
            var json=JsonParser.parseString("""
                {"type":"minecraft:crafting_shapeless","ingredients":[{"item":"minecraft:paper"}],
                 "result":{"id":"hbm:blueprints","components":{}}}
                """).getAsJsonObject();
            var part=new JsonObject();
            part.addProperty(ingredient.startsWith("#")?"tag":"item",ingredient.replaceFirst("^#",""));
            json.getAsJsonArray("ingredients").add(part);
            var components=json.getAsJsonObject("result").getAsJsonObject("components");
            components.addProperty("hbm:blueprint_pool",pool(pool));
            components.addProperty("minecraft:custom_name",JSON.toJson(title));
            return json;
        }
    }
    record Row(String key,String original,JsonObject data,Blueprint plan) {
        Row(String key,String original,JsonObject data){this(key,original,data,null);}
        JsonObject compiled(){
            if(plan==null)return data;
            var recipe=data.deepCopy();
            if(!recipe.has("blueprint_pools_528")||!recipe.get("blueprint_pools_528").toString().contains("528.ntmc_"))
                recipe.remove("blueprint_pools_528");
            var pools=new JsonArray();pools.add(plan.pool(key));
            recipe.add("blueprint_pools",pools);
            return recipe;
        }
        String type(){return data.get("type").getAsString();}
        Row copy(boolean create){
            var json=data.deepCopy();
            if(create)json.remove("name");
            else if(!MetalSlots.single(type())&&!type().equals(MetalSlots.DIST)&&!type().equals(MetalSlots.ANN)&&!original.isEmpty()&&!json.has("name"))json.addProperty("name",original.substring(original.lastIndexOf('/')+1));
            return new Row(create?"ntmc_"+UUID.randomUUID().toString().replace("-",""):key,create?"":original,json,create?null:plan);
        }
    }
    final Map<String,Row> base=new LinkedHashMap<>(), edits=new LinkedHashMap<>();
    final Map<String,int[]> limits=new TreeMap<>();
    private String last;

    private static boolean matches(JsonObject condition){
        return switch(condition.get("type").getAsString()){
            case "hbm:flag" -> com.hbm.inventory.recipes.loader.RecipeConditions.test(condition.get("name").getAsString());
            case "neoforge:mod_loaded" -> ModList.get().isLoaded(condition.get("modid").getAsString());
            case "neoforge:true" -> true;
            case "neoforge:not" -> condition.has("value")&&!matches(condition.getAsJsonObject("value"));
            default -> false;
        };
    }
    private static boolean enabled(JsonObject data){
        if(!data.has("neoforge:conditions"))return true;
        for(var entry:data.getAsJsonArray("neoforge:conditions")){
            var condition=entry.getAsJsonObject();
            if(!matches(condition))return false;
        }
        return true;
    }
    MachineBook() throws IOException {
        Path dir=ModList.get().getModFileById("hbm").getFile().findResource("data","hbm","recipe");
        try(var paths=Files.walk(dir)){
            for(var p:paths.filter(f->f.toString().endsWith(".json")).sorted().toList()){
                var data=JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                if(!data.has("type")||!MetalSlots.EXTRA.contains(data.get("type").getAsString())&&Arrays.stream(KEYS).noneMatch(data::has))continue;
                String type=data.get("type").getAsString();
                if(!type.startsWith("hbm:")&&!type.equals(MetalSlots.SMELT)||!BuiltInRegistries.RECIPE_TYPE.containsKey(ResourceLocation.parse(type)))continue;
                String path=dir.relativize(p).toString().replace('\\','/');
                String id="hbm:"+path.substring(0,path.length()-5);
                boolean active=enabled(data);
                data.remove("neoforge:conditions");
                var row=new Row("ntmc_"+UUID.nameUUIDFromBytes(id.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString().replace("-",""),id,data);
                if(active)base.put(row.key,row);
                var sizes=limits.computeIfAbsent(type,t->new int[4]);
                for(int i=0;i<4;i++)if(data.has(KEYS[i]))sizes[i]=Math.max(sizes[i],data.getAsJsonArray(KEYS[i]).size());
            }
        }
        if(limits.containsKey("hbm:assembly_machine"))limits.get("hbm:assembly_machine")[0]=12;
        var types=new HashSet<String>();
        for(Row row:base.values())types.add(row.type());
        last=read();
        if(last!=null){
            for(String line:last.lines().filter(s->s.startsWith("// row ")).toList()){
                Row row=JSON.fromJson(line.substring(7),Row.class);
                edits.put(row.key,row);
            }
            for(Row row:edits.values())types.add(row.type());
            if(!last.equals(script(edits)))throw new IOException("Файл .zs изменён вручную");
        }
        limits.keySet().retainAll(types);
        limits.put(Casting.ID,new int[4]);
        limits.put(SawRecipe.ID,new int[]{1,1,0,0});
        limits.put(MetalSlots.SMELT,new int[]{1,1,0,0});
        limits.putIfAbsent(MetalSlots.ANN,new int[4]);
    }
    static String read() throws IOException {return Files.exists(FILE)?Files.readString(FILE).replace("\r\n","\n"):null;}
    static String script(Map<String,Row> rows) throws IOException {
        var out=new StringBuilder(HEADER);
        var used=new HashSet<String>();
        var casts=new HashSet<String>();
        for(var r:rows.values()){
            if(!MetalSlots.single(r.type())&&!r.type().equals(Casting.ID)&&!r.type().matches("hbm:[a-z0-9_]+")||!r.key.matches("ntmc_[a-f0-9]{32}")||!r.original.matches("(hbm:[a-z0-9_./-]+)?"))
                throw new IOException("Некорректное имя рецепта");
            if(r.type().equals(Casting.ID)&&!casts.add(r.data.get("mold")+" "+r.data.get("material")))
                throw new IOException("Эта форма с этим металлом уже занята");
            String prefix="<recipetype:"+r.type()+">.";
            out.append("// row ").append(JSON.toJson(r)).append('\n');
            if(!r.original.isEmpty())out.append(prefix).append("removeByName(\"").append(r.original).append("\");\n");
            int variant=0;
            for(var json:StageRecipes.compile(r)){
                String id=variant==0?r.key:r.key+"_v"+variant;
                if(variant>0&&json.has("name"))json.addProperty("name",id);
                out.append(MetalSlots.wide(r)?"<recipetype:"+WideRitual.ID+">.":prefix).append("addJsonRecipe(\"").append(id).append("\", ").append(JSON.toJson(json)).append(");\n");
                variant++;
            }
            if(r.plan!=null){
                if(!MachineTypes.blueprints(r.type()))throw new IOException("У машины нет слота чертежа");
                if(!r.plan.craft())continue;
                if(!used.add(r.plan.ingredient))throw new IOException("Для этого материала уже есть чертёж");
                out.append("craftingTable.addJsonRecipe(\"").append(r.key).append("_bp\", ")
                    .append(JSON.toJson(r.plan.crafting(r.key))).append(");\n");
            }
        }
        return out.toString();
    }
    void write(Row row,boolean revert) throws IOException {
        var next=new LinkedHashMap<>(edits);
        if(revert)next.remove(row.key);else next.put(row.key,row);
        String content=script(next);
        Files.createDirectories(FILE.getParent());
        if(!Objects.equals(last,read()))throw new IOException("Файл изменён. Откройте редактор заново");
        if(last!=null)Files.copy(FILE,FILE.resolveSibling("ntmconvenience.zs.bak"),StandardCopyOption.REPLACE_EXISTING);
        Path tmp=Files.createTempFile(FILE.getParent(),"ntmc",".tmp");
        try{
            Files.writeString(tmp,content);
            Files.move(tmp,FILE,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
        last=content;edits.clear();edits.putAll(next);
    }
}
