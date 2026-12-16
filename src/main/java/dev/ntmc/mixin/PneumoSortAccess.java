package dev.ntmc.mixin;

import com.hbm.client.gui.ScreenPneumoStorageAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value=ScreenPneumoStorageAccess.class,remap=false)
public interface PneumoSortAccess {
    @Invoker("sort") void ntmc$sort(int order);
}
