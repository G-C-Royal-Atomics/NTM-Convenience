package dev.ntmc;

import com.hbm.api.fluidmk2.FluidPipeGraph;
import com.hbm.blockentity.BlockEntityMachineBase;
import com.hbm.blockentity.machine.storage.*;
import com.hbm.blocks.multiblock.MultiblockSurface;
import com.hbm.capability.FluidContainerRows;
import com.hbm.inventory.fluid.NTMFluids;
import com.hbm.items.ModItems;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.*;
import net.neoforged.neoforge.fluids.FluidUtil;
import java.util.*;

public final class Storage {
    private static boolean valid(Fluid f){return f!=null && f!=NTMFluids.NONE && f!=Fluids.EMPTY;}
    public static void select(BlockEntityMachineBase be){
        var tank=be instanceof BlockEntityBarrel b ? b.tank : ((BlockEntityMachineFluidTank)be).tank;
        if(tank.isStrict() || tank.getFill()!=0 || !be.getItem(0).isEmpty() || !(be.getLevel() instanceof ServerLevel world)) return;
        var pos=be.getBlockPos();
        Fluid chosen=null;
        var input=be.getItem(2);
        if(input.is(ModItems.INF_WATER.get()) || input.is(ModItems.INF_WATER_MK2.get())){
            chosen=NTMFluids.WATER;
        }else if(!input.isEmpty()){
            var row=FluidContainerRows.full(input);
            chosen=row!=null ? row.fluid().get() : FluidUtil.getFluidContained(input).map(f->f.getFluid()).orElse(null);
        }
        if(!valid(chosen)){
            if(Math.floorMod(world.getGameTime()+pos.asLong(),20)!=0) return;
            var cells=new HashSet<BlockPos>();
            cells.add(pos);
            if(be instanceof BlockEntityMachineFluidTank || be instanceof BlockEntityMachineBigAssTank)
                cells.addAll(MultiblockSurface.rigidStructureBlocks(world,pos));
            for(var cell:cells) for(var face:Direction.values()){
                var p=cell.relative(face);
                if(cells.contains(p) || !world.hasChunkAt(p)) continue;
                var pipe=FluidPipeGraph.dataAt(world,p.asLong());
                if(pipe==null || !valid(pipe.fluid())) continue;
                if(valid(chosen) && pipe.fluid()!=chosen) return;
                chosen=pipe.fluid();
            }
        }
        if(valid(chosen) && chosen!=tank.getTankType()){
            tank.setTankType(chosen);
            if(be instanceof BlockEntityBarrel barrel) barrel.refreshConnectors();
            be.setChanged();
            world.invalidateCapabilities(pos);
            world.sendBlockUpdated(pos,be.getBlockState(),be.getBlockState(),2);
        }
    }
}
