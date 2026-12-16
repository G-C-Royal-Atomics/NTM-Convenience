package dev.ntmc;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import net.neoforged.fml.loading.FMLPaths;

public final class Features {
    public static final List<String> KEYS=List.of("routes","preview","anchors","fourBlocks","wiring","wear",
        "dye","fluid","facades","ports","radiation","damage","inventorysorter","refoxed","terminal",
        "settings","keys","warningSound","aging","reload");
    private static final Path FILE=FMLPaths.CONFIGDIR.get().resolve("ntmconvenience-features.properties");
    private static final Properties saved=new Properties();
    private static final Map<String,Boolean> active;
    static {
        if(Files.exists(FILE)){
            try(var in=Files.newInputStream(FILE)){saved.load(in);}
            catch(IOException | IllegalArgumentException e){org.apache.logging.log4j.LogManager.getLogger("NTMConvenience").warn("Cannot read "+FILE,e);}
        }
        var defaults=new LinkedHashMap<String,Boolean>();
        for(String key:KEYS)defaults.put(key,!"false".equalsIgnoreCase(saved.getProperty(key,"true").trim()));
        active=Map.copyOf(defaults);
        if(!Files.exists(FILE))save(defaults);
    }
    public static boolean on(String key){return active.getOrDefault(key,true);}
    static synchronized Map<String,Boolean> snapshot(){
        var values=new LinkedHashMap<String,Boolean>();
        for(String key:KEYS)values.put(key,!"false".equalsIgnoreCase(saved.getProperty(key,"true").trim()));
        return values;
    }
    static synchronized boolean save(Map<String,Boolean> values){
        var next=new Properties();
        next.putAll(saved);
        for(String key:KEYS)next.setProperty(key,Boolean.toString(values.get(key)));
        try{
            Files.createDirectories(FILE.getParent());
            var tmp=Files.createTempFile(FILE.getParent(),"ntmc-",".tmp");
            try{
                try(var out=Files.newOutputStream(tmp)){next.store(out,"NTM Convenience - restart game/server after changes");}
                try{Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
                catch(AtomicMoveNotSupportedException ex){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
            }finally{Files.deleteIfExists(tmp);}
            saved.putAll(next);
            return true;
        }catch(IOException e){
            org.apache.logging.log4j.LogManager.getLogger("NTMConvenience").warn("Cannot save "+FILE,e);
            return false;
        }
    }
}
