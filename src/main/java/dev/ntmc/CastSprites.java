package dev.ntmc;

import com.hbm.inventory.material.*;
import com.hbm.items.special.AutogenIcons;
import net.minecraft.client.renderer.block.model.*;
import net.minecraft.client.resources.model.*;
import net.minecraft.client.renderer.texture.*;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.geometry.UnbakedGeometryHelper;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.*;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.*;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.*;
import java.io.IOException;
import java.util.List;

@EventBusSubscriber(modid="ntmconvenience",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class CastSprites implements SpriteSource {
    private static final SpriteSourceType TYPE=new SpriteSourceType(MapCodec.unit(CastSprites::new));
    private static final ResourceLocation PART=ResourceLocation.parse(Casting.PART);
    private static final List<String> SOURCES=List.of(
        "part_mechanism_weapon_steel","part_barrel_light_weapon_steel","part_barrel_heavy_weapon_steel",
        "part_grip_weapon_steel","part_receiver_light_weapon_steel","part_receiver_heavy_weapon_steel","part_stock_weapon_steel",
        "block/block_steel","ingot_steel","billet_zirconium","blade_titanium","blades_steel","casing_large_steel",
        "casing_small_steel","minecraft:item/iron_nugget","pipe_steel","plate_steel","plate_cast_steel",
        "shell_steel","stamp_iron_flat","wire_tungsten","wire_dense_tungsten");

    @SubscribeEvent public static void sources(RegisterSpriteSourceTypesEvent event){
        event.register(ResourceLocation.parse("ntmconvenience:casting_masks"),TYPE);
    }
    public SpriteSourceType type(){return TYPE;}
    private static ResourceLocation sprite(String shape,NTMMaterial metal){
        return ResourceLocation.fromNamespaceAndPath("ntmconvenience","item/cast_"+shape+(metal==null?"":"/"+metal.id));
    }

    private static ResourceLocation nativeFile(String shape,NTMMaterial metal){
        String name=switch(shape){
            case "wire" -> AutogenIcons.sprite(MaterialShapes.WIRE,metal);
            case "wire_dense" -> AutogenIcons.sprite(MaterialShapes.DENSEWIRE,metal);
            case "plate_cast" -> AutogenIcons.sprite(MaterialShapes.CASTPLATE,metal);
            case "ingot","plate","nugget","pipe","billet","shell","blade","blades" -> shape+"_"+metal.tagPath;
            case "block" -> "block_"+metal.tagPath;
            case "c9","c50","stamp" -> null;
            default -> "part_"+shape+"_"+metal.tagPath;
        };
        if(name==null)return null;
        return ResourceLocation.tryBuild("hbm","textures/"+(shape.equals("block")?"block/":"item/")+name+".png");
    }

    public void run(ResourceManager resources,Output output){
        for(int i=0;i<SOURCES.size();i++){
            String shape=MetalSlots.MODELS.get(i),name=SOURCES.get(i);
            var source=ResourceLocation.parse(name.contains(":")?name:"hbm:"+(name.contains("/")?"":"item/")+name)
                .withPrefix("textures/").withSuffix(".png");
            try(var stream=resources.open(source);var image=NativeImage.read(stream)){
                Mask mask=new Mask(image);
                var neutral=sprite(shape,null);
                output.add(neutral,loader->mask.create(neutral,null));
                for(var metal:Mats.orderedList){
                    if(metal.smeltable!=NTMMaterial.SmeltingBehavior.SMELTABLE)continue;
                    var id=sprite(shape,metal);
                    var file=nativeFile(shape,metal);
                    var resource=file==null?null:resources.getResource(file).orElse(null);
                    if(resource!=null)output.add(id,resource);
                    else output.add(id,loader->mask.create(id,metal));
                }
            }catch(IOException ex){
                com.mojang.logging.LogUtils.getLogger().warn("Cannot read casting texture {}",source,ex);
            }
        }
    }

    private static final class Mask {
        final int size;
        final int[] pixels;
        Mask(NativeImage image){
            size=Math.min(64,Math.min(image.getWidth(),image.getHeight()));
            pixels=new int[size*size];
            int low=255,high=0;
            for(int i=0;i<pixels.length;i++){
                int p=image.getPixelRGBA(i%size*image.getWidth()/size,i/size*Math.min(image.getWidth(),image.getHeight())/size);
                if((p>>>24)==0)continue;
                int value=((p&255)*3+((p>>>8)&255)*6+((p>>>16)&255))/10;
                low=Math.min(low,value);
                high=Math.max(high,value);
                pixels[i]=(p&0xff000000)|value;
            }
            for(int i=0;i<pixels.length;i++){
                int p=pixels[i];
                if(p!=0)pixels[i]=(p&0xff000000)|(low==high?255:255*((p&255)-low)/(high-low));
            }
        }
        SpriteContents create(ResourceLocation id,NTMMaterial metal){
            var image=new NativeImage(size,size,false);
            int light=metal==null?0xffffff:metal.solidColorLight;
            int dark=metal==null?0x202020:metal.solidColorDark;
            if(light==dark)dark=(light>>2)&0x3f3f3f;
            for(int i=0;i<pixels.length;i++){
                int p=pixels[i],v=p&255;
                int color=(p&0xff000000)|channel(v,dark>>16,light>>16)
                    |channel(v,dark>>8,light>>8)<<8|channel(v,dark,light)<<16;
                image.setPixelRGBA(i%size,i/size,p==0?0:color);
            }
            return new SpriteContents(id,new FrameSize(size,size),image,ResourceMetadata.EMPTY);
        }
        private static int channel(int value,int dark,int light){
            int mixed=((dark&255)*(255-value)+(light&255)*value)/255;
            return value<55?mixed*(55+value*3)/220:mixed;
        }
    }

    private static Casting recipe(String key){
        var level=Minecraft.getInstance().level;
        var id=key.contains(":")?ResourceLocation.tryParse(key):ResourceLocation.tryBuild("crafttweaker",key);
        if(level==null||id==null||key.isEmpty())return null;
        var holder=level.getRecipeManager().byKey(id).orElse(null);
        return holder!=null&&holder.value() instanceof Casting c?c:null;
    }
    @SubscribeEvent public static void bake(ModelEvent.ModifyBakingResult event){
        event.getModels().computeIfPresent(new ModelResourceLocation(PART,"inventory"),(key,base)->
            new BakedModelWrapper<BakedModel>(base){
                private final ItemOverrides variants=new ItemOverrides(){
                    private final java.util.Map<ResourceLocation,BakedModel> cache=new java.util.HashMap<>();
                    @Override public BakedModel resolve(BakedModel model,ItemStack stack,net.minecraft.client.multiplayer.ClientLevel level,
                                                       net.minecraft.world.entity.LivingEntity entity,int seed){
                        var original=base.getOverrides().resolve(base,stack,level,entity,seed);
                        if(original==null)return base;
                        var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
                        var cast=recipe(data.getString("ntmc_cast"));
                        var metal=cast!=null?cast.material():Mats.matByName.get(data.getString("material"));
                        if(metal==null)return original;
                        int index=shape(stack,cast)-1;
                        if(index<0||index>=MetalSlots.MODELS.size())return original;
                        var id=sprite(MetalSlots.MODELS.get(index),metal);
                        return cache.computeIfAbsent(id,k->colored(original,k));
                    }
                };
                @Override public ItemOverrides getOverrides(){return variants;}
            });
    }
    private static BakedModel colored(BakedModel original,ResourceLocation id){
        var icon=Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(id);
        if(icon.contents().name().equals(MissingTextureAtlasSprite.getLocation()))return original;
        var builder=new SimpleBakedModel.Builder(original.useAmbientOcclusion(),original.usesBlockLight(),
            original.isGui3d(),original.getTransforms(),ItemOverrides.EMPTY).particle(icon);
        if(!original.isGui3d()){
            var elements=UnbakedGeometryHelper.createUnbakedItemElements(0,icon);
            for(var q:UnbakedGeometryHelper.bakeElements(elements,m->icon,BlockModelRotation.X0_Y0))
                builder.addUnculledFace(q);
            return builder.item().build();
        }
        var random=RandomSource.create(42);
        for(var face:Direction.values())for(var q:original.getQuads(null,face,random)){
            var vertices=q.getVertices().clone();
            for(int i=0;i<vertices.length;i+=vertices.length/4){
                float u=q.getSprite().getUOffset(Float.intBitsToFloat(vertices[i+4]));
                float v=q.getSprite().getVOffset(Float.intBitsToFloat(vertices[i+5]));
                vertices[i+4]=Float.floatToRawIntBits(icon.getU(u));
                vertices[i+5]=Float.floatToRawIntBits(icon.getV(v));
            }
            builder.addCulledFace(face,new BakedQuad(vertices,-1,q.getDirection(),icon,q.isShade(),q.hasAmbientOcclusion()));
        }
        return builder.build();
    }
    private static int shape(ItemStack stack,Casting cast){
        if(cast!=null)return MetalSlots.model(BuiltInRegistries.ITEM.getKey(cast.mold()).toString());
        return stack.getOrDefault(DataComponents.CUSTOM_MODEL_DATA,new CustomModelData(1)).value();
    }
    @SubscribeEvent public static void models(FMLClientSetupEvent event){
        event.enqueueWork(()->ItemProperties.register(BuiltInRegistries.ITEM.get(PART),
            ResourceLocation.parse("ntmconvenience:shape"),(ItemPropertyFunction)(stack,level,entity,seed)->{
                var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
                return shape(stack,recipe(data.getString("ntmc_cast")));
            }));
    }
}
