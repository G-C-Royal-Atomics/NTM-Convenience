package dev.ntmc;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

final class ConstructionWand extends Item {
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems("ntmconvenience");
    static final Supplier<ConstructionWand> WAND=ITEMS.register("construction_wand",ConstructionWand::new);
    private static final String STATE="wand_block", POINT="wand_first", DIM="wand_dimension";

    private ConstructionWand(){super(new Item.Properties().stacksTo(1));}

    static void register(IEventBus bus){
        ITEMS.register(bus);
        bus.addListener((net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent e)->{
            if(e.getTabKey().location().equals(ResourceLocation.parse("hbm:consumables")))e.accept(WAND.get());
        });
    }

    static CompoundTag data(ItemStack stack){
        return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
    }

    static BlockState material(CompoundTag tag){
        var state=tag.getCompound(STATE);
        var id=ResourceLocation.tryParse(state.getString("Name"));
        if(id==null || !BuiltInRegistries.BLOCK.containsKey(id))return null;
        return NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),state);
    }

    static BlockPos first(CompoundTag tag,Level level){
        return tag.contains(POINT) && tag.getString(DIM).equals(level.dimension().location().toString())
            ?BlockPos.of(tag.getLong(POINT)):null;
    }

    static long volume(BlockPos a,BlockPos b){
        return (Math.abs((long)a.getX()-b.getX())+1)*(Math.abs((long)a.getY()-b.getY())+1)*(Math.abs((long)a.getZ()-b.getZ())+1);
    }

    private static void tell(Player p,String key,Object... args){
        p.displayClientMessage(Component.translatable("ntmc.wand."+key,args),true);
    }

    private static void select(ItemStack stack,Player player,BlockState state){
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->t.put(STATE,NbtUtils.writeBlockState(state)));
        tell(player,"material",state.getBlock().getName());
    }

    static void cancel(ItemStack stack){
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{t.remove(POINT);t.remove(DIM);});
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player p,InteractionHand hand){
        ItemStack stack=p.getItemInHand(hand);
        if(!p.isCreative())return InteractionResultHolder.fail(stack);
        if(!level.isClientSide){
            if(p.isShiftKeyDown())select(stack,p,Blocks.AIR.defaultBlockState());
            else if(data(stack).contains(POINT)){cancel(stack);tell(p,"cancel");}
            else tell(p,"help");
        }
        return InteractionResultHolder.sidedSuccess(stack,level.isClientSide);
    }

    @Override public InteractionResult onItemUseFirst(ItemStack stack,UseOnContext context){
        var player=context.getPlayer();
        var world=context.getLevel();
        var end=context.getClickedPos();
        if(player==null || !player.isCreative())return InteractionResult.FAIL;
        if(world.isClientSide)return InteractionResult.SUCCESS;
        if(player.isShiftKeyDown()){
            select(stack,player,world.getBlockState(end));
            return InteractionResult.CONSUME;
        }
        var tag=data(stack);
        var start=first(tag,world);
        if(start==null){
            CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{
                t.putLong(POINT,end.asLong());
                t.putString(DIM,world.dimension().location().toString());
            });
            tell(player,"first",end.toShortString());
            return InteractionResult.CONSUME;
        }
        var state=material(tag);
        if(state==null){tell(player,"choose");return InteractionResult.CONSUME;}
        int limit=world.getGameRules().getInt(GameRules.RULE_COMMAND_MODIFICATION_BLOCK_LIMIT);
        long count=volume(start,end);
        if(count>limit){tell(player,"limit",count,limit);return InteractionResult.CONSUME;}
        if(world.isOutsideBuildHeight(start)||!world.hasChunksAt(BlockPos.min(start,end),BlockPos.max(start,end))){
            tell(player,"unloaded");return InteractionResult.CONSUME;
        }
        boolean airOnly=BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals("hbm:wand_air");
        boolean privileged=state.getBlock() instanceof GameMasterBlock;
        for(var pos:BlockPos.betweenClosed(start,end)){
            var old=world.getBlockState(pos);
            if(old==state || airOnly&&!old.isAir())continue;
            if(!world.getWorldBorder().isWithinBounds(pos)||!world.mayInteract(player,pos)
                ||!player.mayUseItemAt(pos,context.getClickedFace(),stack)
                ||((privileged || old.getBlock() instanceof GameMasterBlock)&&!player.canUseGameMasterBlocks())
                ||(!old.isAir() && NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(world,pos.immutable(),old,player)).isCanceled())){
                tell(player,"protected",pos.toShortString());return InteractionResult.CONSUME;
            }
        }
        int changed=0;
        for(var pos:BlockPos.betweenClosed(start,end)){
            var old=world.getBlockState(pos);
            if(old==state || airOnly&&!old.isAir())continue;
            if(world.setBlock(pos.immutable(),state,Block.UPDATE_ALL))changed++;
        }
        cancel(stack);
        tell(player,"done",changed);
        return InteractionResult.CONSUME;
    }

    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag){
        var tag=data(stack);
        var block=material(tag);
        lines.add(Component.translatable("ntmc.wand.help").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("ntmc.wand.air").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("ntmc.wand.reset").withStyle(ChatFormatting.GRAY));
        if(block!=null)lines.add(Component.translatable("ntmc.wand.material",block.getBlock().getName())
            .withStyle(block.isAir()?ChatFormatting.RED:ChatFormatting.GOLD));
        if(tag.contains(POINT))lines.add(Component.translatable("ntmc.wand.first",BlockPos.of(tag.getLong(POINT)).toShortString()).withStyle(ChatFormatting.AQUA));
    }
}
