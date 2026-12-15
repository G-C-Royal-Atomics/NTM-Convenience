package dev.ntmc;

import com.hbm.config.*;
import com.hbm.data.GameplayConfig;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import static com.hbm.config.ConfigSchema.*;

enum Settings {
    EXPENSIVE(ENABLE_EXPENSIVE_MODE), M528(ENABLE_528), RAMPANT("glyphids.rampant_mode"),
    M328(), FBL("raids.enabled"), LBSM(ENABLE_LBSM),
    GRAVITY(ENABLE_528_MACHINE_GRAVITY), PRESSURE(ENABLE_528_PRESSURIZED_RECIPES),
    SIMPLE(ENABLE_LBSM_SIMPLE_CRAFTING), ANVIL(ENABLE_LBSM_UNLOCK_ANVIL),
    CONVEYOR(CONVEYOR_CRAM_EXPLODE), GEYSERS(WORLD_GEYSERS), GLYPHIDS(GLYPHIDS_ENABLED),
    RESERVE();
    final ConfigEntry<Boolean> entry;
    final String path;
    Settings(){entry=null; path=null;}
    Settings(String path){this.path=path;entry=null;}
    Settings(ConfigEntry<Boolean> entry){this.entry=entry;path=null;}
    ConfigValue<Boolean> gameplay(){return GameplayConfig.SPEC.getValues().get(path);}
    boolean read(){
        if(path!=null) return gameplay().get();
        if(this==M328) return EXPENSIVE.read() && RAMPANT.read() && M528.read();
        if(this==RESERVE) return ((Number)NeoForgeHbmConfig.VALUES.get(FOREIGN_EXPORT_RESERVE).get()).doubleValue()==1;
        return (Boolean)NeoForgeHbmConfig.VALUES.get(entry).get();
    }
    void write(boolean on){
        if(path!=null){
            gameplay().set(on);
            GameplayConfig.SPEC.save();
            GameplayConfig.onReload();
        } else if(this==RESERVE) NeoForgeHbmConfig.set(FOREIGN_EXPORT_RESERVE,on?1d:0d);
        else if(entry!=null) NeoForgeHbmConfig.set(entry,on);
    }
}
