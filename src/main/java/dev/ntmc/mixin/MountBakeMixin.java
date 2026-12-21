package dev.ntmc.mixin;
import com.hbm.backport.client.blockmodel.*;
import dev.ntmc.*;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import java.util.Map;

@Mixin(value=BlockModels.class,remap=false)
abstract class MountBakeMixin {
    @ModifyArg(method="modifyBakingResult",at=@At(value="INVOKE",target="Lcom/hbm/client/model/SectionedModel;prepare(Ljava/util/Map;)Ljava/util/Map;"),index=0)
    private static Map<BlockState,BlockStateModel> ntmc$ceiling(Map<BlockState,BlockStateModel> models){
        models.replaceAll((state,model)->Turrets.down(state)?
            BlockStateModels.wrap(new MountModels(new BlockModelAdapter(model),Turrets.height(state)),state):model);
        return models;
    }
}
