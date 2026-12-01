package li.gerard.sculkdreams.blockentity;

import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import li.gerard.sculkdreams.composition.CompositionReadout;
import li.gerard.sculkdreams.network.NetworkManager;
import li.gerard.sculkdreams.registry.ModBlockEntities;
import li.gerard.sculkdreams.ui.Screens;
import li.gerard.sculkdreams.unit.UnitDefinitions;
import li.gerard.sculkdreams.unit.UnitManager;
import li.gerard.sculkdreams.unit.UnitRecord;
import li.gerard.sculkdreams.unit.UnitRuntime;
import li.gerard.sculkdreams.unit.UnitState;
import li.gerard.sculkdreams.unit.UnitStatus;
import li.gerard.sculkdreams.unit.UnitTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;

import java.util.Arrays;
import java.util.List;

public class UnitControllerBlockEntity extends ManagedBlockEntity {
    public static final int MODULE_SLOTS = 3;
    public static final int CORE_MODULE_SLOT = 0;

    private static final int REFRESH_INTERVAL_TICKS = 20;

    @Persisted(subPersisted = true)
    private final ItemStacksResourceHandler modules = new ItemStacksResourceHandler(MODULE_SLOTS);
    @Persisted(subPersisted = true)
    private final UnitState unitState = new UnitState();
    @DescSynced
    private UnitStatus status = UnitStatus.UNFORMED;
    @DescSynced
    private String[] gaugeNames = new String[0];
    @DescSynced
    private float[] gaugeValues = new float[0];
    @DescSynced
    private float[] lastInput = CompositionReadout.empty();
    @DescSynced
    private float[] lastOutput = CompositionReadout.empty();

    private final UnitRuntime runtime;
    private Item installedCoreModule;
    private int definitionGeneration = -1;
    private boolean needsRefresh = true;

    public UnitControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.UNIT_CONTROLLER.get(), pos, state);
        this.runtime = new UnitRuntime(pos, unitState);
    }

    public UnitRuntime runtime() {
        return runtime;
    }

    public ItemStacksResourceHandler modules() {
        return modules;
    }

    public UnitStatus status() {
        return status;
    }

    public String[] gaugeNames() {
        return gaugeNames;
    }

    public float gaugeValue(int index) {
        return index < gaugeValues.length ? gaugeValues[index] : 0.0F;
    }

    public float[] lastInput() {
        return lastInput;
    }

    public float[] lastOutput() {
        return lastOutput;
    }

    public void onFormedChanged() {
        needsRefresh = true;
        if (level instanceof ServerLevel serverLevel) {
            refresh(serverLevel);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, UnitControllerBlockEntity controller) {
        if (level instanceof ServerLevel serverLevel
                && (controller.needsRefresh || Math.floorMod(level.getGameTime() + pos.asLong(), REFRESH_INTERVAL_TICKS) == 0)) {
            controller.refresh(serverLevel);
        }
    }

    public void refresh(ServerLevel serverLevel) {
        needsRefresh = false;
        UnitManager units = UnitManager.get(serverLevel);
        UnitRecord record = units.recordOf(worldPosition);
        boolean formed = record != null;
        boolean formedChanged = formed != runtime.isFormed();
        runtime.setFormed(formed, formed ? record.interiorVolume() : 0);
        runtime.setPaused(formed && !units.allChunksLoaded(serverLevel, record));

        ItemStack coreModule = modules.getResource(CORE_MODULE_SLOT).toStack(1);
        Item coreItem = modules.getAmountAsLong(CORE_MODULE_SLOT) > 0 ? coreModule.getItem() : null;
        boolean unitChanged = coreItem != installedCoreModule || definitionGeneration != UnitDefinitions.generation() || formedChanged;
        if (unitChanged) {
            installedCoreModule = coreItem;
            definitionGeneration = UnitDefinitions.generation();
            runtime.setUnit(coreItem == null || !formed ? null
                    : UnitTypes.create(coreModule, unitState, runtime.interiorVolume()).orElse(null));
            if (record != null) {
                NetworkManager networks = NetworkManager.get(serverLevel);
                for (BlockPos port : record.ports()) {
                    networks.markChanged(port);
                }
            }
        }
        publish();
        if (unitChanged || runtime.isOperational()) {
            setChanged();
        }
    }

    private void publish() {
        status = !runtime.isFormed() ? UnitStatus.UNFORMED
                : runtime.isPaused() ? UnitStatus.PAUSED
                : runtime.unit() == null ? UnitStatus.NO_CORE_MODULE
                : UnitStatus.RUNNING;
        List<String> names = runtime.valueNames();
        if (names.size() != gaugeNames.length || !names.equals(Arrays.asList(gaugeNames))) {
            gaugeNames = names.toArray(String[]::new);
        }
        float[] values = new float[names.size()];
        for (int index = 0; index < values.length; index++) {
            double value = runtime.value(names.get(index));
            values[index] = Double.isNaN(value) ? 0.0F : CompositionReadout.round(value);
        }
        if (!Arrays.equals(values, gaugeValues)) {
            gaugeValues = values;
        }
        lastInput = CompositionReadout.refreshed(lastInput, runtime.lastInput().composition(), !runtime.lastInput().isEmpty());
        lastOutput = CompositionReadout.refreshed(lastOutput, runtime.lastOutput().composition(), !runtime.lastOutput().isEmpty());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        needsRefresh = true;
    }

    @Override
    public ModularUI createUI(BlockUIMenuType.BlockUIHolder holder) {
        return Screens.unit(this, holder);
    }
}
