package li.gerard.sculkdreams.network;

import net.minecraft.core.BlockPos;

public interface InstrumentProbe {
    BlockPos targetPos();

    Quantity quantity();

    void accept(double value);
}
