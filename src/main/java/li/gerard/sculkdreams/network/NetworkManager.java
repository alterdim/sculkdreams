package li.gerard.sculkdreams.network;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.block.NetworkBlock;
import li.gerard.sculkdreams.data.WaterData;
import li.gerard.sculkdreams.unit.UnitManager;
import li.gerard.sculkdreams.unit.UnitRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class NetworkManager extends SavedData {
    public static final int STEP_INTERVAL_TICKS = 20;

    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int SECTION_SIZE = 16;

    public static final Codec<NetworkManager> CODEC = StoredFluid.CODEC.listOf().fieldOf("contents").codec()
            .xmap(NetworkManager::new, NetworkManager::snapshot);
    public static final SavedDataType<NetworkManager> TYPE = new SavedDataType<>(
            SculkDreams.id("fluid_networks"), NetworkManager::new, CODEC);

    private final List<FluidNetwork> networks = new ArrayList<>();
    private final Long2ObjectOpenHashMap<FluidNetwork> networkByPosition = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<Set<FluidNetwork>> networksByChunk = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<Set<FluidNetwork>> networksAwaitingChunk = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<StoredFluid> dormantContents = new Long2ObjectOpenHashMap<>();
    private final LongLinkedOpenHashSet changedPositions = new LongLinkedOpenHashSet();
    private final Set<InstrumentProbe> probes = new LinkedHashSet<>();
    private boolean probesNeedAttaching;
    private int nextNetworkId;

    public NetworkManager() {
    }

    private NetworkManager(List<StoredFluid> contents) {
        restore(contents);
    }

    public static NetworkManager get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public FluidNetwork networkAt(BlockPos pos) {
        return networkByPosition.get(pos.asLong());
    }

    public Node nodeAt(BlockPos pos) {
        FluidNetwork network = networkByPosition.get(pos.asLong());
        return network == null ? null : network.nodeAt(pos.asLong());
    }

    public int networkCount() {
        return networks.size();
    }

    public void markChanged(BlockPos pos) {
        changedPositions.add(pos.asLong());
    }

    public void refreshDevice(BlockPos pos, BlockState state) {
        Node node = nodeAt(pos);
        if (node != null && node.position() == pos.asLong() && !node.readState(state)) {
            markChanged(pos);
        }
    }

    public void addProbe(InstrumentProbe probe) {
        probes.add(probe);
        probesNeedAttaching = true;
    }

    public void removeProbe(InstrumentProbe probe) {
        probes.remove(probe);
        probesNeedAttaching = true;
    }

    public void tick(ServerLevel level) {
        Optional<NetworkSettings> settings = WaterData.networkSettings();
        if (settings.isEmpty()) {
            return;
        }
        if (!changedPositions.isEmpty()) {
            rebuildChanged(level, settings.get());
        }
        if (probesNeedAttaching) {
            attachProbes(level);
        }
        long gameTime = level.getGameTime();
        boolean moved = false;
        for (int index = 0; index < networks.size(); index++) {
            FluidNetwork network = networks.get(index);
            if (network.isComplete() && Math.floorMod(gameTime + network.id(), STEP_INTERVAL_TICKS) == 0) {
                moved |= network.step(level, settings.get());
            }
        }
        if (moved) {
            setDirty();
        }
    }

    public void onChunkLoaded(LevelChunk chunk) {
        long chunkKey = chunk.getPos().pack();
        Set<FluidNetwork> waiting = networksAwaitingChunk.remove(chunkKey);
        if (waiting != null) {
            for (FluidNetwork network : waiting) {
                markAnyPositionChanged(network);
            }
        }
        LevelChunkSection[] sections = chunk.getSections();
        for (int sectionIndex = 0; sectionIndex < sections.length; sectionIndex++) {
            LevelChunkSection section = sections[sectionIndex];
            if (section.hasOnlyAir() || !section.maybeHas(state -> state.getBlock() instanceof NetworkBlock)) {
                continue;
            }
            int baseX = chunk.getPos().getMinBlockX();
            int baseY = chunk.getSectionYFromSectionIndex(sectionIndex) << 4;
            int baseZ = chunk.getPos().getMinBlockZ();
            for (int y = 0; y < SECTION_SIZE; y++) {
                for (int z = 0; z < SECTION_SIZE; z++) {
                    for (int x = 0; x < SECTION_SIZE; x++) {
                        if (section.getBlockState(x, y, z).getBlock() instanceof NetworkBlock) {
                            long position = BlockPos.asLong(baseX + x, baseY + y, baseZ + z);
                            if (!networkByPosition.containsKey(position)) {
                                changedPositions.add(position);
                            }
                        }
                    }
                }
            }
        }
    }

    public void onChunkUnloaded(LevelChunk chunk) {
        long chunkKey = chunk.getPos().pack();
        Set<FluidNetwork> affected = networksByChunk.get(chunkKey);
        if (affected == null) {
            return;
        }
        for (FluidNetwork network : affected) {
            network.awaitChunk(chunkKey);
            networksAwaitingChunk.computeIfAbsent(chunkKey, key -> new LinkedHashSet<>()).add(network);
        }
    }

    public List<StoredFluid> snapshot() {
        List<StoredFluid> contents = new ArrayList<>(dormantContents.values());
        for (FluidNetwork network : networks) {
            for (Node node : network.nodes()) {
                if (node instanceof SegmentNode segment && segment.volume() > 0.0) {
                    contents.add(new StoredFluid(segment.blockPos(), segment.volume(), segment.composition()));
                } else if (node instanceof StorageNode storage && storage.volume() > 0.0) {
                    contents.add(new StoredFluid(storage.blockPos(), storage.volume(), storage.composition()));
                }
            }
        }
        return contents;
    }

    public void restore(List<StoredFluid> contents) {
        List<FluidNetwork> discarded = new ArrayList<>(networks);
        for (FluidNetwork network : discarded) {
            markAnyPositionChanged(network);
            unregister(network);
        }
        dormantContents.clear();
        for (StoredFluid stored : contents) {
            dormantContents.put(stored.pos().asLong(), stored);
        }
        setDirty();
    }

    private void markAnyPositionChanged(FluidNetwork network) {
        LongIterator positions = network.positions().iterator();
        if (positions.hasNext()) {
            changedPositions.add(positions.nextLong());
        }
    }

    private void rebuildChanged(ServerLevel level, NetworkSettings settings) {
        long[] changed = changedPositions.toLongArray();
        changedPositions.clear();

        Set<FluidNetwork> replaced = new LinkedHashSet<>();
        for (long position : changed) {
            addIfPresent(replaced, networkByPosition.get(position));
            for (Direction direction : DIRECTIONS) {
                addIfPresent(replaced, networkByPosition.get(BlockPos.offset(position, direction)));
            }
        }
        for (FluidNetwork network : replaced) {
            unregister(network);
        }

        List<FluidNetwork> created = new ArrayList<>();
        for (long position : changed) {
            buildAt(level, position, settings, created);
            for (Direction direction : DIRECTIONS) {
                buildAt(level, BlockPos.offset(position, direction), settings, created);
            }
            BlockState state = NetworkBuilder.loadedState(level, position);
            if (state != null && !(state.getBlock() instanceof NetworkBlock)) {
                dormantContents.remove(position);
            }
        }
        for (FluidNetwork network : replaced) {
            for (long position : network.positions()) {
                buildAt(level, position, settings, created);
            }
        }

        ContentTransfer.carryOver(replaced, created);
        for (FluidNetwork network : created) {
            if (network.isComplete()) {
                claimDormantContents(network);
            }
        }
        probesNeedAttaching = true;
        setDirty();
    }

    private void attachProbes(ServerLevel level) {
        probesNeedAttaching = false;
        for (FluidNetwork network : networks) {
            network.clearProbes();
        }
        UnitManager units = UnitManager.get(level);
        for (InstrumentProbe probe : probes) {
            BlockPos target = probe.targetPos();
            FluidNetwork network = networkByPosition.get(target.asLong());
            if (network != null) {
                Node node = network.nodeAt(target.asLong());
                if (!(node instanceof UnitPortNode)) {
                    network.attachProbe(probe, node, null);
                    continue;
                }
            }
            BlockPos controller = units.controllerOf(target);
            if (controller == null) {
                continue;
            }
            for (FluidNetwork candidate : networks) {
                UnitRuntime unit = candidate.unitControlledAt(controller);
                if (unit != null) {
                    candidate.attachProbe(probe, null, unit);
                    break;
                }
            }
        }
    }

    private static void addIfPresent(Set<FluidNetwork> networks, FluidNetwork network) {
        if (network != null) {
            networks.add(network);
        }
    }

    private void buildAt(ServerLevel level, long position, NetworkSettings settings, List<FluidNetwork> created) {
        if (networkByPosition.containsKey(position)) {
            return;
        }
        FluidNetwork network = NetworkBuilder.build(level, position, nextNetworkId, settings);
        if (network == null) {
            return;
        }
        nextNetworkId++;
        register(network);
        created.add(network);
    }

    private void register(FluidNetwork network) {
        networks.add(network);
        for (long position : network.positions()) {
            networkByPosition.put(position, network);
        }
        for (long chunk : network.chunks()) {
            networksByChunk.computeIfAbsent(chunk, key -> new LinkedHashSet<>()).add(network);
        }
        for (long chunk : network.awaitedChunks()) {
            networksAwaitingChunk.computeIfAbsent(chunk, key -> new LinkedHashSet<>()).add(network);
        }
    }

    private void unregister(FluidNetwork network) {
        networks.remove(network);
        for (long position : network.positions()) {
            networkByPosition.remove(position, network);
        }
        forget(networksByChunk, network.chunks(), network);
        forget(networksAwaitingChunk, network.awaitedChunks(), network);
    }

    private static void forget(Long2ObjectMap<Set<FluidNetwork>> index, LongSet chunks, FluidNetwork network) {
        for (long chunk : chunks) {
            Set<FluidNetwork> members = index.get(chunk);
            if (members != null) {
                members.remove(network);
                if (members.isEmpty()) {
                    index.remove(chunk);
                }
            }
        }
    }

    private void claimDormantContents(FluidNetwork network) {
        if (dormantContents.isEmpty()) {
            return;
        }
        for (Node node : network.nodes()) {
            if (node instanceof StorageNode storage) {
                StoredFluid stored = dormantContents.remove(storage.position());
                if (stored != null) {
                    storage.contents().add(stored.volume(), stored.composition());
                }
            } else if (node instanceof SegmentNode segment) {
                for (long block : segment.blocks()) {
                    StoredFluid stored = dormantContents.remove(block);
                    if (stored != null) {
                        segment.contents().add(stored.volume(), stored.composition());
                    }
                }
            }
        }
    }
}
