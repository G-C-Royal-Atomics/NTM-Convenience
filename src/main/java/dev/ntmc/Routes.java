package dev.ntmc;

import java.util.*;
import com.hbm.blocks.network.*;
import com.hbm.blocks.network.pneumatic.*;
import com.hbm.items.ModDataComponents;
import com.hbm.items.tool.ConveyorRunData;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import com.hbm.blocks.multiblock.MultiblockSurface;
import com.hbm.blockentity.network.BlockEntityPylonBase;
import dev.ntmc.mixin.*;

public final class Routes {
    enum Kind { LINE, ANCHOR, EXHAUST, PNEUMATIC, POLE, MEDIUM, LARGE, CONNECTOR, SUPER_CONNECTOR;
        boolean anchor(){return this==ANCHOR||this==EXHAUST||this==PNEUMATIC;}
        boolean mounted(){return anchor() || connector();}
        boolean connector(){return this==CONNECTOR || this==SUPER_CONNECTOR;}
        boolean pole(){return this==POLE || this==MEDIUM || this==LARGE;} }
    private static final boolean WIRING=dev.ntmc.compat.Compatibility.enabled("wiring");
    private static final boolean ANCHORS=dev.ntmc.compat.Compatibility.enabled("anchors");
    private static boolean supported(Kind kind){
        if(kind==null)return false;
        return switch(kind){
            case LINE -> true;
            case ANCHOR,EXHAUST,PNEUMATIC -> ANCHORS;
            default -> WIRING;
        };
    }
    static Kind kind(Item item){
        Kind result=detect(item);
        return supported(result)?result:null;
    }
    private static Kind detect(Item item){
        if(!(item instanceof BlockItem bi))return null;
        var b=bi.getBlock();
        if(b instanceof ConnectorBlock)return BuiltInRegistries.ITEM.getKey(item).getPath().equals("red_connector_super")
            ? Kind.SUPER_CONNECTOR : Kind.CONNECTOR;
        if(b instanceof PylonLargeBlock)return Kind.LARGE;
        if(b instanceof PylonMediumBlock)return Kind.MEDIUM;
        if(b instanceof PylonBlock)return Kind.POLE;
        if(b instanceof ExhaustPipeAnchorBlock)return Kind.EXHAUST;
        if(b instanceof PneumoPipeAnchorBlock)return Kind.PNEUMATIC;
        if(b instanceof FluidPipeAnchorBlock)return Kind.ANCHOR;
        if(b instanceof CableBlock || b instanceof CableConductorBlockBase ||
           b instanceof FluidPipeBlock || b instanceof FluidDuctGaugeBlock || b instanceof FluidDuctPaintableBlock ||
           b instanceof PneumoTubeBlock || b instanceof PneumoTubePaintableBlock)return Kind.LINE;
        var key=BuiltInRegistries.ITEM.getKey(item);
        if(!key.getNamespace().equals("hbm"))return null;
        return switch(key.getPath()){
            case "gas_duct","gas_duct_solid","oil_duct","oil_duct_solid","oc_cable_paintable","oil_pipe" -> Kind.LINE;
            default -> null;
        };
    }
    static boolean free(Level level,BlockPos p,Kind kind){
        if(level.isOutsideBuildHeight(p)|| !level.getWorldBorder().isWithinBounds(p)||!level.hasChunkAt(p)||!Surface.open(level,p))return false;
        if(kind.mounted())return Surface.attached(level,p,kind);
        if(kind.pole()){
            if(!level.getBlockState(p.below()).isFaceSturdy(level,p.below(),Direction.UP))return false;
            for(int i=1;i<(kind==Kind.LARGE?16:5);i++)if(level.isOutsideBuildHeight(p.above(i))||!Surface.open(level,p.above(i)))return false;
        }
        return true;
    }
    record Node(BlockPos pos,int cost,int score,Node prev){}
    static List<BlockPos> path(Level level,BlockPos from,BlockPos to,Kind kind){
        if(from.distManhattan(to)>=256 || !free(level,from,kind)||!free(level,to,kind))return List.of();
        var queue=new PriorityQueue<Node>(Comparator.comparingInt(Node::score).thenComparingInt(n->-n.cost));
        var costs=new HashMap<BlockPos,Integer>();
        queue.add(new Node(from,0,0,null));
        costs.put(from,0);
        for(int visited=0;!queue.isEmpty() && visited<3000;visited++){
            Node n=queue.remove();
            if(n.cost!=costs.get(n.pos))continue;
            if(n.pos.equals(to)){
                var result=new ArrayList<BlockPos>();
                for(;n!=null;n=n.prev)result.add(n.pos);
                Collections.reverse(result);
                return result.size()<=256?result:List.of();
            }
            for(Direction dir:Direction.values()){
                if(kind.pole() && dir.getAxis().isVertical())continue;
                BlockPos p=n.pos.relative(dir);
                if(kind.pole() && !free(level,p,kind)){
                    if(free(level,p.above(),kind))p=p.above();
                    else if(free(level,p.below(),kind))p=p.below();
                    else continue;
                }
                int cost=n.cost+1024+(dir.getAxis().isVertical()?1:0);
                if(n.prev!=null && !n.prev.pos.relative(dir).equals(n.pos))cost+=3;
                if(cost>=costs.getOrDefault(p,Integer.MAX_VALUE)||!free(level,p,kind))continue;
                costs.put(p,cost);
                queue.add(new Node(p,cost,cost+(p.distManhattan(to)-(kind.pole()?Math.abs(p.getY()-to.getY()):0))*1024,n));
            }
        }
        return List.of();
    }
    static net.minecraft.core.component.DataComponentType<ConveyorRunData> runKey(){return ModDataComponents.CONVEYOR_RUN.get();}

