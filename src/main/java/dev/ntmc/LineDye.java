package dev.ntmc;

import com.hbm.blockentity.network.BlockEntityPylonBase;
import com.hbm.blocks.multiblock.MultiblockSurface;
import com.hbm.items.ModItems;
import com.hbm.util.ColorUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import java.util.*;

@EventBusSubscriber(modid="ntmconvenience")
public final class LineDye {
    static int color(ItemStack stack) {
        int rgb=ColorUtil.getColorFromDye(stack);
        if(rgb!=0)return rgb;
        var chemical=ModItems.CHEMICAL_DYE.typeOf(stack);
        return chemical==null?0:ColorUtil.getColorFromDye(new ItemStack(DyeItem.byColor(chemical.dye)));
    }

    @SubscribeEvent public static void click(PlayerInteractEvent.RightClickBlock event) {
        Player player=event.getEntity();
        if(event.getHand()!=InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                || player.isSpectator() || !player.mayBuild())return;
        var dye=player.getMainHandItem();
        if(dye.isEmpty())return;
        int rgb=color(dye);
        if(rgb==0)return;
        var level=player.level();
        var core=MultiblockSurface.coreOfAny(level,event.getPos());
        var pos=core==null?event.getPos():core;
        if(!(level.getBlockEntity(pos) instanceof BlockEntityPylonBase))return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if(level instanceof ServerLevel world)
            player.displayClientMessage(paint(world,player,pos,dye,rgb),true);
    }

    private static Component paint(ServerLevel world,Player player,BlockPos start,ItemStack dye,int rgb){
        var pending=new ArrayDeque<BlockPos>();
        var visited=new HashSet<BlockPos>();
        var targets=new ArrayList<BlockEntityPylonBase>();
        pending.add(start);
        while(!pending.isEmpty()){
            var pos=pending.removeFirst();
            if(!visited.add(pos))continue;
            if(!world.hasChunkAt(pos) || !(world.getBlockEntity(pos) instanceof BlockEntityPylonBase pole))
                return Component.translatable("ntmc.dye.unloaded");
            if(pole.connections.length>2){
                if(pos.equals(start))return Component.translatable("ntmc.dye.fork");
                continue;
            }
            if(pole.color!=rgb){
                if(!world.mayInteract(player,pos) || !player.mayUseItemAt(pos,net.minecraft.core.Direction.UP,dye))
                    return Component.translatable("ntmc.dye.protected");
                targets.add(pole);
            }
            for(long other:pole.connections)pending.add(BlockPos.of(other));
        }
        if(targets.isEmpty())return Component.translatable("ntmc.dye.same");
        var stacks=new ArrayDeque<ItemStack>();
        stacks.add(dye);
        int available=dye.getCount();
        for(var stack:player.getInventory().items){
            if(stack!=dye && ItemStack.isSameItemSameComponents(dye,stack)){
                stacks.add(stack);
                available+=stack.getCount();
            }
        }
        boolean creative=player.getAbilities().instabuild;
        if(!creative && available<targets.size())
            return Component.translatable("ntmc.dye.short",targets.size(),available);
        for(var pole:targets){
            var stack=stacks.getFirst();
            pole.setColor(rgb,stack,player);
            if(stack.isEmpty())stacks.removeFirst();
        }
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        return Component.translatable("ntmc.dye.done",targets.size(),creative?0:targets.size());
    }
}
