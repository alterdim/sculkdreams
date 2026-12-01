package li.gerard.sculkdreams.fluid;

import li.gerard.sculkdreams.blockentity.PortBlockEntity;
import li.gerard.sculkdreams.composition.Composition;
import li.gerard.sculkdreams.data.WaterData;
import li.gerard.sculkdreams.network.NetworkManager;
import li.gerard.sculkdreams.network.PortNode;
import li.gerard.sculkdreams.registry.ModFluids;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.Optional;

public final class PortFluidHandler implements ResourceHandler<FluidResource> {
    private final ServerLevel level;
    private final PortBlockEntity port;
    private final Journal journal = new Journal();

    public PortFluidHandler(ServerLevel level, PortBlockEntity port) {
        this.level = level;
        this.port = port;
    }

    private PortNode node() {
        return NetworkManager.get(level).nodeAt(port.getBlockPos()) instanceof PortNode node ? node : null;
    }

    private Optional<Composition> compositionOf(FluidResource resource) {
        Fluid fluid = resource.getFluid();
        if (!port.passesFilter(BuiltInRegistries.FLUID.getKey(fluid))) {
            return Optional.empty();
        }
        if (fluid == ModFluids.PROCESS_WATER.get()) {
            return Optional.of(ProcessWater.compositionOf(resource.toStack(1)));
        }
        return fluid == Fluids.WATER ? WaterData.vanillaWater() : Optional.empty();
    }

    private static FluidResource resourceOf(PortNode node) {
        return FluidResource.of(ProcessWater.quantisedStack(1, node.contents().composition().toComposition()));
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public FluidResource getResource(int index) {
        PortNode node = node();
        return node == null || getAmountAsLong(index) <= 0 ? FluidResource.EMPTY : resourceOf(node);
    }

    @Override
    public long getAmountAsLong(int index) {
        PortNode node = node();
        return node == null ? 0 : (long) Math.floor(node.volume());
    }

    @Override
    public long getCapacityAsLong(int index, FluidResource resource) {
        PortNode node = node();
        return node == null ? 0 : (long) Math.floor(node.capacity());
    }

    @Override
    public boolean isValid(int index, FluidResource resource) {
        return compositionOf(resource).isPresent();
    }

    @Override
    public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        PortNode node = node();
        if (node == null || amount <= 0 || !port.direction().acceptsFromOutside()) {
            return 0;
        }
        Optional<Composition> composition = compositionOf(resource);
        if (composition.isEmpty()) {
            return 0;
        }
        int accepted = (int) Math.min(amount, Math.floor(Math.max(node.capacity() - node.volume(), 0.0)));
        if (accepted > 0) {
            journal.updateSnapshots(transaction);
            node.contents().add(accepted, composition.get());
        }
        return accepted;
    }

    @Override
    public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        PortNode node = node();
        if (node == null || amount <= 0 || !port.direction().givesToOutside() || !resource.equals(getResource(index))) {
            return 0;
        }
        int extracted = (int) Math.min(amount, Math.floor(node.volume()));
        if (extracted > 0) {
            journal.updateSnapshots(transaction);
            node.contents().remove(extracted);
        }
        return extracted;
    }

    private record Snapshot(double volume, Composition composition) {
    }

    private final class Journal extends SnapshotJournal<Snapshot> {
        @Override
        protected Snapshot createSnapshot() {
            PortNode node = node();
            return node == null ? new Snapshot(0.0, Composition.PURE) : new Snapshot(node.volume(), node.composition());
        }

        @Override
        protected void revertToSnapshot(Snapshot snapshot) {
            PortNode node = node();
            if (node != null) {
                node.setContents(snapshot.volume(), snapshot.composition());
            }
        }

        @Override
        protected void onRootCommit(Snapshot originalState) {
            NetworkManager.get(level).setDirty();
        }
    }
}
