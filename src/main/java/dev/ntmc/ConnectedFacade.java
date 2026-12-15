package dev.ntmc;

import com.hbm.backport.client.blockmodel.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import java.util.List;

public final class ConnectedFacade extends BakedModelWrapper<BakedModel> {
    public interface Connected {}
    private final ModelData data;

    public ConnectedFacade(BakedModel original, ModelData data) {
        super(original);
        this.data=data;
    }
    public static BlockStateModel resolve(BlockStateModelSet models, BlockState copy,
                                          BlockAndTintGetter view, BlockPos pos) {
        var source=Minecraft.getInstance().getBlockRenderer().getBlockModel(copy);
        if (!(source instanceof Connected) || Facade.visible(view,pos)!=copy) return models.get(copy);
        var data=source.getModelData(view,pos,copy,ModelData.EMPTY);
        return new SingleVariant(BlockStateModels.convert(new ConnectedFacade(source,data),copy));
    }
    @Override public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random,
                                               ModelData unused, RenderType layer) {
        return super.getQuads(state,side,random,data,layer);
    }
    @Override public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData unused) {
        return super.getRenderTypes(state,random,data);
    }
}
