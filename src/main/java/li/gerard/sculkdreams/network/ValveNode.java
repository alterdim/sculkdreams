package li.gerard.sculkdreams.network;

import li.gerard.sculkdreams.block.ValveBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class ValveNode extends Node {
    private static final double FULL_SIGNAL = 15.0;

    private double opening;

    public ValveNode(long position, BlockState state) {
        super(position);
        readState(state);
    }

    public double opening() {
        return opening;
    }

    @Override
    boolean readState(BlockState state) {
        double signal = state.getValue(ValveBlock.POWER) / FULL_SIGNAL;
        opening = state.getValue(ValveBlock.INVERTED) ? 1.0 - signal : signal;
        return true;
    }

    @Override
    boolean isOpen() {
        return opening > 0.0;
    }

    @Override
    double splitWeight() {
        return opening;
    }
}
