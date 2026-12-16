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
        if (dev.ntmc.Features.on("ports") && frame != null && root.painted() && root.overlay()) {
            frame = PortOverlay.lift(frame);
        }
    }

    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(
        method="tubeFrame(Lnet/minecraft/world/level/block/entity/BlockEntity;)Lcom/hbm/backport/client/blockmodel/SimpleModelWrapper;",
        at=@At(value="INVOKE",target="Lcom/hbm/client/model/PaintableDuctModel$Baked;wrap(Lcom/hbm/backport/client/blockmodel/QuadCollection$Builder;)Lcom/hbm/backport/client/blockmodel/SimpleModelWrapper;"),require=0)
    private SimpleModelWrapper ntmc$tubePort(SimpleModelWrapper original){
        return dev.ntmc.Features.on("ports") && root.painted() && root.overlay() ? PortOverlay.lift(original) : original;
    }

    @Redirect(method="visit(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/core/BlockPos;Lnet/minecraft/util/RandomSource;Lcom/hbm/client/model/PaintableDuctModel$Baked$PartVisitor;)V",at=@At(value="INVOKE",target="Lcom/hbm/backport/client/blockmodel/BlockStateModelSet;get(Lnet/minecraft/world/level/block/state/BlockState;)Lcom/hbm/backport/client/blockmodel/BlockStateModel;"))
    private BlockStateModel ntmc$copyAt(BlockStateModelSet models, BlockState copy,
            BlockAndTintGetter view, BlockPos pos, RandomSource random, @Coerce Object visitor) {
        return dev.ntmc.Features.on("facades") ? ConnectedFacade.resolve(models,copy,view,pos) : models.get(copy);
    }
}
