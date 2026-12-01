package li.gerard.sculkdreams.block;

import li.gerard.sculkdreams.blockentity.TankBlockEntity;
import li.gerard.sculkdreams.network.Node;
import li.gerard.sculkdreams.network.NodeView;
import li.gerard.sculkdreams.network.TankNode;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class TankBlock extends BaseNetworkBlock implements DeviceBlock, EntityBlock, MachineUi {
    public TankBlock(Properties properties) {
        super(properties);
    }

    @Override
    public Node createNode(ServerLevel level, BlockPos pos, BlockState state) {
        TankNode node = new TankNode(pos.asLong());
        if (level.getBlockEntity(pos) instanceof NodeView view) {
            node.setView(view);
        }
        return node;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TankBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return MachineUi.open(level, pos, player);
    }
}
