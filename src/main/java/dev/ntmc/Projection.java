package dev.ntmc;

import com.hbm.items.ModItems;
import com.hbm.items.tool.*;
import com.hbm.items.tool.ItemConveyorWand.ConveyorType;
import net.minecraft.core.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.PipeBlock;
import java.util.*;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid="ntmconvenience",value=Dist.CLIENT)
public final class Projection {
    private static List<BlockPos> markers=List.of();
    private static boolean available;
    private static Item previewItem;
    private static BlockPos first;
    private static Mounts mounts;
    @SubscribeEvent public static void guide(RenderLevelStageEvent event){
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES || markers.isEmpty())return;
        var mc=Minecraft.getInstance();
        if(mc.player==null || mc.options.hideGui || !(mc.hitResult instanceof BlockHitResult hit)
            || hit.getType()!=HitResult.Type.BLOCK)return;
        var held=mc.player.getMainHandItem();
        var run=held.get(Routes.runKey());
        if(run==null || !held.is(previewItem) || !first.equals(run.anchor()))return;
        var cam=event.getCamera().getPosition();
        var pose=event.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x,-cam.y,-cam.z);
        var source=mc.renderBuffers().bufferSource();
        var lines=source.getBuffer(RenderType.lines());
        var prev=markers.getFirst();
        for(var p:markers){
            var start=mounts.point(mc.level,prev);
            var end=mounts.point(mc.level,p);
            var delta=end.subtract(start);
            if(delta.lengthSqr()>1 || (mounts.kind().connector() && !p.equals(prev))){
                var normal=delta.normalize();
                for(var v:List.of(start,end)){
                    lines.addVertex(pose.last(),(float)v.x,(float)v.y,(float)v.z)
                        .setColor(available?0:255,available?255:0,available?255:0,235)
                        .setNormal(pose.last(),(float)normal.x,(float)normal.y,(float)normal.z);
                }
            }
            var box=new AABB(delta.lengthSqr()>1 || mounts.kind().connector()?end:start,end).inflate(0.105);
            LevelRenderer.renderLineBox(pose,lines,box,available?0:1,available?1:0,available?1:0,0.9f);
            prev=p;
        }
        source.endBatch(RenderType.lines());
        pose.popPose();
    }
    public static ItemStack previewStack(Player player){
        var stack=player.getMainHandItem();
        var run=stack.get(Routes.runKey());
        if(run==null || Routes.kind(stack.getItem())==null)return stack;
        var wand=ModItems.CONVEYOR_WAND.stack(ConveyorType.REGULAR);
        wand.set(Routes.runKey(),new ConveyorRunData(run.anchor(),run.side(),Routes.budget(player,stack)));
        return wand;
    }
    public static int render(Level level,ConveyorPlacer volume,ConveyorType type,Player player,
            BlockPos a,Direction face,BlockPos b,Direction side,int budget){
        var item=player.getMainHandItem().getItem();
        var kind=Routes.kind(item);
        if(kind==null || !(item instanceof BlockItem block))
            return ConveyorRoute.construct(level,volume,type,player,a,face,b,side,budget);
        var hit=net.minecraft.client.Minecraft.getInstance().hitResult;
        if(hit instanceof BlockHitResult target){
            var surface=Surface.hit(level,target.getBlockPos(),target.getDirection());
            b=surface.base();
            side=surface.face();
        }
        var nodes=NativePath.plan(level,player,a,face,b,side,kind);
        var cells=new HashSet<>(nodes);
        boolean valid=!nodes.isEmpty() && nodes.size()<=budget;
        if(nodes.isEmpty()){
            cells.add(a.relative(face));
            cells.add(b.relative(side));
        }
        available=valid;
        previewItem=item;
        first=a;
        mounts=new Mounts(a.relative(face),face,b.relative(side),side,kind);
        markers=nodes.isEmpty()?List.of(b.relative(side)):nodes;
        for(var p:cells){
            var state=block.getBlock().defaultBlockState();
            if(kind.mounted())state=state.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,mounts.face(level,p));
            for(var entry:PipeBlock.PROPERTY_BY_DIRECTION.entrySet()){
                var property=entry.getValue();
                if(state.hasProperty(property))state=state.setValue(property,cells.contains(p.relative(entry.getKey())));
            }
            volume.place(p,state);
        }
        return valid?nodes.size():-1;
    }
}