    static boolean needsWrench(Item item){
        Kind type=kind(item);
        return type!=null && type.anchor() || type==Kind.LINE && !wire(item);
    }
    private static boolean wire(Item item){
        if(!(item instanceof BlockItem block))return false;
        var b=block.getBlock();
        return b instanceof CableBlock || b instanceof CableConductorBlockBase ||
            BuiltInRegistries.ITEM.getKey(item).getPath().contains("cable");
    }
    static int remaining(Player player){
        var tool=player.getOffhandItem();
        if(!tool.is(com.hbm.items.ModItems.WRENCH.get()))return 0;
        if(!Features.on("wear") || player.getAbilities().instabuild || !tool.isDamageableItem())return Integer.MAX_VALUE;
        return Math.max(0,tool.getMaxDamage()-tool.getDamageValue());
    }
    static boolean missingSpool(Player player,Kind kind){
        return kind!=null && (kind.pole() || kind.connector() || kind==Kind.LINE && wire(player.getMainHandItem().getItem()))
            && !player.getOffhandItem().is(com.hbm.items.ModItems.WIRING_RED_COPPER.get());
    }
    static int budget(Player player,ItemStack stack){
        if(missingSpool(player,kind(stack.getItem())))return 0;
        int limit=needsWrench(stack.getItem())?Math.min(256,remaining(player)):256;
        return Math.min(limit,materialBudget(player,stack));
    }
    static int materialBudget(Player player,ItemStack stack){
        if(player.getAbilities().instabuild)return 256;
        int amount=0;
        var sample=stack.copy();
        sample.remove(runKey());
        for(var slot:player.getInventory().items)
            if(slot==stack || ItemStack.isSameItemSameComponents(slot,sample))amount+=slot.getCount();
        return Math.min(256,amount);
    }

