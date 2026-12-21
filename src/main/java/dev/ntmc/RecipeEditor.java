package dev.ntmc;

import com.google.gson.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.material.Fluids;
import java.util.*;
import static dev.ntmc.MachineBook.*;
import static dev.ntmc.MetalSlots.*;

final class RecipeEditor extends Screen implements RecipePreview {
    private final Screen parent;
    private MachineBook book;
    private Map<String,JsonObject> planLabels=Map.of();
    private int x,y,page,group,index;
    private String machine="",filter="",message="";
    private Row row;
    private EditBox search,amount,ticks,power,chance,kyu,extra,partName;
    private String extraKey;
    private boolean tags;
    private String matching="";
    private int pendingCount;
    private PlanEditor planPicker;
    private boolean picking;
    private ResourceLocation panel;
    private record Entry(String id,String label,String icon,Runnable select){}
    private record Slot(int group,int index,int x,int y){}
    private final List<Slot> slots=new ArrayList<>();
    private final List<Entry> entries=new ArrayList<>(),visible=new ArrayList<>();
    private final List<String> labels=new ArrayList<>();
    private final Map<String,String> names=new HashMap<>();
    private final Map<String,ItemStack> icons=new HashMap<>();
    private final Map<String,ResourceLocation> liquids=new HashMap<>();
    private int size;
    RecipeEditor(Screen parent){
        super(Component.literal("Рецепты машин NTM"));this.parent=parent;
        try{book=new MachineBook();}catch(Exception ex){error(ex);}
    }
    private void error(Exception ex){message=Objects.toString(ex.getMessage(),ex.toString());}
    private Button button(String s,int a,int b,int w,Runnable fn){
        return addRenderableWidget(Button.builder(Component.literal(s),v->fn.run()).bounds(x+a,y+b,w,18).build());
    }
    private EditBox field(int a,int b,int w,String value){
        var box=addRenderableWidget(new EditBox(font,x+a,y+b,w,16,Component.empty()));
        box.setMaxLength(128);box.setValue(value);return box;
    }
    private void reset(){filter="";page=0;message="";rebuildWidgets();}
    @Override public void onClose(){
        if(planPicker!=null){endPlanPick(null);return;}
        if(picking){picking=false;tags=false;matching="";}
        else if(row!=null)row=null;
        else if(!machine.isEmpty())machine="";
        else{minecraft.setScreen(parent);return;}
        reset();
    }
    private String name(String id){
        return names.computeIfAbsent(id,key->{
            if(key.startsWith("~")){
                var mat=metal(key.substring(1));
                return mat==null?key.substring(1):mat.getLocalizedName().getString();
            }
            var location=ResourceLocation.tryParse(key);
            if(location==null)return key;
            if(BuiltInRegistries.ITEM.containsKey(location))return BuiltInRegistries.ITEM.get(location).getDescription().getString();
            if(BuiltInRegistries.FLUID.containsKey(location))return BuiltInRegistries.FLUID.get(location).getFluidType().getDescription().getString();
            return key;
        });
    }
    private String machineName(String id){
        return switch(id){
            case SAW -> "Лесопилка";
            case SMELT -> "Электропечь • плавка";
            case CAST -> "Литьё в форму";
            case DIST -> "Тигель • переплавка";
            case CRUCIBLE -> "Тигель • сплавы";
            case ANN -> "Утилизатор • 528";
            case PA -> "Ускоритель частиц";
            case "hbm:anvil_construction" -> "Наковальня • сборка";
            case "hbm:anvil_smithing" -> "Наковальня • ковка";
            case "hbm:electrolyser_fluid" -> "Электролизёр • жидкости";
            case "hbm:electrolyser_metal" -> "Электролизёр • металл";
            default -> name(MachineTypes.icon(id));
        };
    }
    private boolean fluidPicker(){return planPicker==null&&liquid(group);}
    private void beginPick(){
        pendingCount=positive(amount);tags=false;matching="";picking=true;reset();
    }
    private void endPlanPick(String key){
        var target=planPicker;
        if(key!=null)target.material=key;
        planPicker=null;picking=false;tags=false;matching="";filter="";page=0;
        minecraft.setScreen(target);
    }
    private void listTags(String item){
        matching=item;tags=true;reset();
    }
    private static String stampIcon(String code){
        var stamps=com.hbm.inventory.recipes.StampTypes.stampsOf(code);
        if(!stamps.isEmpty())return BuiltInRegistries.ITEM.getKey(stamps.getFirst()).toString();
        return "hbm:stamp_"+(code.startsWith("printing")?"book_"+code:code.startsWith("c")&&!code.equals("circuit")?code.substring(1):"steel_"+code);
    }
    private String slotKey(int g,JsonElement e){
        if(e==null)return "";
        if(material(g))return "~"+id(e);
        if(!StageRecipes.pool(e).isEmpty()){
            String key="!bp"+StageRecipes.pool(e);
            icons.put(key,com.hbm.items.machine.ItemBlueprints.make(StageRecipes.pool(e)));
            names.put(key,label(e).isBlank()?StageRecipes.pool(e):label(e));return key;
        }
        if(g==6)return stampIcon(id(e));
        if(id(e).equals(Casting.PART)&&!label(e).isEmpty()){
            var c=e.getAsJsonObject().getAsJsonObject("components");
            var custom=c.getAsJsonObject("minecraft:custom_data");
            String code=custom!=null&&custom.has("ntmc_cast")?custom.get("ntmc_cast").getAsString():"";
            var source=row!=null&&row.key().equals(code)?row:book.edits.get(code);
            String metal=source==null?"":id(source.data().get("material"));
            String mold=source==null?"":id(source.data().get("mold"));
            String key="!"+e+"|"+metal+"|"+mold;
            if(!icons.containsKey(key)){
                var stack=BuiltInRegistries.ITEM.get(ResourceLocation.parse(Casting.PART)).getDefaultInstance();
                var tag=new net.minecraft.nbt.CompoundTag();
                if(source==null)tag.putString("ntmc_cast",code);
                else tag.putString("material",metal);
                stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.of(tag));
                if(!mold.isEmpty())stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(MetalSlots.model(mold)));
                else if(c.has("minecraft:custom_model_data"))stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(c.get("minecraft:custom_model_data").getAsInt()));
                icons.put(key,stack);names.put(key,label(e));
            }
            return key;
        }
        return id(e);
    }
    private void specialChoices(){
        if(material(group)){
            for(var m:com.hbm.inventory.material.Mats.orderedList){
                if(machine.equals(CAST)&&m.smeltable!=com.hbm.inventory.material.NTMMaterial.SmeltingBehavior.SMELTABLE)continue;
                String key=m.tagPath;
                entries.add(new Entry(key,name("~"+key),"~"+key,()->replace(key)));
            }
        }else if(group==6){
            var types=new TreeSet<String>();
            for(var r:book.base.values())if(r.type().equals(PRESS))types.add(id(r.data().get("stamp")));
            for(var item:BuiltInRegistries.ITEM)if(item instanceof com.hbm.items.machine.ItemStamp)
                types.addAll(com.hbm.inventory.recipes.StampTypes.typesOf(item.getDefaultInstance()));
            for(var code:types){
                String key=stampIcon(code);
                entries.add(new Entry(code,name(key),key,()->replace(code)));
            }
        }else for(var item:BuiltInRegistries.ITEM)if(item instanceof com.hbm.items.machine.ItemMold m){
            String key=BuiltInRegistries.ITEM.getKey(item).toString();
            entries.add(new Entry(key,name(key)+" • "+m.mold.getCost()+" ед.",key,()->replace(key)));
        }
    }
    private void customChoices(){
        if(group==0&&StageRecipes.mode528())StageRecipes.plans(book).forEach((pool,payout)->{
            String title=label(payout);
            entries.add(new Entry("hbm:blueprints "+pool,title.isBlank()?pool:title,"hbm:blueprints",()->{
                var input=payout.deepCopy();input.remove("id");input.addProperty("ingredient","hbm:blueprints");
                input.addProperty("count",pendingCount);MetalSlots.set(row,0,index,input);picking=false;reset();
            }));
        });
        for(var r:book.edits.values())if(r.type().equals(CAST)){
            var result=part(r,1,0);
            if(!id(result).equals(Casting.PART))continue;
            var key=slotKey(1,result);
            entries.add(new Entry(Casting.PART+" "+r.key(),name(key),key,()->{
                var o=result.deepCopy().getAsJsonObject();
                if(group==0){o.remove("id");o.addProperty("ingredient",Casting.PART);}
                o.addProperty("count",pendingCount);MetalSlots.set(row,group,index,o);
                picking=false;reset();
            }));
        }
    }
    private void area(int g,int n,int top){
        labels.add(g+" "+top);
        for(int i=0;i<n;i++)slot(g,i,4+i%9*19,32+top+19*(i/9));
    }
    private boolean specialLayout(){
        if(machine.equals(PED)){
            panel=null;
            if(wide(row))for(int i=0;i<25;i++)slot(0,i,8+i%5*19,24+i/5*19);
            else{
                int[] u={-2,0,2,-3,0,3,-2,0,2},v={-2,-3,-2,0,0,0,2,3,2};
                for(int i=0;i<9;i++)slot(0,i,48+u[i]*14,64+v[i]*14);
            }
            slot(1,0,137,64);return true;
        }
        if(machine.equals(GAS)){
            panel=null;
            if(row.data().has("feed")||StageRecipes.before(book,row)==0)area(2,1,1);
            area(1,4,42);return true;
        }
        if(machine.equals(PA)){panel=null;area(0,2,1);area(1,2,44);return true;}
        if(grid(machine)){
            for(int i=0;i<9;i++)slot(0,i,16+i%3*18,35+i/3*18);
            slot(1,0,114,53);return true;
        }
        switch(machine){
            case SAW,SMELT -> {area(0,1,4);area(1,1,48);}
            case ARC -> {area(0,1,1);area(1,1,40);area(5,8,79);}
            case CRUCIBLE -> {area(4,9,3);area(5,9,44);}
            case DIST -> {area(0,1,3);area(5,9,44);}
            case CAST -> {area(7,1,1);area(4,1,36);area(1,1,71);}
            case ANN -> {area(0,1,4);area(1,Math.max(1,Math.min(9,1+row.data().getAsJsonArray("milestones").size())),46);}
            case "hbm:rotary_furnace","hbm:electrolyser_metal" -> {
                int h=0;int[] sizes=book.limits.get(machine);
                for(int g=0;g<4;g++)if(sizes[g]>0){area(g,sizes[g],h);h+=34;}
                area(5,machine.equals("hbm:rotary_furnace")?1:2,h);
            }
            default -> {return false;}
        }
        panel=null;return true;
    }
    private void createPart(){
        if(!commit())return;
        if(mold(row)==null||part(row,4,0)==null){message="Сначала выберите форму и металл";return;}
        String title=partName.getValue().strip();
        if(title.isEmpty()){message="Введите название детали";return;}
        MetalSlots.set(row,1,0,newPart(row,title));group=1;index=0;reset();
    }
    private static String id(JsonElement e){
        if(e==null)return "";
        if(e.isJsonPrimitive())return e.getAsString();
        if(e.isJsonArray())return e.getAsJsonArray().isEmpty()?"":id(e.getAsJsonArray().get(0));
        if(e.isJsonObject())for(var key:List.of("data","ingredient","id","item","type","tag","material"))
            if(e.getAsJsonObject().has(key))return (key.equals("tag")?"#":"")+id(e.getAsJsonObject().get(key));
        return "";
    }
    private static int count(JsonElement e,int g){
        String key=g<2?"count":"amount";
        if(e!=null&&e.isJsonObject()&&e.getAsJsonObject().has(key))return e.getAsJsonObject().get(key).getAsInt();
        return e==null&&material(g)?72:e==null&&liquid(g)?1000:1;
    }
    private void list(Row r){
        if(!r.type().equals(machine))return;
        String icon="";
        for(int g:new int[]{1,3,5,0,2,4})if(!(icon=slotKey(g,part(r,g,0))).isEmpty())break;
        String input=slotKey(0,part(r,0,0));
        if(grid(machine))for(int i=1;i<side(r)*side(r)&&input.isEmpty();i++)input=id(part(r,0,i));
        if(input.isEmpty())input=id(part(r,2,0));
        if(input.isEmpty())input=slotKey(4,part(r,4,0));
        entries.add(new Entry(r.original()+" "+r.data(),(book.edits.containsKey(r.key())?"* ":"")+name(icon)+"  ←  "+name(input),icon,()->edit(r,false)));
    }
    private void create(){
        if(Set.of(PED,GAS,PA).contains(machine)){
            row=new Row("ntmc_"+UUID.randomUUID().toString().replace("-",""),"",new JsonObject());
            var data=row.data();data.addProperty("type",machine);
            if(machine.equals(PA))data.addProperty("momentum",10000);
            if(machine.equals(GAS)){
                data.addProperty("stage",row.key());data.addProperty("consumed",1000);data.addProperty("ntmc_steps",1);
                data.addProperty("duration",150);data.addProperty("power",200);
            }
            group=machine.equals(GAS)?2:0;index=0;reset();return;
        }
        if(machine.equals("hbm:chemical_plant")){
            var data=new JsonObject();data.addProperty("type",machine);
            data.addProperty("duration",100);data.addProperty("power",250);
            row=new Row("","",data).copy(true);group=0;index=0;reset();return;
        }
        if(machine.equals(CAST)||machine.equals(ANN)||single(machine)){
            var data=new JsonObject();data.addProperty("type",machine);
            if(machine.equals(SMELT)){data.addProperty("experience",0.1);data.addProperty("cookingtime",200);}
            if(machine.equals(ANN))data.add("milestones",new JsonArray());
            row=new Row("","",data).copy(true);
            group=machine.equals(CAST)?7:0;index=0;reset();return;
        }
        var sample=java.util.stream.Stream.concat(book.base.values().stream(),book.edits.values().stream()).filter(r->r.type().equals(machine)).findFirst().orElseThrow();
        row=sample.copy(true);
        if(grid(machine)){
            row.data().remove("pattern");row.data().remove("key");row.data().remove("output_items");
        }else if(Set.of(CRUCIBLE,ARC,DIST,PRESS,"hbm:rotary_furnace","hbm:electrolyser_metal").contains(machine)){
            for(String k:List.of("input_items","output_items","input_materials","output_materials","output_material","output_material_2","input_fluids","materials","targets","icon"))row.data().remove(k);
        }else if(row.data().keySet().stream().allMatch(k->Set.of("type","order","duration","power","input_items","output_items","input_fluids","output_fluids").contains(k)))
            for(String key:KEYS)row.data().remove(key);
        group=0;index=0;reset();
    }
    private void edit(Row r,boolean create){
        row=r.copy(create);
        if(create&&machine.equals(GAS)){
            row.data().addProperty("stage",row.key());
            for(String k:List.of("feed","next","produced","dead_end_items","dead_end_volume","icon"))row.data().remove(k);
        }
        group=0;index=0;reset();
    }
    @Override protected void init(){
        x=width/2-154;y=height/2-115;
        slots.clear();entries.clear();visible.clear();labels.clear();panel=null;
        button("Назад",0,210,56,this::onClose);
        if(book==null)return;
        if(row!=null&&!picking){editor();return;}
        if(picking){
            picker();
        }else if(machine.isEmpty()){
            for(var type:book.limits.keySet()){
                String icon=MachineTypes.icon(type);
                entries.add(new Entry(type+" "+icon,machineName(type),icon,()->{machine=type;reset();}));
            }
        }else{
            book.edits.values().forEach(this::list);
            book.base.values().stream().filter(r->!book.edits.containsKey(r.key())).forEach(this::list);
            button("+ Создать",220,18,88,this::create);
        }
        search=field(2,19,(picking||!machine.isEmpty())?212:304,filter);
        search.setHint(Component.literal(picking&&fluidPicker()&&!tags?"Название, ID или <fluid:…>":"Поиск по названию или ID"));
        search.setResponder(s->{filter=s;page=0;updateList();});
        setFocused(search);
        size=picking?120:14;
        button("<",65,210,22,()->{if(page>0)page--;});
        button(">",156,210,22,()->{if((page+1)*size<visible.size())page++;});
        updateList();
    }
    private boolean canApplyTag(){
        return planPicker!=null||group<4&&!(machine.equals(GAS)&&fluidPicker());
    }
    private boolean tagOutput(){return planPicker==null&&(group==1||group==3);}
    private void applyTag(String tag){
        if(planPicker!=null){endPlanPick(tag);return;}
        if(machine.equals(GAS)&&fluidPicker()){showMembers(tag);return;}
        if(tagOutput()&&RecipeTags.result(tag,fluidPicker()).isEmpty()){
            message="Нет допустимого результата для "+tag;return;
        }
        replace(tag);
    }
    private void showMembers(String tag){
        matching=tag;tags=false;reset();
    }
    private List<ItemStack> toolsFor(Entry entry){
        if(group==6)return com.hbm.inventory.recipes.StampTypes.stampsOf(entry.id).stream().map(Item::getDefaultInstance).toList();
        return List.of(stack(entry.icon));
    }
    private void tagChoices(){
        if(fluidPicker()){
            BuiltInRegistries.FLUID.getTagNames().map(t->"#"+t.location()).sorted().forEach(tag->{
                var values=RecipeTags.fluids(tag);
                if(values.isEmpty()||!matching.isEmpty()&&!values.contains(matching))return;
                entries.add(new Entry(tag,tag,values.getFirst(),()->applyTag(tag)));
            });
        }else if(planPicker==null&&material(group)){
            var map=new TreeMap<String,String>();
            com.hbm.inventory.material.Mats.tagToMaterial.forEach((tag,ms)->{
                var m=ms.material;
                if(machine.equals(CAST)&&m.smeltable!=com.hbm.inventory.material.NTMMaterial.SmeltingBehavior.SMELTABLE)return;
                if(matching.isEmpty()||matching.equals("~"+m.tagPath))map.put("#"+tag.location(),m.tagPath);
            });
            map.forEach((tag,id)->entries.add(new Entry(tag,tag,"~"+id,()->replace(id))));
        }else{
            var choices=new TreeMap<String,String>();
            if(planPicker==null&&group>=6){
                specialChoices();
                for(var entry:entries){
                    if(!matching.isEmpty()&&!matching.equals(entry.icon))continue;
                    for(var tool:toolsFor(entry))tool.getTags().forEach(t->choices.putIfAbsent("#"+t.location(),entry.icon));
                }
                entries.clear();
            }else if(!matching.isEmpty()){
                stack(matching).getTags().forEach(t->choices.put("#"+t.location(),matching));
            }else BuiltInRegistries.ITEM.getTagNames().forEach(t->BuiltInRegistries.ITEM.getTag(t)
                .filter(set->set.size()>0).ifPresent(set->choices.put("#"+t.location(),BuiltInRegistries.ITEM.getKey(set.get(0).value()).toString())));
            choices.forEach((tag,item)->entries.add(new Entry(tag,tag,item,()->{
                if(canApplyTag())applyTag(tag);
                else showMembers(tag);
            })));
        }
        if(entries.isEmpty())message=minecraft.level==null?"Теги загрузятся при входе в мир":"Подходящих тегов нет";
    }
    private void picker(){
        if(tags)tagChoices();
        else if(planPicker==null&&group>=4){
            specialChoices();
            if(matching.startsWith("#")){
                var tag=TagKey.create(Registries.ITEM,ResourceLocation.parse(matching.substring(1)));
                entries.removeIf(entry->toolsFor(entry).stream().noneMatch(s->s.is(tag)));
            }
        }else if(fluidPicker()){
            if(matching.startsWith("#"))RecipeTags.fluids(matching).forEach(this::addChoice);
            else {
                var custom=new LinkedHashSet<String>();
                for(var e:CustomFluids.phases)if(BuiltInRegistries.FLUID.containsKey(ResourceLocation.parse(e.key()))&&custom.add(e.key()))addChoice(e.key());
                for(var f:BuiltInRegistries.FLUID)if(f!=Fluids.EMPTY&&f.defaultFluidState().isSource()){
                    String key=BuiltInRegistries.FLUID.getKey(f).toString();
                    if(!custom.contains(key))addChoice(key);
                }
            }
        }else if(matching.startsWith("#")){
            for(var holder:BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM,ResourceLocation.parse(matching.substring(1)))))
                addChoice(BuiltInRegistries.ITEM.getKey(holder.value()).toString());
        }else{
            if(planPicker==null&&!single(machine)&&!machine.equals(DIST)&&!machine.equals(ANN)&&!machine.equals(CAST))customChoices();
            for(var item:BuiltInRegistries.ITEM)if(item!=Items.AIR&&!BuiltInRegistries.ITEM.getKey(item).toString().equals(Casting.PART))addChoice(BuiltInRegistries.ITEM.getKey(item).toString());
        }
        if(!tags&&matching.startsWith("#")&&canApplyTag()){
            String selection=matching;
            button("Применить тег",183,210,125,()->applyTag(selection));
        }
        button(tags?(fluidPicker()?"Жидкости":planPicker==null&&group>=4?"Все":"Предметы"):"# Теги",224,18,84,()->{matching="";tags=!tags;reset();});
    }
    private void addChoice(String key){entries.add(new Entry(key,name(key),key,()->{if(planPicker!=null)endPlanPick(key);else replace(key);}));}
    private void updateList(){
        visible.clear();String query=filter.strip().toLowerCase(Locale.ROOT);
        String q=picking&&fluidPicker()&&!tags&&query.startsWith("<fluid:")&&query.endsWith(">")?
            query.substring(7,query.length()-1):query;
        for(var e:entries)if(q.isEmpty()||e.label.toLowerCase(Locale.ROOT).contains(q)||e.id.toLowerCase(Locale.ROOT).contains(q))visible.add(e);
        if(!q.isEmpty())visible.sort(Comparator.comparing(e->!e.id.split(" ",2)[0].equalsIgnoreCase(q)));
    }
    private void slot(int g,int i,int a,int b){slots.add(new Slot(g,i,x+a,y+b));}
    private boolean layout(String key){
        int[][] points=switch(key){
            case "shredder" -> new int[][]{{43,17},{115,17},{},{}};
            case "press" -> new int[][]{{79,52},{139,34},{},{}};
            case "mixer" -> new int[][]{{51,71},{},{51,17,51,40},{125,36}};
            case "centrifuge" -> new int[][]{{43,56},{69,56,89,56,109,56,129,56},{},{}};
            case "blast_furnace" -> new int[][]{{79,26,79,44},{133,71,133,89},{},{}};
            case "crystallizer_alt" -> new int[][]{{61,44},{112,44},{34,34},{}};
            case "pyrooven" -> new int[][]{{34,44},{88,44},{7,35},{115,35}};
            case "rockmill" -> new int[][]{{7,26,25,26,43,26},{79,26,97,26,115,26},{25,62},{97,62}};
            case "solidifier" -> new int[][]{{},{70,44},{34,50},{}};
            case "liquefactor" -> new int[][]{{34,53},{},{},{70,48}};
            case "soldering_station" -> new int[][]{{16,17,34,17,52,17},{106,26},{42,62},{}};
            case "arc_welder" -> new int[][]{{16,35,34,35,52,35},{106,35},{42,62},{}};
            case "breeder" -> new int[][]{{34,34},{124,34},{},{}};
            case "coker" -> new int[][]{{},{96,26},{34,34},{124,34}};
            case "compressor" -> new int[][]{{},{},{16,34},{106,34}};
            case "supercomputer" -> new int[][]{{7,26,25,26,43,26},{79,26,97,26,115,26},{25,62},{97,62}};
            case "refinery" -> new int[][]{{},{37,89},{11,42},{63,42,81,42,99,42,117,42}};
            case "precass" -> new int[][]{{7,26,25,26,43,26,7,44,25,44,43,44,7,62,25,62,43,62},{79,26,97,26,115,26,79,44,97,44,115,44,79,62,97,62,115,62},{25,98},{97,98}};
            default -> null;
        };
        if(points==null)return false;
        for(int g=0;g<4;g++)if(points[g].length<2*book.limits.get(machine)[g])return false;
        for(int g=0;g<4;g++)for(int i=0;i<points[g].length;i+=2)slot(g,i/2,points[g][i],19+points[g][i+1]);
        return true;
    }
    private EditBox cascade,rewardTitle;
    private int preceding;
    private static final List<String> conditions=List.of("none","full_moon","new_moon","sun","good_karma","bad_karma");
    private static final List<String> conditionNames=List.of("Без условий","Полнолуние","Новолуние","Солнце","Карма ≥ 10","Карма ≤ −10");
    private void settings(){
        cascade=null;rewardTitle=null;
        var d=row.data();
        if(machine.equals(PED)){
            int c=Math.max(0,conditions.indexOf(d.has("extra")?d.get("extra").getAsString():"none"));
            button(conditionNames.get(c),4,125,98,()->{
                if(!commit())return;
                d.addProperty("extra",conditions.get((c+1)%conditions.size()));reset();
            });
            button(wide(row)?"5 × 5":"3 × 3",105,125,65,()->{
                try{if(!commit())return;MetalSlots.resize(row);index=0;group=0;reset();}catch(Exception e){error(e);}
            });
            if(!wide(row)){
                int set=d.has("recipe_set")?d.get("recipe_set").getAsInt():0;
                button("Табличка • "+(set+1),4,147,166,()->{if(commit()){d.addProperty("recipe_set",set==0?1:0);reset();}});
            }
        }
        if(machine.equals(GAS)){
            preceding=StageRecipes.before(book,row);
            cascade=field(114,98,55,""+(preceding+StageRecipes.steps(row)));
            boolean upgrade=d.has("requires_upgrade")&&d.get("requires_upgrade").getAsBoolean();
            button("Улучшение скорости • "+(upgrade?"да":"нет"),4,122,166,()->{
                if(commit()){d.addProperty("requires_upgrade",!upgrade);reset();}
            });
        }
        if(machine.equals(ANN)&&StageRecipes.mode528()&&group==1){
            var payout=part(row,1,index);
            var old=StageRecipes.pool(payout);
            rewardTitle=field(4,96,164,label(payout));rewardTitle.setMaxLength(64);
            rewardTitle.setHint(Component.literal("Название чертежа"));
            button("Задать чертёж",182,89,124,()->{
                if(!commit())return;
                String title=rewardTitle.getValue().strip();
                if(title.isEmpty()){message="Введите название чертежа";return;}
                var pool=old.startsWith("528.ntmc_")?old:"528.ntmc_"+UUID.randomUUID().toString().replace("-","");
                MetalSlots.set(row,1,index,StageRecipes.blueprint(pool,title));reset();
            });
        }
        if(MachineTypes.blueprints(machine)&&StageRecipes.mode528()){
            button("Чертежи 528",211,170,95,()->{if(commit())minecraft.setScreen(new PoolPicker());});
        }
    }
    private final class PoolPicker extends Screen {
        private final List<Map.Entry<String,JsonObject>> plans=new ArrayList<>(StageRecipes.plans(book).entrySet());
        private int first;
        PoolPicker(){super(Component.literal("Чертежи утилизатора • 528"));plans.sort(Comparator.comparing(p->!p.getKey().startsWith("528.ntmc_")));}
        private void action(String s,int x,int y,int w,Runnable fn){
            addRenderableWidget(Button.builder(Component.literal(s),b->fn.run()).bounds(x,y,w,18).build());
        }
        protected void init(){
            int l=width/2-145,t=height/2-104;
            for(int i=0;i<7&&first+i<plans.size();i++){
                var entry=plans.get(first+i);var name=label(entry.getValue());
                action(font.plainSubstrByWidth(name.isBlank()?entry.getKey():name,268),l+6,t+25+i*20,278,()->{
                    var ids=new JsonArray();ids.add(entry.getKey());row.data().add("blueprint_pools_528",ids);onClose();
                });
            }
            action("Назад",l+5,t+182,58,this::onClose);
            action("<",l+70,t+182,24,()->{if(first>0){first-=7;rebuildWidgets();}});
            action(">",l+99,t+182,24,()->{if(first+7<plans.size()){first+=7;rebuildWidgets();}});
            action("Снять привязку 528",l+128,t+182,155,()->{row.data().remove("blueprint_pools_528");onClose();});
        }
        public void onClose(){minecraft.setScreen(RecipeEditor.this);}
        public void render(GuiGraphics g,int a,int b,float dt){
            super.render(g,a,b,dt);g.drawCenteredString(font,title,width/2,height/2-97,0xffdf96);
            g.drawCenteredString(font,"Выберите чертёж для слота машины",width/2,height/2+64,0xffffff);
        }
    }
    private void editor(){
        if(machine.equals(PA)&&!row.data().has("momentum"))row.data().addProperty("momentum",0);
        if(StageRecipes.mode528()&&row.data().has("blueprint_pools_528"))planLabels=StageRecipes.plans(book);
        var key=switch(ResourceLocation.parse(machine).getPath()){
            case "assembly_machine"->"assembler";case "chemical_plant"->"chemplant";
            case "precision_assembler"->"precass";case "gas_centrifuge"->"centrifuge_gas";
            case "combination_oven"->"furnace_combination";case "crystallizer"->"crystallizer_alt";
            case "rock_mill"->"rockmill";case "solidification"->"solidifier";case "liquefaction"->"liquefactor";
            case "pyro_oven"->"pyrooven";case "vacuum_refinery"->"vacuum_distill";case "soldering"->"soldering_station";
            default->ResourceLocation.parse(machine).getPath();
        };
        var texture=ResourceLocation.parse("hbm:textures/gui/processing/gui_"+key+".png");
        if(minecraft.getResourceManager().getResource(texture).isPresent())panel=texture;
        if(machine.equals(PRESS))slot(6,0,79,35);
        boolean special=specialLayout();
        if(!special&&key.equals("assembler")){
            for(int i=0;i<12;i++)slot(0,i,8+i%3*18,36+i/3*18);
            slot(1,0,98,63);slot(2,0,26,116);slot(3,0,98,116);
        }else if(key.equals("chemplant")){
            for(int g=0;g<4;g++)for(int i=0;i<(g==3?2:3);i++)slot(g,i,8+72*(g%2)+i*18,g<2?117:45);
        }else if(!special&&!layout(key)){
            int a=0;
            for(int g=0;g<4;g++){
                int n=book.limits.get(machine)[g];if(n==0)continue;
                labels.add(g+" "+a);
                for(int i=0;i<n;i++)slot(g,i,2+i%9*19,32+a+19*(i/9));
                a+=13+19*((n+8)/9);
            }
        }
        if(slots.stream().noneMatch(s->s.group==group&&s.index==index)){group=slots.getFirst().group;index=0;}
        JsonElement selected=part(row,group,index);
        amount=field(245,42,60,""+count(selected,group));
        if(group>=6||group==0&&(single(machine)||machine.equals(DIST)||machine.equals(ANN))||machine.equals(CAST)&&group==4){
            amount.active=false;
            if(group==4&&mold(row)!=null)amount.setValue(""+mold(row).mold.getCost());
        }
        partName=null;
        if(machine.equals(CAST)){
            partName=field(4,143,167,label(part(row,1,0)));partName.setHint(Component.literal("Название своей детали"));
            button("Своя деталь",182,95,124,this::createPart);
        }
        kyu=parameter("ignition_temp",129);
        extraKey=machine.equals(PA)?"momentum":machine.equals(CRUCIBLE)?"frequency":machine.equals(ANN)?"milestone":row.data().has("output_temp")?"output_temp":null;
        extra=null;
        if(machine.equals(ANN)){
            if(group==1&&selected!=null)extra=field(4,140,162,row.data().getAsJsonArray("milestones").get(index).getAsJsonObject().get("amount").getAsString());
        }else if(extraKey!=null)extra=field(85,140,85,row.data().get(extraKey).getAsString());
        settings();
        button("Выбрать",182,63,76,()->{if(commit())beginPick();});
        button("−",262,63,44,()->{if(selected!=null&&commit()){MetalSlots.set(row,group,index,null);reset();}});
        ticks=parameter(machine.equals(SMELT)?"cookingtime":"duration",87);power=parameter("power",108);
        chance=null;
        if(group==1&&selected!=null&&!selected.isJsonArray()&&MachineTypes.chance(machine))
            chance=field(245,kyu==null?129:172,60,percent(selected));
        button("Копия",182,150,55,()->{if(commit())edit(row,true);});
        if(MachineTypes.blueprints(machine))button(row.plan()==null?"Чертёж":"+ Чертёж",239,150,67,()->{if(commit())minecraft.setScreen(new PlanEditor());});
        if(book.edits.containsKey(row.key()))button("Сброс",123,210,58,()->save(true));
        if(minecraft.level!=null)button("JSON",63,210,58,()->{if(commit())minecraft.setScreen(new RawEditor());});
        button("Сохранить .zs",184,210,122,()->save(false));
    }
    private EditBox parameter(String key,int y){
        return row.data().has(key)?field(245,y,60,row.data().get(key).getAsString()):null;
    }
    private static int positive(EditBox box){
        int n=Integer.parseInt(box.getValue());if(n<1)throw new IllegalArgumentException("Нужно положительное число");return n;
    }
    private static String percent(JsonElement e){
        if(e!=null&&e.isJsonObject()&&e.getAsJsonObject().has("chance"))
            return e.getAsJsonObject().get("chance").getAsBigDecimal().movePointRight(2).stripTrailingZeros().toPlainString();
        return "100";
    }
    private boolean commit(){
        try{
            if(cascade!=null){
                int n=positive(cascade)-preceding;
                if(n<1||n>256)throw new IllegalArgumentException("Центрифуг от "+(preceding+1)+" до "+(preceding+256));
                row.data().addProperty("ntmc_steps",n);
            }
            if(kyu!=null){
                long n=Long.parseLong(kyu.getValue());
                if(n<0)throw new IllegalArgumentException("KyU не может быть отрицательным");
                row.data().addProperty("ignition_temp",n);
            }
            if(extra!=null){
                var n=new java.math.BigInteger(extra.getValue());
                if(machine.equals(PA)){if(n.signum()<0||n.bitLength()>31)throw new IllegalArgumentException("Импульс от 0 до 2147483647");}
                else if(n.signum()<=0)throw new IllegalArgumentException("Нужно положительное число");
                if(machine.equals(ANN))row.data().getAsJsonArray("milestones").get(index).getAsJsonObject().addProperty("amount",n.toString());
                else row.data().addProperty(extraKey,n.longValueExact());
            }
            if(ticks!=null)row.data().addProperty(machine.equals(SMELT)?"cookingtime":"duration",positive(ticks));
            if(power!=null){
                long value=Long.parseLong(power.getValue());
                if(value<0)throw new IllegalArgumentException("Расход не может быть отрицательным");
                row.data().addProperty("power",value);
            }
            var e=part(row,group,index);
            int quantity=positive(amount);
            java.math.BigDecimal rate=null;
            if(chance!=null){
                try{
                    rate=new java.math.BigDecimal(chance.getValue().replace(',','.')).movePointLeft(2).setScale(3);
                    if(rate.signum()<=0||rate.compareTo(java.math.BigDecimal.ONE)>0)throw new ArithmeticException();
                }catch(RuntimeException ex){throw new IllegalArgumentException("Шанс от 0,1 до 100% с шагом 0,1");}
            }
            if(amount.active&&e!=null&&(quantity!=count(e,group)||rate!=null)){
                if(e.isJsonArray())throw new IllegalArgumentException("Веса группы меняются через JSON");
                var obj=e.isJsonObject()?e.getAsJsonObject():new JsonObject();
                if(e.isJsonPrimitive())obj.addProperty(group==0?"ingredient":"id",id(e));
                obj.addProperty(group<2?"count":"amount",quantity);
                if(rate!=null){
                    if(rate.compareTo(java.math.BigDecimal.ONE)==0)obj.remove("chance");
                    else obj.addProperty("chance",rate.stripTrailingZeros());
                }
                MetalSlots.set(row,group,index,obj);
            }
            return true;
        }catch(Exception ex){error(ex);return false;}
    }
    private void replace(String key){
        if(group==6||group==7)MetalSlots.set(row,group,index,new JsonPrimitive(key));
        else{
            var obj=new JsonObject();
            obj.addProperty(material(group)?"material":liquid(group)?"type":group==0?"ingredient":"id",key);
            obj.addProperty(group<2?"count":"amount",pendingCount);
            var old=part(row,group,index);
            if(group==1&&old!=null&&old.isJsonObject()&&old.getAsJsonObject().has("chance"))obj.add("chance",old.getAsJsonObject().get("chance"));
            MetalSlots.set(row,group,index,obj);
            while(index>0&&part(row,group,index)==null)index--;
        }
        picking=false;tags=false;matching="";reset();
    }
    private final class PlanEditor extends Screen implements RecipePreview {
        private String material,issue="";
        private int mode;
        private String folder="alt";
        private EditBox label;
        PlanEditor(){
            super(Component.literal("Чертёж NTM"));
            if(row.plan()!=null&&row.plan().folder()!=null){
                mode=row.plan().craft()?2:1;folder=row.plan().folder();
            }
            material=row.plan()!=null?row.plan().ingredient():List.of("minecraft:iron_ingot","minecraft:copper_ingot",
                "minecraft:gold_ingot","minecraft:redstone","minecraft:lapis_lazuli","minecraft:emerald","minecraft:diamond")
                .stream().filter(id->book.edits.values().stream().noneMatch(r->r.plan()!=null&&r.plan().craft()&&r.plan().ingredient().equals(id)))
                .findFirst().orElse("minecraft:iron_ingot");
        }
        private void action(String title,int x,int y,int w,Runnable task){
            addRenderableWidget(Button.builder(Component.literal(title),b->task.run()).bounds(x,y,w,19).build());
        }
        @Override protected void init(){
            int l=width/2-140,t=height/2-105;
            var result=id(part(row,1,0));
            var value=label!=null?label.getValue():row.plan()!=null?row.plan().title():"Чертёж • "+(result.isEmpty()?machineName(machine):name(result));
            label=addRenderableWidget(new EditBox(font,l+8,t+37,264,18,Component.literal("Название")));
            label.setMaxLength(64);label.setValue(value);
            action(switch(mode){case 1->"Буклет";case 2->"Оба способа";default->"Верстак";},l+8,t+62,105,()->{
                mode=(mode+1)%3;issue="";rebuildWidgets();
            });
            if(mode!=0)action(switch(folder){case "discover"->"Исследования";case "secret"->"Секретный";default->"Обычный";},l+118,t+62,154,()->{
                folder=switch(folder){case "alt"->"discover";case "discover"->"secret";default->"alt";};rebuildWidgets();
            });
            if(mode!=1)action("Выбрать материал",l+8,t+111,139,()->{
                planPicker=this;filter="";page=0;picking=true;tags=false;matching="";message="";
                minecraft.setScreen(RecipeEditor.this);
            });
            action("Назад",l+8,t+181,65,this::onClose);
            if(row.plan()!=null)action("Убрать",l+77,t+181,70,()->setPlan(null));
            action(row.plan()==null?"Создать":"Применить",l+151,t+181,121,()->{
                var title=label.getValue().strip();
                if(title.isEmpty()){issue="Введите название";return;}
                if(mode!=1&&book.edits.values().stream().anyMatch(r->!r.key().equals(row.key())&&r.plan()!=null&&r.plan().craft()&&r.plan().ingredient().equals(material))){
                    issue="Этот материал уже занят другим чертежом";return;
                }
                setPlan(new Blueprint(title,material,mode==0?null:folder,mode==2?Boolean.TRUE:null));
            });
        }
        private void setPlan(Blueprint plan){
            row=new Row(row.key(),row.original(),row.data(),plan);
            onClose();
        }
        @Override public void onClose(){minecraft.setScreen(RecipeEditor.this);}
        @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){
            super.renderBackground(g,mx,my,delta);
            g.fill(width/2-140,height/2-105,width/2+140,height/2+105,0xf1151b20);
            g.fill(width/2-140,height/2-105,width/2+140,height/2-103,0xffefa64d);
        }
        @Override public void render(GuiGraphics g,int mx,int my,float delta){
            super.render(g,mx,my,delta);
            int l=width/2-140,t=height/2-105;
            g.drawCenteredString(font,title,width/2,t+8,0xffdf96);
            g.drawString(font,"Название",l+8,t+24,0xe0e8ed);
            if(mode!=1){
                g.renderItem(Items.PAPER.getDefaultInstance(),l+10,t+89);
                g.drawString(font,"+",l+31,t+93,0xffffff);
                g.renderItem(stack(material),l+43,t+89);
                g.drawString(font,"→",l+65,t+93,0xffdf96);
                g.renderItem(com.hbm.items.machine.ItemBlueprints.make(row.key()),l+80,t+89);
                g.drawString(font,font.plainSubstrByWidth(name(material),164),l+105,t+93,0xc2dee4);
            }
            if(mode!=0){
                String folderId="hbm:blueprint_folder"+(folder.equals("alt")?"":"_"+folder);
                g.renderItem(stack(folderId),l+153,t+112);
                g.drawString(font,"Случайный",l+174,t+116,0xffdf96);
                g.drawString(font,folderId,l+8,t+137,0xc2dee4);
                if(mode==1)g.drawString(font,"ПКМ по буклету выдаёт один чертёж.",l+8,t+93,0xffdf96);
            }else g.drawString(font,"Бумага + материал на верстаке",l+8,t+137,0xc2dee4);
            g.drawString(font,mode!=0&&folder.equals("secret")?"Секретные чертежи нельзя копировать":"После сохранения выполните /reload",l+8,t+150,0xc2dee4);
            g.drawString(font,issue,l+8,t+165,0xff9999);
        }
    }

    private final class RawEditor extends Screen {
        private MultiLineEditBox box;
        private String issue="";
        RawEditor(){super(Component.literal("Параметры рецепта"));}
        @Override protected void init(){
            int left=width/2-149;
            var value=box==null?new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(row.data()):box.getValue();
            box=addRenderableWidget(new MultiLineEditBox(font,left,26,298,height-76,Component.empty(),title));
            box.setCharacterLimit(32768);
            box.setValue(value);
            addRenderableWidget(Button.builder(Component.literal("Назад"),b->onClose()).bounds(left,height-25,92,20).build());
            addRenderableWidget(Button.builder(Component.literal("Применить"),b->apply()).bounds(left+186,height-25,112,20).build());
            setInitialFocus(box);
        }
        private void apply(){
            try{
                var data=JsonParser.parseString(box.getValue()).getAsJsonObject();
                if(!machine.equals(data.get("type").getAsString()))throw new IllegalArgumentException("Тип машины менять нельзя");
                for(int g=0;g<4;g++)if(data.has(KEYS[g])){
                    var array=data.getAsJsonArray(KEYS[g]);
                    if(array.size()>book.limits.get(machine)[g])throw new IllegalArgumentException("Слишком много слотов");
                    for(var e:array){
                        var key=id(e);
                        if(!key.isEmpty())ResourceLocation.parse(key.startsWith("#")?key.substring(1):key);
                        if(count(e,g)<=0)throw new IllegalArgumentException("Нужно положительное число");
                    }
                }
                RecipeTags.snapshot(data);
                var ops=minecraft.level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
                for(var variant:StageRecipes.compile(new Row(row.key(),row.original(),data,row.plan())))Recipe.CODEC.parse(ops,variant).getOrThrow();
                row=new Row(row.key(),row.original(),data,row.plan());index=0;onClose();
            }catch(Exception ex){issue=Objects.toString(ex.getMessage(),"Проверьте формат JSON");}
        }
        @Override public void onClose(){minecraft.setScreen(RecipeEditor.this);}
        @Override public void render(GuiGraphics g,int mx,int my,float delta){
            super.render(g,mx,my,delta);
            g.drawCenteredString(font,title,width/2,9,0xffdf96);
            g.drawString(font,font.plainSubstrByWidth(issue,298),width/2-149,height-42,0xff9888);
        }
    }
    private void save(boolean revert){
        try{
            if(!revert){
                if(!commit())return;
                if(machine.equals(CAST) && id(part(row,1,0)).equals(Casting.PART) && partName.getValue().isBlank())
                    throw new IllegalArgumentException("Укажите название детали");
                if(machine.equals(CAST)&&!partName.getValue().isBlank()&&(part(row,1,0)==null||id(part(row,1,0)).equals(Casting.PART))&&mold(row)!=null){
                    var output=newPart(row,partName.getValue().strip());
                    output.addProperty("count",count(part(row,1,0),1));MetalSlots.set(row,1,0,output);
                }
                RecipeTags.snapshot(row.data());
                if(machine.equals(GAS))StageRecipes.validateGas(book,row);
                MetalSlots.validate(row);
                if(machine.equals(CRUCIBLE)){
                    String out=id(part(row,5,0));
                    var icon=new JsonObject();
                    var ingot="hbm:ingot_"+out;
                    if(out.equals("iron")||out.equals("copper")||out.equals("gold"))ingot="minecraft:"+out+"_ingot";
                    if(!row.data().has("icon")||row.original().isEmpty()){
                        icon.addProperty("id",stack(ingot).isEmpty()?"hbm:machine_crucible":ingot);
                        row.data().add("icon",icon);
                    }
                }
                if(minecraft.level!=null){
                    var ops=minecraft.level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
                    for(var variant:StageRecipes.compile(row))Recipe.CODEC.parse(ops,variant).getOrThrow();
                    if(row.plan()!=null&&row.plan().craft())Recipe.CODEC.parse(ops,row.plan().crafting(row.key())).getOrThrow();
                }
            }
            book.write(row,revert);row=null;reset();message="Записано в scripts/ntmconvenience.zs   •   /reload";
        }catch(Exception ex){error(ex);}
    }
    private ItemStack stack(String key){
        return icons.computeIfAbsent(key,k->{
            boolean tag=k.startsWith("#");var loc=ResourceLocation.tryParse(tag?k.substring(1):k);
            if(loc==null)return ItemStack.EMPTY;
            if(tag)for(var h:BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM,loc)))return h.value().getDefaultInstance();
            return BuiltInRegistries.ITEM.get(loc).getDefaultInstance();
        });
    }
    private void icon(GuiGraphics g,String key,int a,int b,boolean fluid){
        if(key.isEmpty())return;
        if(key.startsWith("~")){
            var m=metal(key.substring(1));
            if(m!=null){
                g.fill(a,b,a+16,b+16,0xff403935);
                g.fill(a+1,b+1,a+15,b+15,0xff000000|m.moltenColor);
                g.fill(a+2,b+2,a+14,b+4,0x66ffffff);
                var icon=stack("hbm:ingot_"+m.tagPath);
                if(!icon.isEmpty())g.renderItem(icon,a,b);
            }
            return;
        }
        if(!fluid){
            var item=stack(key);
            if(!item.isEmpty()){g.renderItem(item,a,b);return;}
            g.drawString(font,key.startsWith("#")?"#":"?",a+5,b+4,0xffdf96);return;
        }
        if(key.startsWith("#")){
            var members=RecipeTags.fluids(key);
            if(members.isEmpty()){g.drawString(font,"#",a+5,b+4,0xffdf96);return;}
            icon(g,members.getFirst(),a,b,true);return;
        }
        var texture=liquids.computeIfAbsent(key,k->{
            var loc=ResourceLocation.parse(k);
            var path=loc.withPath("textures/gui/fluids/"+loc.getPath()+".png");
            return minecraft.getResourceManager().getResource(path).isPresent()?path:ResourceLocation.parse("minecraft:textures/block/water_still.png");
        });
        if(texture.getNamespace().equals("minecraft")){
            var liquid=BuiltInRegistries.FLUID.get(ResourceLocation.parse(key));
            var ext=net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions.of(liquid);
            var tex=ext.getStillTexture();
            if(tex!=null){
                var sprite=minecraft.getTextureAtlas(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS).apply(tex);
                int c=ext.getTintColor();g.blit(a,b,0,16,16,sprite,(c>>16&255)/255f,(c>>8&255)/255f,(c&255)/255f,1);return;
            }
        }
        g.blit(texture,a,b,0,0,16,16,16,16);
    }
    private boolean hit(int mx,int my,int a,int b,int w,int h){return mx>=a&&mx<a+w&&my>=b&&my<b+h;}
    private int cell(int mx,int my){
        if(!hit(mx,my,x,y+40,picking?300:308,picking?160:161))return -1;
        return size*page+(my-y-40)/(picking?20:23)*(picking?15:2)+(mx-x)/(picking?20:154);
    }
    @Override public boolean mouseClicked(double mx,double my,int btn){
        var previous=search;
        if(super.mouseClicked(mx,my,btn)){
            if(search!=previous&&search!=null&&(row==null||picking))setFocused(search);
            return true;
        }
        if(row==null||picking){
            int i=cell((int)mx,(int)my);
            if(i>=0&&i<visible.size()){
                var entry=visible.get(i);
                if(btn==1&&picking&&!tags)listTags(entry.icon);
                else if(btn==1&&picking&&tags&&canApplyTag())showMembers(entry.id);
                else if(btn==0)entry.select.run();
                return true;
            }
        }else for(var s:slots)if(hit((int)mx,(int)my,s.x,s.y,18,18)&&commit()){
            boolean open=group==s.group&&index==s.index;
            group=s.group;index=s.index;picking=open||group>=6||part(row,group,index)==null&&!(machine.equals(ANN)&&group==1&&StageRecipes.mode528());
            if(picking){pendingCount=count(part(row,group,index),group);tags=false;matching="";}
            reset();return true;
        }
        return false;
    }
    @Override public boolean mouseScrolled(double mx,double my,double dx,double dy){
        if(size==0||row!=null&&!picking)return false;
        page=Math.clamp(page-(int)Math.signum(dy),0,Math.max(0,(visible.size()-1)/size));return true;
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){
        super.renderBackground(g,mx,my,delta);
        g.fill(x-5,y-4,x+313,y+233,0xf1151b20);
        g.fill(x-5,y-4,x+313,y-2,0xffefa64d);
        if(!labels.isEmpty())g.fill(x,y+19,x+176,y+169,0xce12171a);
    }
    private void text(GuiGraphics g,String text,int a,int b,int w,int color){g.drawString(font,font.plainSubstrByWidth(text,w),x+a,y+b,color);}
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        super.render(g,mx,my,delta);
        String hover="";
        g.drawCenteredString(font,machine.isEmpty()?title.getString():machineName(machine)+(picking?(tags?(fluidPicker()?" • Теги жидкостей":" • Теги"):group>=4&&planPicker==null?" • "+TITLES[group]:fluidPicker()?" • Жидкости":" • Предметы"):""),width/2,y+3,0xffdf96);
        if(book!=null&&(row==null||picking)){
            for(int i=0;i<size&&i+page*size<visible.size();i++){
                int j=i+page*size;var e=visible.get(j);
                int a=x+(picking?i%15*20:i%2*154),b=y+40+(picking?i/15*20:i/2*23);
                boolean over=cell(mx,my)==j;
                g.fill(a,b,a+(picking?19:152),b+(picking?19:21),over?0xff84663d:0xeb232930);
                icon(g,e.icon,a+2,b+2,picking?fluidPicker():ResourceLocation.tryParse(e.icon)!=null&&stack(e.icon).isEmpty()&&!e.icon.startsWith("#")&&BuiltInRegistries.FLUID.containsKey(ResourceLocation.parse(e.icon)));
                if(picking&&tags)g.drawString(font,"#",a+1,b+1,0xffdf96);
                if(!picking)text(g,e.label,a-x+22,b-y+6,128,0xffffff);
                if(over)hover=tags?e.id+"\n"+(canApplyTag()?(tagOutput()?"ЛКМ • выход "+RecipeTags.result(e.id,fluidPicker())+"\nПКМ • состав":"ЛКМ • весь тег   ПКМ • состав"):material(group)?"Выбрать металл":"Открыть состав тега"):e.label+"\n"+e.id.split(" ",2)[0];
            }
            text(g,(page+1)+" / "+Math.max(1,(visible.size()+size-1)/size),94,215,60,0xffffff);
            if(picking&&(tags||!matching.startsWith("#")||!canApplyTag()))
                text(g,tags?"ЛКМ • применить":matching.startsWith("#")?matching:"ПКМ • теги",184,215,124,0xa9d2df);
            if(picking&&visible.isEmpty()&&message.isEmpty())text(g,"Ничего не найдено",4,51,280,0xffdf96);
        }else if(row!=null){
            if(panel!=null){
                int h=switch(machine){
                    case "hbm:ammo_press"->100;
                    case "hbm:press"->79;
                    case "hbm:centrifuge"->82;
                    case "hbm:mixer","hbm:crystallizer","hbm:pyro_oven","hbm:liquefaction","hbm:solidification",
                        "hbm:soldering","hbm:arc_welder","hbm:coker","hbm:compressor"->96;
                    case "hbm:blast_furnace"->116;
                    case "hbm:rock_mill","hbm:supercomputer"->113;
                    case "hbm:breeder"->73;
                    default->150;
                };
                g.blit(panel,x,y+19,0,0,176,h,256,256);
            }
            if(!labels.isEmpty()){

                for(String l:labels){var v=l.split(" ");text(g,TITLES[Integer.parseInt(v[0])],3,22+Integer.parseInt(v[1]),165,0xffdf96);}
            }
            if(machine.equals("hbm:press")){
                icon(g,"minecraft:coal",x+26,y+72,false);
                if(hit(mx,my,x+25,y+71,18,18))hover="Топливо";
                if(row.data().has("stamp")){
                    var stamp=row.data().get("stamp").getAsString();
                    var stamps=com.hbm.inventory.recipes.StampTypes.stampsOf(stamp);
                    if(!stamps.isEmpty())g.renderItem(stamps.getFirst().getDefaultInstance(),x+80,y+36);
                    if(hit(mx,my,x+79,y+35,18,18))hover="Штамп • "+stamp;
                }
            }
            if(row.plan()!=null){
                int yy=switch(machine){case "hbm:assembly_machine","hbm:chemical_plant","hbm:precision_assembler"->126;
                    case "hbm:rock_mill"->90;case "hbm:supercomputer"->80;default->0;};
                if(yy>0){
                    g.renderItem(com.hbm.items.machine.ItemBlueprints.make(row.plan().pool(row.key())),x+35,y+19+yy);
                    if(hit(mx,my,x+34,y+18+yy,18,18))hover=row.plan().title();
                }
            }
            if(machine.equals("hbm:blast_furnace")){
                icon(g,"minecraft:coal",x+80,y+100,false);
                if(hit(mx,my,x+79,y+99,18,18))hover="Топливо • уголь или кокс\nЗадаётся в самой печи";
            }
            for(var s:slots){
                var e=part(row,s.group,s.index);var key=slotKey(s.group,e);
                boolean over=hit(mx,my,s.x,s.y,18,18);
                g.fill(s.x,s.y,s.x+18,s.y+18,over?0xffffffff:group==s.group&&index==s.index?0xffffbc4d:s.group>=2?0xff639eca:0xff8d9497);
                g.fill(s.x+1,s.y+1,s.x+17,s.y+17,0xff282b2e);
                String preview=key.startsWith("#")&&(s.group==1||s.group==3)?RecipeTags.result(key,s.group==3):key;
                icon(g,preview,s.x+1,s.y+1,liquid(s.group));
                if(key.startsWith("#"))g.drawString(font,"#",s.x+1,s.y+1,0xffce57);
                if(s.group==1&&!percent(e).equals("100"))g.drawString(font,"%",s.x+1,s.y+1,0x76f4c5);
                if(e==null)g.drawCenteredString(font,s.group%2==0?"+":"→",s.x+9,s.y+5,s.group<2?0xa3acb3:0x71beed);
                if(e!=null&&s.group<2&&count(e,s.group)>1)g.renderItemDecorations(font,stack(key),s.x+1,s.y+1,""+count(e,s.group));
                if(e!=null&&material(s.group)&&!machine.equals(CAST)){
                    g.pose().pushPose();g.pose().translate(s.x+17,s.y+17,210);g.pose().scale(.65f,.65f,1);
                    String num=String.valueOf(count(e,s.group));g.drawString(font,num,-font.width(num),-8,0xffffff);g.pose().popPose();
                }
                if(over)hover=e==null?TITLES[s.group]:name(key)+" × "+(machine.equals(CAST)&&s.group==4&&mold(row)!=null?mold(row).mold.getCost():count(e,s.group))+(liquid(s.group)?" мБ":material(s.group)?" ед.":"")+"\n"+(key.startsWith("!bp")?StageRecipes.pool(e):key.startsWith("!")?Casting.PART:key)+(s.group==1&&e!=null&&!percent(e).equals("100")?"\nШанс "+percent(e)+"%":"");
            }
            var selected=slotKey(group,part(row,group,index));
            if(kyu!=null)text(g,"Вход KyU",183,133,60,0xffca78);
            if(extra!=null){
                if(machine.equals(ANN))text(g,"Порог награды",4,127,166,0xffca78);
                else text(g,machine.equals(PA)?"Импульс":machine.equals(CRUCIBLE)?"Интервал, т":"Выход",3,144,80,0xffca78);
            }
            if(machine.equals(CAST)){
                text(g,"Своя деталь",4,130,166,0xffca78);
                if(mold(row)!=null)text(g,"Расход "+mold(row).mold.getCost()+" ед.",27,73,143,0xffca78);
            }
            if(grid(machine)&&!machine.equals(PED))text(g,"Рецепт 3 × 3",5,145,170,0xffca78);
            if(machine.equals(PED))text(g,"Выход",128,49,47,0xffca78);
            if(cascade!=null){
                text(g,"Центрифуг",4,102,105,0xffca78);
                text(g,"Ступень • "+row.data().get("stage").getAsString(),4,148,170,0xb9d1dd);
            }
            if(machine.equals(SMELT))text(g,"Общий рецепт обычных печей",3,141,170,0xffca78);
            text(g,selected.isEmpty()?"Свободный слот":name(selected),182,23,124,0xffdf96);
            text(g,material(group)?"Ед.":liquid(group)?"мБ":"Кол-во",183,46,60,0xffffff);
            if(chance!=null)text(g,"Шанс %",183,kyu==null?133:176,60,0x76f4c5);
            if(ticks!=null)text(g,"Тики",183,91,60,0xffffff);
            if(power!=null)text(g,"HE/т",183,112,60,0xffffff);
            text(g,row.original().isEmpty()?"Новый рецепт":row.original(),2,174,kyu!=null&&chance!=null?176:201,0xb9d1dd);
            String linked="";
            if(StageRecipes.mode528()&&row.data().has("blueprint_pools_528")&&!row.data().getAsJsonArray("blueprint_pools_528").isEmpty()){
                String p=row.data().getAsJsonArray("blueprint_pools_528").get(0).getAsString();
                String t=label(planLabels.get(p));linked="528 • "+(t.isBlank()?p:t);
            }
            text(g,!linked.isEmpty()?linked:tagOutput()&&selected.startsWith("#")?"Выход • "+RecipeTags.result(selected,fluidPicker()):row.plan()!=null?"Чертёж • "+row.plan().title():material(group)?"72 ед. = 1 слиток = 144 мБ":group>=6?TITLES[group]:group==0?"Вход • ПКМ по предмету в списке покажет теги":group==1?"Выход • выберите результат":"Количество жидкости в мБ",2,185,kyu!=null&&chance!=null?176:MachineTypes.blueprints(machine)&&StageRecipes.mode528()?204:306,0xd6d6d6);
        }
        if(!message.isEmpty())text(g,message,1,199,306,0xffdf96);
        if(!hover.isEmpty())g.renderComponentTooltip(font,Arrays.stream(hover.split("\n")).map(s->(Component)Component.literal(s)).toList(),mx,my);
    }
}
