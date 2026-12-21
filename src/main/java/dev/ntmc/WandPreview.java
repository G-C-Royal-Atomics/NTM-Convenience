package dev.ntmc;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

public final class WandPreview {
    @SubscribeEvent public static void draw(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES)return;
        var mc=Minecraft.getInstance();
        if(mc.level==null||mc.player==null||!mc.player.isCreative()||mc.options.hideGui
            ||!(mc.hitResult instanceof BlockHitResult hit)||hit.getType()!=HitResult.Type.BLOCK)return;
        var held=mc.player.getMainHandItem();
        if(!held.is(ConstructionWand.WAND.get()))held=mc.player.getOffhandItem();
        if(!held.is(ConstructionWand.WAND.get()))return;
        var data=ConstructionWand.data(held);
        var first=ConstructionWand.first(data,mc.level);
        if(first==null)return;
        var state=ConstructionWand.material(data);
        var box=AABB.encapsulatingFullBlocks(first,hit.getBlockPos()).inflate(.005).move(e.getCamera().getPosition().scale(-1));
        var buffer=mc.renderBuffers().bufferSource();
        boolean clear=state!=null&&state.isAir();
        LevelRenderer.renderLineBox(e.getPoseStack(),buffer.getBuffer(RenderType.lines()),box,
            clear||state==null?1f:.2f,clear?.18f:.95f,state==null?.1f:.32f,1f);
        buffer.endBatch(RenderType.lines());
    }
}
