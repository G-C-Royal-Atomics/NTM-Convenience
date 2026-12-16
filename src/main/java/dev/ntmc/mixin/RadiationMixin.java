package dev.ntmc.mixin;

import com.hbm.util.ContaminationUtil;
import dev.ntmc.PlayerStats;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=ContaminationUtil.class,remap=false)
abstract class RadiationMixin {
    @Inject(method="calculateRadiationMod(Lnet/minecraft/world/entity/LivingEntity;)D",at=@At("RETURN"),cancellable=true)
    private static void ntmc$resistance(LivingEntity entity,CallbackInfoReturnable<Double> result){
        if(entity instanceof Player player){
            double percent=player.getAttributeValue(PlayerStats.RADIATION);
            if(percent>0)result.setReturnValue(result.getReturnValue()*(1-percent/100));
        }
    }
}
