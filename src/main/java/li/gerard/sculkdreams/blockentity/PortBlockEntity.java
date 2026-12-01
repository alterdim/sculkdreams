package li.gerard.sculkdreams.blockentity;

import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.syncdata.annotation.DescSynced;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;
import com.lowdragmc.lowdraglib2.syncdata.annotation.RPCMethod;
import com.lowdragmc.lowdraglib2.syncdata.rpc.RPCSender;
import li.gerard.sculkdreams.block.UnitShellBlock;
import li.gerard.sculkdreams.composition.CompositionReadout;
import li.gerard.sculkdreams.fluid.PortFluidHandler;
import li.gerard.sculkdreams.network.NetworkManager;
import li.gerard.sculkdreams.network.Node;
import li.gerard.sculkdreams.network.NodeView;
import li.gerard.sculkdreams.network.StorageNode;
import li.gerard.sculkdreams.registry.ModBlockEntities;
import li.gerard.sculkdreams.ui.Screens;
import li.gerard.sculkdreams.unit.PortRole;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

public class PortBlockEntity extends ManagedBlockEntity implements NodeView {
    public static final String CYCLE_MODE = "cycleMode";
    public static final String CYCLE_DIRECTION = "cycleDirection";
    public static final String CYCLE_ROLE = "cycleRole";
    public static final String SET_FILTER = "setFilter";

    @Persisted
    @DescSynced
    private PortMode mode = PortMode.FLUID;
    @Persisted
    @DescSynced
    private PortDirection direction = PortDirection.BOTH;
    @Persisted
    @DescSynced
    private PortRole role = PortRole.IN;
    @Persisted
    @DescSynced
    private String filter = "";
    @DescSynced
    private float fill;
    @DescSynced
    private float[] readout = CompositionReadout.empty();

    private PortFluidHandler fluidHandler;

    public PortBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PORT.get(), pos, state);
    }

    public PortMode mode() {
        return mode;
    }

    public PortDirection direction() {
        return direction;
    }

    public PortRole role() {
        return role;
    }

    public String filter() {
        return filter;
    }

    public float fill() {
        return fill;
    }

    public float[] readout() {
        return readout;
    }

    public boolean isOnFormedUnit() {
        return getBlockState().getValue(UnitShellBlock.FORMED);
    }

    public boolean passesFilter(Identifier resourceId) {
        return filter.isEmpty() || filter.equals(resourceId.toString());
    }

    public PortFluidHandler fluidHandler(ServerLevel serverLevel) {
        if (fluidHandler == null) {
            fluidHandler = new PortFluidHandler(serverLevel, this);
        }
        return fluidHandler;
    }

    public void configure(PortMode newMode, PortDirection newDirection, PortRole newRole) {
        mode = newMode;
        direction = newDirection;
        role = newRole;
        onConfigurationChanged();
    }

    @RPCMethod
    public void cycleMode(RPCSender sender) {
        if (!sender.isServer()) {
            configure(mode.next(), direction, role);
        }
    }

    @RPCMethod
    public void cycleDirection(RPCSender sender) {
        if (!sender.isServer()) {
            configure(mode, direction.next(), role);
        }
    }

    @RPCMethod
    public void cycleRole(RPCSender sender) {
        if (!sender.isServer()) {
            configure(mode, direction, role.next());
        }
    }

    @RPCMethod
    public void setFilter(RPCSender sender, String newFilter) {
        if (!sender.isServer() && (newFilter.isEmpty() || Identifier.tryParse(newFilter) != null)) {
            filter = newFilter;
            setChanged();
        }
    }

    private void onConfigurationChanged() {
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            NetworkManager.get(serverLevel).markChanged(worldPosition);
            serverLevel.invalidateCapabilities(worldPosition);
        }
    }

    @Override
    public void show(Node node) {
        if (node instanceof StorageNode storage) {
            fill = CompositionReadout.round(storage.capacity() > 0.0 ? storage.volume() / storage.capacity() : 0.0);
            readout = CompositionReadout.refreshed(readout, storage.contents().composition(), storage.volume() > 0.0);
        }
    }

    @Override
    public ModularUI createUI(BlockUIMenuType.BlockUIHolder holder) {
        return Screens.port(this, holder);
    }
}
