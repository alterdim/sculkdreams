package li.gerard.sculkdreams.unit;

import li.gerard.sculkdreams.composition.CompositionBuffer;
import li.gerard.sculkdreams.network.Parcel;
import li.gerard.sculkdreams.network.Quantity;
import net.minecraft.core.BlockPos;

import java.util.List;

public final class UnitRuntime implements UnitFlows {
    private final BlockPos controllerPos;
    private final UnitState state;
    private final Parcel[] inputs = new Parcel[PortRole.VALUES.length];
    private final Parcel[] outputs = new Parcel[PortRole.VALUES.length];
    private final Parcel lastInput = new Parcel();
    private final Parcel lastOutput = new Parcel();
    private final Parcel stepInput = new Parcel();
    private final Parcel stepOutput = new Parcel();
    private ProcessUnit unit;
    private boolean formed;
    private boolean paused;
    private int interiorVolume;

    public UnitRuntime(BlockPos controllerPos, UnitState state) {
        this.controllerPos = controllerPos;
        this.state = state;
        for (PortRole role : PortRole.VALUES) {
            inputs[role.ordinal()] = new Parcel();
            outputs[role.ordinal()] = new Parcel();
        }
    }

    public BlockPos controllerPos() {
        return controllerPos;
    }

    public UnitState state() {
        return state;
    }

    public ProcessUnit unit() {
        return unit;
    }

    public void setUnit(ProcessUnit newUnit) {
        unit = newUnit;
    }

    public boolean isFormed() {
        return formed;
    }

    public int interiorVolume() {
        return interiorVolume;
    }

    public void setFormed(boolean nowFormed, int newInteriorVolume) {
        formed = nowFormed;
        interiorVolume = newInteriorVolume;
    }

    public boolean isPaused() {
        return paused;
    }

    public void setPaused(boolean nowPaused) {
        paused = nowPaused;
    }

    public boolean isOperational() {
        return formed && !paused && unit != null;
    }

    public double flowCap(PortRole entryRole) {
        return isOperational() ? unit.flowCap(entryRole) : 0.0;
    }

    public List<String> valueNames() {
        return unit == null ? List.of() : unit.valueNames();
    }

    public double value(String name) {
        return unit == null ? Double.NaN : unit.value(name);
    }

    public double read(Quantity quantity) {
        return quantity.kind() == Quantity.Kind.UNIT ? value(quantity.name()) : Double.NaN;
    }

    public Parcel lastInput() {
        return lastInput;
    }

    public Parcel lastOutput() {
        return lastOutput;
    }

    public void accept(PortRole role, Parcel parcel) {
        inputs[role.ordinal()].add(parcel);
    }

    public void release(PortRole role, double limit, Parcel into) {
        Parcel buffered = outputs[role.ordinal()];
        double released = buffered.remove(limit);
        into.set(released, buffered.composition());
    }

    public void operate() {
        if (!isOperational()) {
            return;
        }
        stepInput.clear();
        stepOutput.clear();
        for (Parcel input : inputs) {
            stepInput.add(input);
        }
        unit.process(this);
        for (Parcel input : inputs) {
            input.clear();
        }
        if (!stepInput.isEmpty()) {
            lastInput.set(stepInput.volume(), stepInput.composition());
        }
        if (!stepOutput.isEmpty()) {
            lastOutput.set(stepOutput.volume(), stepOutput.composition());
        }
    }

    @Override
    public Parcel entered(PortRole role) {
        return inputs[role.ordinal()];
    }

    @Override
    public void emit(PortRole role, double volume, CompositionBuffer composition) {
        outputs[role.ordinal()].add(volume, composition);
        stepOutput.add(volume, composition);
    }
}
