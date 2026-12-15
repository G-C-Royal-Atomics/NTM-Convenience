package dev.ntmc.mixin;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value=com.hbm.items.tool.ItemWrench.class,remap=false)
public interface WrenchAccess {
    @Invoker("connect")
    static String connectAnchors(ServerLevel level,BlockPos from,BlockPos to){throw new AssertionError();}
}
