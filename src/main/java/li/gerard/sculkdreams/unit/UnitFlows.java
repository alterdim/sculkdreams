package li.gerard.sculkdreams.unit;

import li.gerard.sculkdreams.composition.CompositionBuffer;
import li.gerard.sculkdreams.network.Parcel;

public interface UnitFlows {
    Parcel entered(PortRole role);

    void emit(PortRole role, double volume, CompositionBuffer composition);
}
