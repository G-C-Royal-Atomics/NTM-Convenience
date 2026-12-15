package dev.ntmc;

import com.hbm.backport.client.blockmodel.BakedQuad;
import com.hbm.backport.client.blockmodel.QuadCollection;
import com.hbm.backport.client.blockmodel.SimpleModelWrapper;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class PortOverlay {
    private static final float GAP = 1f / 512f;

    public static SimpleModelWrapper lift(SimpleModelWrapper frame) {
        var out = new QuadCollection.Builder();
        for (Direction face : Direction.values()) {
            for (var quad : frame.getQuads(face)) out.addCulledFace(face, lift(quad));
        }
        for (var quad : frame.getQuads(null)) out.addUnculledFace(lift(quad));
        return new SimpleModelWrapper(out.build(), frame.useAmbientOcclusion(), frame.particleMaterial());
    }

    private static BakedQuad lift(BakedQuad q) {
        Direction face = q.direction();
        return new BakedQuad(offset(q.position0(),face),offset(q.position1(),face),
                offset(q.position2(),face),offset(q.position3(),face),
                q.packedUV0(),q.packedUV1(),q.packedUV2(),q.packedUV3(),
                face,q.materialInfo(),q.bakedNormals(),q.bakedColors());
    }

    private static Vector3fc offset(Vector3fc point, Direction face) {
        return new Vector3f(point).add(GAP*face.getStepX(),GAP*face.getStepY(),GAP*face.getStepZ());
    }
}
