package dev.ntmc.mixin;
import dev.ntmc.Turrets;
import com.hbm.blockentity.turret.BlockEntityTurretBaseNT;
import com.hbm.client.render.RenderTurretBase;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.joml.Matrix4f;

@Mixin(value=RenderTurretBase.class,remap=false)
abstract class MountRenderMixin {
    @ModifyVariable(method="extractRenderState(Lcom/hbm/blockentity/turret/BlockEntityTurretBaseNT;Lcom/hbm/client/render/RenderTurretBase$State;FLnet/minecraft/world/phys/Vec3;Lcom/hbm/backport/client/core/ModelFeatureRenderer$CrumblingOverlay;)V",at=@At(value="INVOKE",target="Lcom/hbm/client/render/RenderTurretBase;emit(Lcom/hbm/blockentity/turret/BlockEntityTurretBaseNT;Lcom/hbm/client/render/RenderTurretBase$State;Lcom/hbm/client/render/TurretFrame;)V"),argsOnly=true,ordinal=0)
    private RenderTurretBase.State ntmc$inclination(RenderTurretBase.State state,@com.llamalad7.mixinextras.sugar.Local(argsOnly=true) BlockEntityTurretBaseNT be){
        if(Turrets.down(be.getBlockState()))state.pitch=-state.pitch;
        return state;
    }
    @Inject(method="extractRenderState(Lcom/hbm/blockentity/turret/BlockEntityTurretBaseNT;Lcom/hbm/client/render/RenderTurretBase$State;FLnet/minecraft/world/phys/Vec3;Lcom/hbm/backport/client/core/ModelFeatureRenderer$CrumblingOverlay;)V",at=@At("RETURN"))
    private void ntmc$pose(BlockEntityTurretBaseNT be,RenderTurretBase.State s,float t,Vec3 camera,@Coerce Object progress,CallbackInfo ci){
        var state=be.getBlockState();
        if(!Turrets.down(state))return;
        var pose=new Matrix4f().translation(0,Turrets.height(state),0).rotateY((float)Math.toRadians(2*s.yaw-180)).rotateX((float)Math.PI);
        for(int i=0;i<s.frame.size();i++){
            var part=s.frame.get(i);
            if(part.texture==com.hbm.main.ResourceManager.turret_connector_tex){
                part.pose.mulLocal(new Matrix4f().translation(0,1,0).scale(1,-1,1));
            }else part.pose.mulLocal(pose);
        }
        s.effect.mulLocal(pose);
    }
}
