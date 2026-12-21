package dev.ntmc.mixin;

import com.hbm.blocks.generic.BlockPedestal;
import com.hbm.blockentity.BlockEntityPedestal;
import com.hbm.inventory.recipes.PedestalRecipes.ExtraCondition;
import dev.ntmc.WideRitual;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=BlockPedestal.class,remap=false)
abstract class RitualMixin {
    @Shadow private static boolean matchesExtra(Level level,BlockPos pos,ExtraCondition extra){throw new AssertionError();}
    @Shadow private static void update(Level level,BlockPos pos,BlockState state,BlockEntityPedestal pedestal){throw new AssertionError();}

    @Inject(method="neighborChanged",at=@At("HEAD"),cancellable=true)
    private void ntmc$ritual(BlockState state,Level level,BlockPos pos,Block neighbor,com.hbm.backport.Orientation orientation,boolean moving,CallbackInfo ci){
        if(level.isClientSide||!level.hasNeighborSignal(pos)||!(level.getBlockEntity(pos) instanceof BlockEntityPedestal center))return;
        var recipes=level.getRecipeManager().getAllRecipesFor(WideRitual.TYPE.get());
        if(recipes.isEmpty()||!level.hasChunksAt(pos.offset(-2,0,-2),pos.offset(2,0,2)))return;
        var blocks=new BlockEntityPedestal[25];
        var stacks=new ItemStack[25];
        int occupied=0;
        for(int i=0;i<25;i++){
            if(level.getBlockEntity(pos.offset(i%5-2,0,i/5-2)) instanceof BlockEntityPedestal p)blocks[i]=p;
            stacks[i]=blocks[i]==null?ItemStack.EMPTY:blocks[i].item;
            if(!stacks[i].isEmpty())occupied++;
        }
        for(var holder:recipes){
            var r=holder.value();
            if(!r.accepts(stacks,occupied)||!matchesExtra(level,pos,r.extra()))continue;
            for(var cell:r.cells()){
                var p=blocks[cell.index()];
                if(p==center)continue;
                p.item=ItemStack.EMPTY;
                update(level,p.getBlockPos(),p.getBlockState(),p);
            }
            center.item=level.random.nextFloat()<r.chance()?r.result().copy():ItemStack.EMPTY;
            update(level,pos,state,center);
            com.hbm.particle.helper.ExplosionSmallCreator.composeEffect(level,pos.getX()+.5,pos.getY()+1.5,pos.getZ()+.5,10,2.5f,1f);
            for(var player:level.getEntitiesOfClass(net.minecraft.world.entity.player.Player.class,new net.minecraft.world.phys.AABB(pos).inflate(50)))
                player.awardStat(com.hbm.stats.ModStats.LEGENDARY.get());
            ci.cancel();return;
        }
    }
}
