package dev.ntmc;

import java.util.*;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;

public final class MountModels extends BakedModelWrapper<BakedModel> {
    final int height;
    public MountModels(BakedModel original,int height){super(original);this.height=height;}
    private Direction mirror(Direction d){return d!=null && d.getAxis()==Direction.Axis.Y?d.getOpposite():d;}
    private BakedQuad flip(BakedQuad q){
        int[] a=q.getVertices(),out=new int[a.length];int stride=a.length/4;
        for(int i=0;i<4;i++){
            int at=i*stride;
            System.arraycopy(a,(3-i)*stride,out,at,stride);
            out[at+1]=Float.floatToRawIntBits(height-Float.intBitsToFloat(out[at+1]));
            if(stride>=8)out[at+7]=(out[at+7]&~0xff00)|(-(out[at+7]&0xff00)&0xff00);
        }
        return new BakedQuad(out,q.getTintIndex(),mirror(q.getDirection()),q.getSprite(),q.isShade(),q.hasAmbientOcclusion());
    }
    @Override public List<BakedQuad> getQuads(BlockState s,Direction face,RandomSource random,ModelData data,RenderType layer){
        return originalModel.getQuads(s,mirror(face),random,data,layer).stream().map(this::flip).toList();
    }
    @Override public List<BakedQuad> getQuads(BlockState s,Direction face,RandomSource random){
        return originalModel.getQuads(s,mirror(face),random).stream().map(this::flip).toList();
    }
}
