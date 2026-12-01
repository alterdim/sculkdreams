package li.gerard.sculkdreams.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class RedstoneSignal {
    public static final IntegerProperty POWER = BlockStateProperties.POWER;

    private RedstoneSignal() {
    }

    public static void sync(ServerLevel level, BlockPos pos, BlockState state) {
        int signal = level.getBestNeighborSignal(pos);
        if (state.getValue(POWER) != signal) {
            level.setBlock(pos, state.setValue(POWER, signal), Block.UPDATE_CLIENTS);
        }
    }
}