    @SubscribeEvent public static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event){
        var player=event.getEntity();
        if(player.level().isClientSide)return;
        for(var slot:player.getInventory().items)clearInactive(player,slot);
        clearInactive(player,player.getOffhandItem());
        clearInactive(player,player.containerMenu.getCarried());
    }
    private static void clearInactive(Player player,ItemStack stack){
        if(!stack.isEmpty() && stack!=player.getMainHandItem() && stack.has(runKey()) && kind(stack.getItem())!=null)stack.remove(runKey());
    }
    @SubscribeEvent public static void drop(net.neoforged.neoforge.event.entity.item.ItemTossEvent event){
        var stack=event.getEntity().getItem();
        if(stack.has(runKey()) && kind(stack.getItem())!=null)stack.remove(runKey());
    }

    @SubscribeEvent public static void click(PlayerInteractEvent.RightClickBlock event){
        Player player=event.getEntity();
        if(!player.mayBuild() || player.isSpectator())return;
        var held=player.getItemInHand(event.getHand());
        Kind kind=kind(held.getItem());
        if(kind==null)return;
        if(event.getHand()!=InteractionHand.MAIN_HAND)return;
        if(!player.isShiftKeyDown()){
            if(!player.level().isClientSide && held.has(runKey())){
                held.remove(runKey());
                player.inventoryMenu.broadcastChanges();
            }
            if(kind.mounted()){
                var context=new BlockPlaceContext(new UseOnContext(player,event.getHand(),event.getHitVec()));
                if(!Surface.supports(player.level(),context.getClickedPos(),context.getClickedFace(),kind)){
                    event.setCanceled(true);
                    event.setCancellationResult(InteractionResult.FAIL);
                }
            }
            return;
        }
        var run=held.get(runKey());
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if(!(player.level() instanceof ServerLevel world))return;
        boolean pipe=needsWrench(held.getItem());
        if(missingSpool(player,kind) || pipe && remaining(player)==0){
            held.remove(runKey());
            player.inventoryMenu.broadcastChanges();
            player.displayClientMessage(Component.translatable(pipe?"ntmc.wrench":"ntmc.spool"),true);
            return;
        }
        var hit=event.getHitVec();
        var target=Surface.hit(world,hit.getBlockPos(),hit.getDirection());
        var anchor=target.base();
        var side=target.face();
        if(kind.mounted() && !Surface.supports(world,anchor.relative(side),side,kind)){
            held.remove(runKey());
            player.inventoryMenu.broadcastChanges();
            player.displayClientMessage(Component.translatable("ntmc.failed"),true);
            return;
        }
        if(run==null){
            held.set(runKey(),new ConveyorRunData(anchor,side,budget(player,held)));
            player.inventoryMenu.broadcastChanges();
            player.displayClientMessage(Component.translatable("ntmc.start"),true);
            return;
        }
        held.remove(runKey());
        var nodes=NativePath.plan(world,player,run.anchor(),run.side(),anchor,side,kind);
        if(pipe && remaining(player)<nodes.size()){
            player.displayClientMessage(Component.translatable("ntmc.wear",nodes.size(),remaining(player)),true);
            return;
        }
        if(nodes.isEmpty() || materialBudget(player,held)<nodes.size()){
            player.displayClientMessage(Component.translatable("ntmc.failed"),true);
            return;
        }
        var mounts=new Mounts(nodes.getFirst(),run.side(),nodes.getLast(),side,kind);
        for(var pos:nodes)if(!world.mayInteract(player,pos)||!player.mayUseItemAt(pos,mounts.face(world,pos),held))return;
        int count=build(world,player,nodes,kind,mounts);
        player.inventoryMenu.broadcastChanges();
        player.displayClientMessage(Component.translatable(count<0?"ntmc.link":"ntmc.done",Math.abs(count),nodes.size()),true);
    }
    static int build(ServerLevel world,Player player,List<BlockPos> nodes,Kind kind,Mounts mounts){
        if(!supported(kind))return 0;
        int count=0;
        BlockPos prev=null;
        var sample=player.getMainHandItem().copy();
        for(var p:nodes){
            if(needsWrench(sample.getItem()) && remaining(player)==0)break;
            var stack=player.getMainHandItem();
            if(stack.isEmpty()){
                for(var spare:player.getInventory().items){
                    if(ItemStack.isSameItemSameComponents(sample,spare)){
                        player.setItemInHand(InteractionHand.MAIN_HAND,spare.split(Math.min(spare.getCount(),nodes.size()-count)));
                        break;
                    }
                }
                stack=player.getMainHandItem();
            }
            if(!ItemStack.isSameItemSameComponents(stack,sample)||!free(world,p,kind))break;
            var facing=mounts.face(world,p);
            if(kind.mounted() && !Surface.supports(world,p,facing,kind))break;
            var base=p.relative(facing.getOpposite());
            if(!base.equals(p)&&world.getBlockState(base).canBeReplaced())base=p;
            var hit=new BlockHitResult(Vec3.atCenterOf(p).relative(facing,-0.5),facing,base,false);
            var use=new UseOnContext(player,InteractionHand.MAIN_HAND,hit);
            if(!new BlockPlaceContext(use).getClickedPos().equals(p))break;
            if(!stack.useOn(use).consumesAction() || Surface.open(world,p))break;
            count++;
            if(Features.on("wear") && needsWrench(sample.getItem()) && !player.getAbilities().instabuild)
                player.getOffhandItem().hurtAndBreak(1,player,net.minecraft.world.entity.EquipmentSlot.OFFHAND);
            if(prev!=null && kind.anchor() && !"Pipe end".equals(WrenchAccess.connectAnchors(world,prev,p)))return -count;
            if(prev!=null && (kind.pole() || kind.connector())){
                var a=MultiblockSurface.coreOfAny(world,prev);
                var b=MultiblockSurface.coreOfAny(world,p);
                if(!(world.getBlockEntity(a==null?prev:a) instanceof BlockEntityPylonBase first)
                    || !(world.getBlockEntity(b==null?p:b) instanceof BlockEntityPylonBase second)
                    || !"Wire end".equals(WiringAccess.connectPoles(world,first,second)))return -count;
            }
            prev=p;
        }
        return count;
    }
}
