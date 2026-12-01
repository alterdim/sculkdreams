package li.gerard.sculkdreams.block;

import li.gerard.sculkdreams.network.Node;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public interface DeviceBlock extends NetworkBlock {
    Node createNode(ServerLevel level, BlockPos pos, BlockState state);

    default List<BlockPos> linkedPositions(ServerLevel level, BlockPos pos, BlockState state) {
        return List.of();
    }
}
