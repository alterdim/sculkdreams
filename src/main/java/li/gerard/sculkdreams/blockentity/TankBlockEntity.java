package li.gerard.sculkdreams.blockentity;

import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.syncdata.annotation.DescSynced;
import li.gerard.sculkdreams.composition.CompositionReadout;
import li.gerard.sculkdreams.network.Node;
import li.gerard.sculkdreams.network.NodeView;
import li.gerard.sculkdreams.network.StorageNode;
import li.gerard.sculkdreams.registry.ModBlockEntities;
import li.gerard.sculkdreams.ui.Screens;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class TankBlockEntity extends ManagedBlockEntity implements NodeView {
    @DescSynced
    private float fill;
    @DescSynced
    private float volume;
    @DescSynced
    private float[] readout = CompositionReadout.empty();

    public TankBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TANK.get(), pos, state);
    }

    public float fill() {
        return fill;
    }

    public float volume() {
        return volume;
    }

    public float[] readout() {
        return readout;
    }

    @Override
    public void show(Node node) {
        if (node instanceof StorageNode storage) {
            fill = CompositionReadout.round(storage.capacity() > 0.0 ? storage.volume() / storage.capacity() : 0.0);
            volume = CompositionReadout.round(storage.volume());
            readout = CompositionReadout.refreshed(readout, storage.contents().composition(), storage.volume() > 0.0);
        }
    }

    @Override
    public ModularUI createUI(BlockUIMenuType.BlockUIHolder holder) {
        return Screens.tank(this, holder);
    }
}
