package dev.ntmc.mixin;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.core.registries.BuiltInRegistries;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets="dev.engine_room.flywheel.lib.visualization.SimpleBlockEntityVisualizer$Builder",remap=false)
abstract class MountBackendMixin {
    @Shadow @Final private BlockEntityType<?> type;
    @Inject(method="apply",at=@At("HEAD"),cancellable=true)
    private void ntmc$native(CallbackInfoReturnable<Object> ci){
        var id=BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type);
        if(id!=null&&id.getNamespace().equals("hbm")&&id.getPath().startsWith("turret_"))ci.setReturnValue(null);
    }
}
