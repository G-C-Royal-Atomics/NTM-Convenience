package dev.ntmc;

import com.hbm.registration.Reg;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.fml.loading.FMLPaths;
import java.io.*;
import dev.ntmc.compat.Compatibility;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.api.distmarker.Dist;
import java.nio.file.*;
import java.util.Properties;

@Mod("ntmconvenience")
@EventBusSubscriber(modid="ntmconvenience")
public final class Convenience {

    static {
        Reg.in("ntmconvenience");
    }

    public Convenience(net.neoforged.bus.api.IEventBus bus){
        Reg.in("ntmconvenience");
        PlayerStats.register(bus);
        CustomFluids.register(bus);
        bus.addListener(FluidAssets::add);
        Casting.register(bus);
        ConstructionWand.register(bus);
        WideRitual.register(bus);
        SawRecipe.register(bus);
        if(Compatibility.enabled("damage"))NeoForge.EVENT_BUS.register(PlayerStats.class);
        if(Compatibility.enabled("dye"))NeoForge.EVENT_BUS.register(LineDye.class);
        if(Compatibility.enabled("routes"))NeoForge.EVENT_BUS.register(Routes.class);
        if(FMLEnvironment.dist==Dist.CLIENT)Client.register(bus);
    }

    private static final class Client {
        static void register(net.neoforged.bus.api.IEventBus bus){
            bus.addListener(CastPartsTab::build);
            NeoForge.EVENT_BUS.register(CastPartsTab.class);
            NeoForge.EVENT_BUS.register(WandPreview.class);
            NeoForge.EVENT_BUS.register(Options.class);
            if(Compatibility.enabled("preview"))NeoForge.EVENT_BUS.register(Projection.class);
        }
    }

    private static final Properties state = new Properties();
    private static final Path file = FMLPaths.CONFIGDIR.get().resolve("ntmconvenience.properties");

    static {
        if (Files.exists(file)) try (var in=Files.newInputStream(file)) {
            state.load(in);
        } catch (IOException ex) { com.mojang.logging.LogUtils.getLogger().warn("NTMC preferences",ex); }
    }

    static boolean flag(String key){return Boolean.parseBoolean(state.getProperty(key));}

    static synchronized void save(String key,Object value){
        state.setProperty(key,value.toString());
        try(var out=Files.newOutputStream(file)){state.store(out,"NTM convenience");}
        catch(IOException ex){com.mojang.logging.LogUtils.getLogger().warn("NTMC preferences",ex);}
    }

    static int visit(){
        int age=0;
        try {age=Integer.parseInt(state.getProperty("visits","0"));} catch(NumberFormatException ignored){}
        save("visits",Math.min(age+1,10000));
        return age;
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();
        if(Features.on("reload") && !server.isDedicatedServer() && flag("reload") && server.getPlayerCount()>0){
            save("reload",false);
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(),"reload");
        }
    }
}