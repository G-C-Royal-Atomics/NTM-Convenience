package dev.ntmc;
import com.hbm.blocks.turret.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
public final class Turrets {
    public static final IntegerProperty MOUNT=IntegerProperty.create("ntmc_mount",0,1);
    public static boolean supports(Block b){return b instanceof TurretBaseNT || b instanceof TurretBaseArtillery || b instanceof TurretSentry;}
    public static boolean down(BlockState state){return state.hasProperty(MOUNT)&&state.getValue(MOUNT)==1;}
    public static int height(BlockState state){return state.getBlock() instanceof TurretBaseArtillery?2:1;}
}
