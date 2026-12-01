package li.gerard.sculkdreams.block;

import li.gerard.sculkdreams.network.DrainNode;
import li.gerard.sculkdreams.network.Node;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public class DrainBlock extends BaseNetworkBlock implements DeviceBlock {
    public DrainBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Node createNode(ServerLevel level, BlockPos pos, BlockState state) {
        return new DrainNode(pos.asLong());
    }
}
