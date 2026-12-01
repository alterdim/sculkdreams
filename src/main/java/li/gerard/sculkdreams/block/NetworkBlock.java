package li.gerard.sculkdreams.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public interface NetworkBlock {
    boolean connectsOn(BlockState state, Direction side);
}
