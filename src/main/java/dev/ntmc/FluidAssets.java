package dev.ntmc;

import com.google.gson.Gson;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.*;
import net.minecraft.server.packs.repository.*;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.AddPackFindersEvent;

final class FluidAssets {
    static void add(AddPackFindersEvent event){
        if(CustomFluids.phases.isEmpty())return;
        boolean data=event.getPackType()==PackType.SERVER_DATA;
        var root=FMLPaths.GAMEDIR.get().resolve("ntmconvenience/generated_fluids"+(data?"_data":""));
        var assets=root.resolve("assets/ntmconvenience");
        try{
            Files.createDirectories(root);
            Files.writeString(root.resolve("pack.mcmeta"),"{\"pack\":{\"pack_format\":"+(data?48:34)+",\"description\":\"NTM Convenience fluids\"}}");
            if(data){
                var props=Files.createDirectories(root.resolve("data/ntmconvenience/fluid_property"));
                try(var old=Files.newDirectoryStream(props,"ntmc{_,v_}*.json")){
                    for(var file:old)if(CustomFluids.phases.stream().noneMatch(e->file.getFileName().toString().equals(e.path()+".json")))Files.delete(file);
                }
                for(var e:CustomFluids.phases){
                    var properties=e.entry().traits().properties(e.entry(),e.vapor());
                    Files.writeString(props.resolve(e.path()+".json"),new Gson().toJson(properties));
                }
            }else{
                Files.createDirectories(assets.resolve("lang"));
                var lang=new TreeMap<String,String>();
                for(var e:CustomFluids.phases){
                    lang.put("block.ntmconvenience."+e.path(),e.name());
                    lang.put("fluid.ntmconvenience."+e.path(),e.name());
                    var image=new BufferedImage(16,16,BufferedImage.TYPE_INT_RGB);
                    for(int y=0;y<16;y++)for(int x=0;x<16;x++){
                        double light=.92+.06*Math.sin(y*1.57+Math.sin(x*.785))+.02*Math.cos((x+y)*.785);
                        int rgb=0;
                        for(int i=0;i<=16;i+=8)rgb|=(int)Math.round(((e.color()>>i)&255)*light)<<i;
                        image.setRGB(x,y,rgb);
                    }
                    for(String folder:List.of("gui/fluids/","block/fluid/","models/tank/tank_")){
                        var file=assets.resolve("textures/"+folder+e.path()+".png");
                        Files.createDirectories(file.getParent());
                        ImageIO.write(image,"png",file.toFile());
                    }
                }
                for(String locale:List.of("ru_ru","en_us"))Files.writeString(assets.resolve("lang/"+locale+".json"),new Gson().toJson(lang));
            }
        }catch(IOException ex){throw new UncheckedIOException(ex);}
        event.addRepositorySource(out->{
            var loc=new PackLocationInfo("ntmc_fluids",Component.literal("NTM Convenience fluids"),PackSource.BUILT_IN,Optional.empty());
            var pack=Pack.readMetaAndCreate(loc,new PathPackResources.PathResourcesSupplier(root),event.getPackType(),new PackSelectionConfig(true,Pack.Position.TOP,false));
            if(pack!=null)out.accept(pack);
        });
    }
}
