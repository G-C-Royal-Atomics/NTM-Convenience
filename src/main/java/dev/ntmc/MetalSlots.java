package dev.ntmc;

import com.google.gson.*;
import com.hbm.inventory.material.*;
import com.hbm.items.machine.ItemMold;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import java.util.*;
import static dev.ntmc.MachineBook.*;

final class MetalSlots {
    static final String CRUCIBLE="hbm:crucible", DIST="hbm:material_distribution", ARC="hbm:arc_furnace",
        ANN="hbm:annihilator", CAST=Casting.ID, PRESS="hbm:press";
    static final String GAS="hbm:gas_centrifuge",PED="hbm:pedestal",PA="hbm:particle_accelerator";
    static boolean wide(Row r){return r.type().equals(PED)&&r.data().has("pattern")&&r.data().getAsJsonArray("pattern").size()==5;}
    static int side(Row r){return wide(r)?5:3;}
    static void resize(Row r){
        int old=side(r),n=8-old,shift=(n-old)/2;
        var temp=new Row("","",new JsonObject());temp.data().addProperty("type",PED);
        var lines=new JsonArray();for(int y=0;y<n;y++)lines.add(" ".repeat(n));
        temp.data().add("pattern",lines);temp.data().add("key",new JsonObject());
        for(int i=0;i<old*old;i++){
            var in=part(r,0,i);if(in==null)continue;
            int x=i%old+shift,y=i/old+shift;
            if(x<0||y<0||x>=n||y>=n)throw new IllegalArgumentException("Сначала освободите внешний ряд");
            set(temp,0,x+y*n,in);
        }
        for(String k:List.of("pattern","key"))r.data().add(k,temp.data().get(k));
        if(n==5)r.data().remove("recipe_set");
    }
    static final String SAW=SawRecipe.ID, SMELT="minecraft:smelting";
    static final Set<String> EXTRA=Set.of(CRUCIBLE,DIST,ANN,CAST,SAW,SMELT);
    static boolean single(String id){return SAW.equals(id)||SMELT.equals(id);}
    static final List<String> MODELS=List.of("mechanism","barrel_light","barrel_heavy","grip","receiver_light","receiver_heavy","stock",
        "block","ingot","billet","blade","blades","c50","c9","nugget","pipe","plate","plate_cast","shell","stamp","wire","wire_dense");
    static int model(String mold){
        String shape=switch(mold.replace("hbm:mold_","")){
            case "ingots" -> "ingot";
            case "plates" -> "plate";
            case "plates_cast" -> "plate_cast";
            case "wires_dense" -> "wire_dense";
            default -> mold.replace("hbm:mold_","");
        };
        return Math.max(1,MODELS.indexOf(shape)+1);
    }
    static final String[] TITLES={"Вход","Выход","Жидкости • вход","Жидкости • выход","Материалы • вход","Расплавы • выход","Штамп","Форма"};
    static boolean grid(String type){return type.equals("hbm:ammo_press")||type.equals("hbm:pedestal");}
    static boolean material(int g){return g==4||g==5;}
    static boolean liquid(int g){return g==2||g==3;}
    static NTMMaterial metal(String id){return Mats.matByName.get(id);}
    static String field(Row r,int g){
        if(g==4)return "input_materials";
        if(g==5)return DIST.equals(r.type())?"materials":"output_materials";
        return KEYS[g];
    }
    static JsonElement part(Row r,int g,int i){
        var d=r.data();var type=r.type();
        if(single(type)){
            if(g==1)return d.get("result");
            if(g!=0)return null;
            var obj=d.get("ingredient");
            if(obj!=null&&obj.isJsonObject()&&obj.getAsJsonObject().has("base"))obj=obj.getAsJsonObject().get("base");
            return obj;
        }
        if(type.equals(GAS)&&g==2){
            if(!d.has("feed"))return null;
            var feed=new JsonObject();feed.add("type",d.get("feed"));feed.add("amount",d.get("consumed"));return feed;
        }
        if(g==6)return d.get("stamp");
        if(g==7)return d.get("mold");
        if(g==0&&grid(type)){
            if(!d.has("pattern"))return null;
            var line=d.getAsJsonArray("pattern").get(i/side(r)).getAsString();
            return d.getAsJsonObject("key").get(line.substring(i%side(r),i%side(r)+1));
        }
        if(type.equals(CAST)){
            if(g==1)return d.get("result");
            if(g==4)return d.get("material");
            return null;
        }
        if(type.equals(ANN)){
            if(g==0)return d.get("item");
            if(g==1&&d.has("milestones")&&i<d.getAsJsonArray("milestones").size())
                return d.getAsJsonArray("milestones").get(i).getAsJsonObject().get("payout");
            return null;
        }
        if(type.equals(DIST)&&g==0)return d.get("targets");
        if(g==5&&(type.equals("hbm:rotary_furnace")||type.equals("hbm:electrolyser_metal")))return d.get(i==0?"output_material":"output_material_2");
        var a=d.getAsJsonArray(field(r,g));
        return a!=null&&i<a.size()?a.get(i):null;
    }
    static void set(Row r,int g,int i,JsonElement value){
        var d=r.data();var t=r.type();
        if(single(t)){
            if(g==1){if(value==null)d.remove("result");else d.add("result",value);}
            else if(value==null)d.remove("ingredient");
            else{
                String id=value.getAsJsonObject().get("ingredient").getAsString();
                var input=new JsonObject();input.addProperty(id.startsWith("#")?"tag":"item",id.replaceFirst("^#",""));
                d.add("ingredient",input);
            }
            return;
        }
        if(t.equals(GAS)&&g==2){
            if(value==null){d.remove("feed");d.remove("icon");return;}
            var fluid=value.getAsJsonObject().get("type");
            d.add("feed",fluid);d.add("consumed",value.getAsJsonObject().get("amount"));
            var icon=JsonParser.parseString("{\"id\":\"hbm:fluid_icon\",\"components\":{\"hbm:fluid_content\":{\"amount\":0}}}").getAsJsonObject();
            icon.getAsJsonObject("components").getAsJsonObject("hbm:fluid_content").add("type",fluid);
            d.add("icon",icon);return;
        }
        if(g==0&&grid(t)){
            var keys=new JsonObject();var lines=new JsonArray();
            int n=side(r);for(int y=0;y<n;y++){
                String line="";
                for(int x=0;x<n;x++){
                    int at=y*n+x;var ingredient=at==i?value:part(r,0,at);
                    String letter=String.valueOf((char)('A'+at));
                    if(ingredient!=null)keys.add(letter,ingredient.deepCopy());
                    line+=ingredient==null?" ":letter;
                }
                lines.add(line);
            }
            d.add("key",keys);d.add("pattern",lines);return;
        }
        if(t.equals(ANN)&&g==1){
            if(!d.has("milestones"))d.add("milestones",new JsonArray());
            var a=d.getAsJsonArray("milestones");
            if(value==null){if(i<a.size())a.remove(i);return;}
            if(i>=a.size()){
                var m=new JsonObject();m.addProperty("amount","1");a.add(m);i=a.size()-1;
            }
            a.get(i).getAsJsonObject().add("payout",value);return;
        }
        String key=g==6?"stamp":g==7?"mold":t.equals(CAST)?(g==1?"result":"material"):
            t.equals(ANN)?"item":t.equals(DIST)&&g==0?"targets":
            g==5&&(t.equals("hbm:rotary_furnace")||t.equals("hbm:electrolyser_metal"))?(i==0?"output_material":"output_material_2"):null;
        if(key!=null){
            if(value==null)d.remove(key);
            else if(g==0)d.add(key,value.getAsJsonObject().get("ingredient"));
            else if(g==4)d.add(key,value.getAsJsonObject().get("material"));
            else d.add(key,value);
            return;
        }
        key=field(r,g);
        if(!d.has(key))d.add(key,new JsonArray());
        var arr=d.getAsJsonArray(key);
        if(value==null){if(i<arr.size())arr.remove(i);if(arr.isEmpty())d.remove(key);}
        else if(i<arr.size())arr.set(i,value);else arr.add(value);
    }
    static ItemMold mold(Row r){
        if(r.data().has("mold")&&BuiltInRegistries.ITEM.get(ResourceLocation.parse(r.data().get("mold").getAsString())) instanceof ItemMold m)return m;
        return null;
    }
    static JsonObject newPart(Row r,String label){
        String key=r.data().get("mold").getAsString().replace("hbm:mold_","");
        var obj=new JsonObject();obj.addProperty("id",Casting.PART);obj.addProperty("count",1);
        var c=new JsonObject();var data=new JsonObject();data.addProperty("ntmc_cast",r.key());
        c.add("minecraft:custom_data",data);c.addProperty("minecraft:custom_name",JSON.toJson(label));
        c.addProperty("minecraft:custom_model_data",model(key));obj.add("components",c);
        return obj;
    }
    static String label(JsonElement obj){
        if(obj!=null&&obj.isJsonObject()&&obj.getAsJsonObject().has("components")){
            var c=obj.getAsJsonObject().getAsJsonObject("components");
            if(c.has("minecraft:custom_name")){
                var n=JsonParser.parseString(c.get("minecraft:custom_name").getAsString());
                if(n.isJsonPrimitive())return n.getAsString();
            }
        }
        return "";
    }
    static void validate(Row r){
        var d=r.data();
        if(r.type().equals(PA)&&(part(r,0,1)==null||!d.has("momentum")||d.get("momentum").getAsInt()<0))throw new IllegalArgumentException("Нужны два входа и импульс ≥ 0");
        if(grid(r.type())&&(!d.has("key")||d.getAsJsonObject("key").size()==0))throw new IllegalArgumentException("Заполните сетку рецепта");
        if(r.type().equals(CRUCIBLE)&&d.has("input_materials")){
            var seen=new HashSet<String>();
            for(var e:d.getAsJsonArray("input_materials"))if(!seen.add(e.getAsJsonObject().get("material").getAsString()))
                throw new IllegalArgumentException("Повтор металла • увеличьте количество в одном слоте");
        }
        if(r.type().equals(PRESS)&&!d.has("stamp"))throw new IllegalArgumentException("Выберите штамп");
        if(r.type().equals(CAST)){
            if(mold(r)==null||!d.has("material")||!d.has("result"))throw new IllegalArgumentException("Нужны форма, металл и результат");
            return;
        }
        if(r.type().equals(ANN)&&(!d.has("item")||part(r,1,0)==null))throw new IllegalArgumentException("Выберите предмет и награду");
        for(int g=0;g<2;g++)if(part(r,g,0)==null&&part(r,g+2,0)==null&&part(r,g+4,0)==null
            &&(g==1||!d.has("key")&&!d.has("stage")))throw new IllegalArgumentException("Укажите вход и результат");
    }
}
