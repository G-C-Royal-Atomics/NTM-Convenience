package dev.ntmc.mixin;

import com.hbm.items.tool.*;
import com.hbm.items.tool.ItemConveyorWand.ConveyorType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import dev.ntmc.Projection;

@Mixin(value=com.hbm.client.render.ConveyorPreviewRenderer.class,remap=false)
abstract class PreviewMixin {
    @Redirect(method="submit",at=@At(value="INVOKE",target="Lnet/minecraft/client/player/LocalPlayer;getMainHandItem()Lnet/minecraft/world/item/ItemStack;"))
    private static ItemStack ntmc$preview(LocalPlayer player){
        return Projection.previewStack(player);
    }

    @Redirect(method="route",at=@At(value="INVOKE",target="Lcom/hbm/items/tool/ConveyorRoute;construct(Lnet/minecraft/world/level/Level;Lcom/hbm/items/tool/ConveyorPlacer;Lcom/hbm/items/tool/ItemConveyorWand$ConveyorType;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;I)I"))
    private static int ntmc$previewRoute(Level level,ConveyorPlacer volume,ConveyorType type,Player player,
            BlockPos a,Direction face,BlockPos b,Direction side,int budget){
        return Projection.render(level,volume,type,player,a,face,b,side,budget);
    }
}
