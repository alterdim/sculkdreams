package li.gerard.sculkdreams.blockentity;

import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.syncdata.annotation.DescSynced;
import li.gerard.sculkdreams.composition.CompositionReadout;
import li.gerard.sculkdreams.network.Node;
import li.gerard.sculkdreams.network.NodeView;
import li.gerard.sculkdreams.network.PumpNode;
import li.gerard.sculkdreams.registry.ModBlockEntities;
import li.gerard.sculkdreams.ui.Screens;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public class PumpBlockEntity extends ManagedBlockEntity implements NodeView {
    @DescSynced
    private float configuredRate;
    @DescSynced
    private float movedLastStep;

    public PumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PUMP.get(), pos, state);
    }

    public float configuredRate() {
        return configuredRate;
    }

    public float movedLastStep() {
        return movedLastStep;
    }

    @Override
    public void show(Node node) {
        if (node instanceof PumpNode pump) {
            configuredRate = CompositionReadout.round(pump.configuredRate());
            movedLastStep = CompositionReadout.round(pump.movedThisStep());
        }
    }

    @Override
    public ModularUI createUI(BlockUIMenuType.BlockUIHolder holder) {
        return Screens.pump(this, holder);
    }
}
