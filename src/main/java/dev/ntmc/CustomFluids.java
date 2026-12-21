package dev.ntmc;

import com.google.gson.*;
import com.hbm.inventory.fluid.*;
import com.hbm.registration.NeoForgeRegistrar;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.neoforged.fml.loading.FMLPaths;

final class CustomFluids {
    static final Path FILE=FMLPaths.CONFIGDIR.get().resolve("ntmconvenience-fluids.json");
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    record Entry(String id,String name,int color,int temperature,int poison,int fire,int reaction,EnumSymbol symbol,FluidTraits traits){
        Entry(String id,String name,int color,int temperature,int poison,int fire,int reaction,EnumSymbol symbol){
            this(id,name,color,temperature,poison,fire,reaction,symbol,FluidTraits.DEFAULT);
        }
        Entry {
            if(traits==null)traits=FluidTraits.DEFAULT;
            if(traits.boiling()!=null&&traits.boiling()<=temperature)throw new IllegalArgumentException("Boiling point must exceed temperature");
            if(id==null||!id.matches("[a-z][a-z0-9_]{0,31}")||name==null||name.isBlank()||name.length()>48||
               color<0||color>0xffffff||temperature < -273||temperature>1000000||symbol==null||
               poison<0||poison>4||fire<0||fire>4||reaction<0||reaction>4)throw new IllegalArgumentException("Invalid NTM fluid: "+id);
        }
        String vaporKey(){return "ntmconvenience:ntmcv_"+id;}
        String key(){return "ntmconvenience:"+path();}
        String expression(){return "<fluid:"+key()+">";}
        String path(){return "ntmc_"+id;}
    }
    static List<Entry> read(){
        if(!Files.exists(FILE))return List.of();
        try{
            var entries=List.of(JSON.fromJson(Files.readString(FILE),Entry[].class));
            if(entries.stream().map(Entry::id).distinct().count()!=entries.size())throw new IllegalArgumentException("Duplicate fluid ID");
            return entries;
        }catch(Exception ex){throw new IllegalStateException("Check "+FILE,ex);}
    }
    static void save(List<Entry> entries)throws IOException{
        Path temp=Files.createTempFile(FILE.getParent(),"ntmc-fluid",".tmp");
        try{
            Files.writeString(temp,JSON.toJson(entries));
            try{Files.move(temp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException e){Files.move(temp,FILE,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(temp);}
    }
    static final List<Entry> active=read();
    record Phase(Entry entry,boolean vapor){
        String key(){return vapor?entry.vaporKey():entry.key();}
        String path(){return key().split(":")[1];}
        String name(){return vapor?"Пар • "+entry.name():entry.name();}
        int color(){return entry.color();}
    }
    static final List<Phase> phases=phases();
    private static List<Phase> phases(){
        var result=new ArrayList<Phase>();
        for(var e:active)result.add(new Phase(e,false));
        for(var e:active)if(e.traits().boiling()!=null)result.add(new Phase(e,true));
        return List.copyOf(result);
    }
    static void register(net.neoforged.bus.api.IEventBus bus){
        if(active.isEmpty())return;
        NeoForgeRegistrar.addon("ntmconvenience",bus,()->{
            for(var e:phases){
                String key=e.path().toUpperCase(Locale.ROOT);
                NTMFluids.register("ntmconvenience",key,"WATER");
            }
        });
    }
}
