package dev.ntmc.mixin;

import com.hbm.backport.client.blockmodel.BlockStateModel;
import com.hbm.backport.client.blockmodel.BlockStateModelSet;
import com.hbm.client.model.PaintableDuctModel;
import dev.ntmc.ConnectedFacade;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.hbm.backport.client.blockmodel.SimpleModelWrapper;
import dev.ntmc.PortOverlay;
import org.spongepowered.asm.mixin.injection.*;

@Mixin(value=PaintableDuctModel.Baked.class,remap=false)
abstract class PipeModelMixin {
    @Shadow @Final private PaintableDuctModel.Root root;
    @Shadow @Final @Mutable private SimpleModelWrapper frame;

    @Inject(method="<init>",at=@At("RETURN"))
    private void ntmc$liftPort(CallbackInfo ci) {
        if (frame != null && root.painted() && root.overlay() &&
                (root.kind() == PaintableDuctModel.Kind.DUCT || root.kind() == PaintableDuctModel.Kind.EXHAUST
                        || root.kind() == PaintableDuctModel.Kind.CABLE)) {
            frame = PortOverlay.lift(frame);
        }
    }

    @Redirect(method="visit",at=@At(value="INVOKE",target="Lcom/hbm/backport/client/blockmodel/BlockStateModelSet;get(Lnet/minecraft/world/level/block/state/BlockState;)Lcom/hbm/backport/client/blockmodel/BlockStateModel;"))
    private BlockStateModel ntmc$copyAt(BlockStateModelSet models, BlockState copy,
            BlockAndTintGetter view, BlockPos pos, RandomSource random, @Coerce Object visitor) {
        return ConnectedFacade.resolve(models,copy,view,pos);
    }
}
