package li.gerard.sculkdreams.block;

import li.gerard.sculkdreams.network.IntakeNode;
import li.gerard.sculkdreams.network.NetworkManager;
import li.gerard.sculkdreams.network.Node;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.redstone.Orientation;
import org.jspecify.annotations.Nullable;

public class IntakeBlock extends BaseNetworkBlock implements DeviceBlock {
    private static final Direction[] DIRECTIONS = Direction.values();

    public IntakeBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Node createNode(ServerLevel level, BlockPos pos, BlockState state) {
        return new IntakeNode(pos.asLong(), level.getBiome(pos), touchesWaterSource(level, pos));
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, @Nullable Orientation orientation, boolean movedByPiston) {
        if (level instanceof ServerLevel serverLevel
                && NetworkManager.get(serverLevel).nodeAt(pos) instanceof IntakeNode intake) {
            intake.setTouchingWater(touchesWaterSource(serverLevel, pos));
        }
    }

    public static boolean touchesWaterSource(ServerLevel level, BlockPos pos) {
        BlockPos.MutableBlockPos neighbour = new BlockPos.MutableBlockPos();
        for (Direction direction : DIRECTIONS) {
            neighbour.setWithOffset(pos, direction);
            if (level.isLoaded(neighbour) && level.getFluidState(neighbour).isSourceOfType(Fluids.WATER)) {
                return true;
            }
        }
        return false;
    }
}
