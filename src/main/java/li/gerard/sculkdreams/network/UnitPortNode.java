package li.gerard.sculkdreams.network;

import li.gerard.sculkdreams.unit.PortRole;
import li.gerard.sculkdreams.unit.UnitRuntime;

public final class UnitPortNode extends Node {
    private final PortRole role;
    private final UnitRuntime unit;

    public UnitPortNode(long position, PortRole role, UnitRuntime unit) {
        super(position);
        this.role = role;
        this.unit = unit;
    }

    public PortRole role() {
        return role;
    }

    public UnitRuntime unit() {
        return unit;
    }

    @Override
    public double read(Quantity quantity) {
        return quantity.kind() == Quantity.Kind.UNIT ? unit.read(quantity) : super.read(quantity);
    }
}
