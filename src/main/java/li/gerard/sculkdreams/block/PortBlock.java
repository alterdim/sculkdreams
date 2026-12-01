package li.gerard.sculkdreams.block;

import li.gerard.sculkdreams.blockentity.PortBlockEntity;
import li.gerard.sculkdreams.blockentity.PortMode;
import li.gerard.sculkdreams.blockentity.UnitControllerBlockEntity;
import li.gerard.sculkdreams.network.InertNode;
import li.gerard.sculkdreams.network.Node;
import li.gerard.sculkdreams.network.PortNode;
import li.gerard.sculkdreams.network.UnitPortNode;
import li.gerard.sculkdreams.unit.UnitManager;
import li.gerard.sculkdreams.unit.UnitRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

public class PortBlock extends BaseNetworkBlock implements DeviceBlock, EntityBlock, MachineUi, UnitShellBlock {
    public PortBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FORMED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED);
    }

    @Override
    public Node createNode(ServerLevel level, BlockPos pos, BlockState state) {
        if (!(level.getBlockEntity(pos) instanceof PortBlockEntity port) || port.mode() != PortMode.FLUID) {
            return new InertNode(pos.asLong());
        }
        BlockPos controller = UnitManager.get(level).controllerOf(pos);
        if (controller == null) {
            PortNode node = new PortNode(pos.asLong(), port.direction().acceptsFromOutside(), port.direction().givesToOutside());
            node.setView(port);
            return node;
        }
        if (level.isLoaded(controller) && level.getBlockEntity(controller) instanceof UnitControllerBlockEntity unit) {
            return new UnitPortNode(pos.asLong(), port.role(), unit.runtime());
        }
        return new InertNode(pos.asLong());
    }

    @Override
    public List<BlockPos> linkedPositions(ServerLevel level, BlockPos pos, BlockState state) {
        UnitRecord record = UnitManager.get(level).recordContaining(pos);
        if (record == null) {
            return List.of();
        }
        List<BlockPos> others = new ArrayList<>(record.ports());
        others.remove(pos);
        return others;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        UnitManager.get(level).unformAt(level, pos);
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PortBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return MachineUi.open(level, pos, player);
    }
}
