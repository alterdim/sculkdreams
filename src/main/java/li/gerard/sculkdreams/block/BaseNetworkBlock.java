package li.gerard.sculkdreams.block;

import li.gerard.sculkdreams.network.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public abstract class BaseNetworkBlock extends Block implements NetworkBlock {
    protected BaseNetworkBlock(Properties properties) {
        super(properties);
    }

    @Override
    public boolean connectsOn(BlockState state, Direction side) {
        return true;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (oldState.is(this)) {
            NetworkManager.get(serverLevel).refreshDevice(pos, state);
        } else {
            NetworkManager.get(serverLevel).markChanged(pos);
            onAdded(state, serverLevel, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        NetworkManager.get(level).markChanged(pos);
    }

    protected void onAdded(BlockState state, ServerLevel level, BlockPos pos) {
    }
}
