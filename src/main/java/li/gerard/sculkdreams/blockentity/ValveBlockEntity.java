package li.gerard.sculkdreams.blockentity;

import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib2.syncdata.annotation.RPCMethod;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;
import li.gerard.sculkdreams.block.ValveBlock;
import li.gerard.sculkdreams.composition.CompositionReadout;
import li.gerard.sculkdreams.network.Node;
import li.gerard.sculkdreams.network.NodeView;
import li.gerard.sculkdreams.network.ValveNode;
import li.gerard.sculkdreams.registry.ModBlockEntities;
import li.gerard.sculkdreams.ui.Screens;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class ValveBlockEntity extends ManagedBlockEntity implements NodeView {
    public static final String SET_INVERTED = "setInverted";

    @DescSynced
    private float opening;
    @DescSynced
    private float flow;

    public ValveBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.VALVE.get(), pos, state);
    }

    public float opening() {
        return opening;
    }

    public float flow() {
        return flow;
    }

    public boolean isInverted() {
        return getBlockState().getValue(ValveBlock.INVERTED);
    }

    public void requestInverted(boolean inverted) {
        rpcToServer(SET_INVERTED, inverted);
    }

    @RPCMethod
    public void setInverted(RPCSender sender, boolean inverted) {
        if (sender.isServer() || level == null) {
            return;
        }
        BlockState state = getBlockState();
        if (state.getValue(ValveBlock.INVERTED) != inverted) {
            level.setBlock(worldPosition, state.setValue(ValveBlock.INVERTED, inverted), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void show(Node node) {
        if (node instanceof ValveNode valve) {
            opening = CompositionReadout.round(valve.opening());
            flow = CompositionReadout.round(valve.throughput());
        }
    }

    @Override
    public ModularUI createUI(BlockUIMenuType.BlockUIHolder holder) {
        return Screens.valve(this, holder);
    }
}
