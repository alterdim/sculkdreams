package li.gerard.sculkdreams.network;

import li.gerard.sculkdreams.block.PumpBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public final class PumpNode extends Node {
    private static final double FULL_SIGNAL = 15.0;

    private final Direction facing;
    private double signal;
    int inlet = -1;
    int outlet = -1;
    FlowTree upstream;
    FlowTree downstream;
    double plannedFlow;
    private double movedThisStep;
    private double configuredRate;
    final Parcel carried = new Parcel();

    public PumpNode(long position, BlockState state) {
        super(position);
        this.facing = state.getValue(PumpBlock.FACING);
        readState(state);
    }

    public Direction facing() {
        return facing;
    }

    public double rate(NetworkSettings settings) {
        return settings.pumpRate() * signal;
    }

    public double configuredRate() {
        return configuredRate;
    }

    public double movedThisStep() {
        return movedThisStep;
    }

    void setMovedThisStep(double volume) {
        movedThisStep = volume;
    }

    @Override
    void beginStep(NetworkSettings settings) {
        super.beginStep(settings);
        plannedFlow = 0.0;
        movedThisStep = 0.0;
        configuredRate = rate(settings);
        carried.clear();
    }

    @Override
    boolean readState(BlockState state) {
        signal = state.getValue(PumpBlock.POWER) / FULL_SIGNAL;
        return state.getValue(PumpBlock.FACING) == facing;
    }
}
