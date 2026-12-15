package dev.ntmc.mixin;
import com.hbm.blockentity.network.BlockEntityPylonBase;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value=com.hbm.items.tool.ItemWiring.class,remap=false)
public interface WiringAccess {
    @Invoker("connect")
    static String connectPoles(ServerLevel level,BlockEntityPylonBase from,BlockEntityPylonBase to){throw new AssertionError();}
}
