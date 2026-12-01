package li.gerard.sculkdreams.blockentity;

import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib2.syncdata.annotation.RPCMethod;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;
import li.gerard.sculkdreams.block.InstrumentBlock;
import li.gerard.sculkdreams.composition.CompositionReadout;
import li.gerard.sculkdreams.network.InstrumentProbe;
import li.gerard.sculkdreams.network.NetworkManager;
import li.gerard.sculkdreams.network.Quantity;
import li.gerard.sculkdreams.registry.ModBlockEntities;
import li.gerard.sculkdreams.ui.Screens;
import li.gerard.sculkdreams.unit.UnitManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

public class InstrumentBlockEntity extends ManagedBlockEntity implements InstrumentProbe {
    public static final String CYCLE_QUANTITY = "cycleQuantity";
    public static final String SET_RANGE = "setRange";
    public static final int FULL_SIGNAL = 15;

    @Persisted
    @DescSynced
    private String quantityId = Quantity.FLOW.id();
    @Persisted
    @DescSynced
    private float rangeMin;
    @Persisted
    @DescSynced
    private float rangeMax = 1.0F;
    @DescSynced
    private float value;
    @DescSynced
    private int output;

    private Quantity quantity = Quantity.FLOW;

    public InstrumentBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.INSTRUMENT.get(), pos, state);
    }

    public String quantityId() {
        return quantityId;
    }

    public float rangeMin() {
        return rangeMin;
    }

    public float rangeMax() {
        return rangeMax;
    }

    public float value() {
        return value;
    }

    public int output() {
        return output;
    }

    public void configure(Quantity newQuantity, float newMin, float newMax) {
        quantity = newQuantity;
        quantityId = newQuantity.id();
        rangeMin = newMin;
        rangeMax = newMax;
        setChanged();
    }

    public static int outputFor(double measured, double min, double max) {
        if (Double.isNaN(measured) || max == min) {
            return 0;
        }
        double position = Math.clamp((measured - min) / (max - min), 0.0, 1.0);
        return (int) Math.round(FULL_SIGNAL * position);
    }

    @RPCMethod
    public void cycleQuantity(RPCSender sender) {
        if (sender.isServer() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        List<Quantity> choices = new ArrayList<>(Quantity.fixedChoices());
        BlockPos controller = UnitManager.get(serverLevel).controllerOf(targetPos());
        if (controller != null && serverLevel.getBlockEntity(controller) instanceof UnitControllerBlockEntity unit) {
            for (String name : unit.runtime().valueNames()) {
                choices.add(Quantity.unitValue(name));
            }
        }
        int current = choices.indexOf(quantity());
        configure(choices.get((current + 1) % choices.size()), rangeMin, rangeMax);
    }

    @RPCMethod
    public void setRange(RPCSender sender, float newMin, float newMax) {
        if (!sender.isServer() && Float.isFinite(newMin) && Float.isFinite(newMax)) {
            configure(quantity(), newMin, newMax);
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel) {
            NetworkManager.get(serverLevel).addProbe(this);
        }
    }

    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel serverLevel) {
            NetworkManager.get(serverLevel).removeProbe(this);
        }
        super.setRemoved();
    }

    @Override
    public BlockPos targetPos() {
        return worldPosition.relative(getBlockState().getValue(InstrumentBlock.FACING));
    }

    @Override
    public Quantity quantity() {
        if (!quantity.id().equals(quantityId)) {
            quantity = Quantity.parse(quantityId);
        }
        return quantity;
    }

    @Override
    public void accept(double measured) {
        value = Double.isNaN(measured) ? 0.0F : CompositionReadout.round(measured);
        int newOutput = outputFor(measured, rangeMin, rangeMax);
        if (newOutput != output) {
            output = newOutput;
            if (level != null) {
                level.setBlock(worldPosition, getBlockState().setValue(InstrumentBlock.POWER, newOutput), Block.UPDATE_ALL);
            }
        }
    }

    @Override
    public ModularUI createUI(BlockUIMenuType.BlockUIHolder holder) {
        return Screens.instrument(this, holder);
    }
}
