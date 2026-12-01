package li.gerard.sculkdreams.unit;

import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.block.PortBlock;
import li.gerard.sculkdreams.block.UnitControllerBlock;
import li.gerard.sculkdreams.block.UnitShellBlock;
import li.gerard.sculkdreams.blockentity.UnitControllerBlockEntity;
import li.gerard.sculkdreams.network.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class UnitManager extends SavedData {
    public static final int MIN_SIZE = 3;
    public static final int[] MAX_SIZES_ASCENDING = {7, 7, 9};

    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int MAX_SPAN = MAX_SIZES_ASCENDING[2];

    public static final Codec<UnitManager> CODEC = UnitRecord.CODEC.listOf().fieldOf("units").codec()
            .xmap(UnitManager::new, UnitManager::records);
    public static final SavedDataType<UnitManager> TYPE = new SavedDataType<>(
            SculkDreams.id("process_units"), UnitManager::new, CODEC);

    private final Long2ObjectOpenHashMap<UnitRecord> recordByController = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<UnitRecord> recordByMember = new Long2ObjectOpenHashMap<>();

    public UnitManager() {
    }

    private UnitManager(List<UnitRecord> records) {
        for (UnitRecord record : records) {
            remember(record);
        }
    }

    public static UnitManager get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public List<UnitRecord> records() {
        return new ArrayList<>(recordByController.values());
    }

    public UnitRecord recordOf(BlockPos controller) {
        return recordByController.get(controller.asLong());
    }

    public UnitRecord recordContaining(BlockPos member) {
        return recordByMember.get(member.asLong());
    }

    public BlockPos controllerOf(BlockPos member) {
        UnitRecord record = recordByMember.get(member.asLong());
        return record == null ? null : record.controller();
    }

    public boolean allChunksLoaded(ServerLevel level, UnitRecord record) {
        for (int chunkX = record.min().getX() >> 4; chunkX <= record.max().getX() >> 4; chunkX++) {
            for (int chunkZ = record.min().getZ() >> 4; chunkZ <= record.max().getZ() >> 4; chunkZ++) {
                if (level.getChunkSource().getChunkNow(chunkX, chunkZ) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    public FormResult tryForm(ServerLevel level, BlockPos controller) {
        if (recordByController.containsKey(controller.asLong())) {
            return FormResult.ALREADY_FORMED;
        }
        LongSet shell = connectedShell(level, controller);
        if (shell == null) {
            return FormResult.BAD_SIZE;
        }
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (long position : shell) {
            minX = Math.min(minX, BlockPos.getX(position));
            minY = Math.min(minY, BlockPos.getY(position));
            minZ = Math.min(minZ, BlockPos.getZ(position));
            maxX = Math.max(maxX, BlockPos.getX(position));
            maxY = Math.max(maxY, BlockPos.getY(position));
            maxZ = Math.max(maxZ, BlockPos.getZ(position));
        }
        int[] sizes = {maxX - minX + 1, maxY - minY + 1, maxZ - minZ + 1};
        Arrays.sort(sizes);
        for (int index = 0; index < sizes.length; index++) {
            if (sizes[index] < MIN_SIZE || sizes[index] > MAX_SIZES_ASCENDING[index]) {
                return FormResult.BAD_SIZE;
            }
        }

        UnitRecord candidate = new UnitRecord(controller, new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ), List.of());
        if (!allChunksLoaded(level, candidate)) {
            return FormResult.NOT_LOADED;
        }
        List<BlockPos> ports = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(candidate.min(), candidate.max())) {
            BlockState state = level.getBlockState(pos);
            if (!candidate.isShell(pos)) {
                if (!state.isAir()) {
                    return FormResult.INTERIOR_NOT_EMPTY;
                }
                continue;
            }
            if (!(state.getBlock() instanceof UnitShellBlock)) {
                return FormResult.INCOMPLETE_SHELL;
            }
            if (recordByMember.containsKey(pos.asLong())) {
                return FormResult.OVERLAPS_UNIT;
            }
            if (state.getBlock() instanceof UnitControllerBlock && !pos.equals(controller)) {
                return FormResult.EXTRA_CONTROLLER;
            }
            if (state.getBlock() instanceof PortBlock) {
                ports.add(pos.immutable());
            }
        }

        UnitRecord record = new UnitRecord(controller, candidate.min(), candidate.max(), List.copyOf(ports));
        remember(record);
        setDirty();
        applyFormedState(level, record, true);
        return FormResult.FORMED;
    }

    public void unformAt(ServerLevel level, BlockPos member) {
        UnitRecord record = recordByMember.get(member.asLong());
        if (record == null) {
            return;
        }
        recordByController.remove(record.controller().asLong());
        for (BlockPos pos : BlockPos.betweenClosed(record.min(), record.max())) {
            if (record.isShell(pos)) {
                recordByMember.remove(pos.asLong());
            }
        }
        setDirty();
        applyFormedState(level, record, false);
    }

    private void remember(UnitRecord record) {
        recordByController.put(record.controller().asLong(), record);
        for (BlockPos pos : BlockPos.betweenClosed(record.min(), record.max())) {
            if (record.isShell(pos)) {
                recordByMember.put(pos.asLong(), record);
            }
        }
    }

    private void applyFormedState(ServerLevel level, UnitRecord record, boolean formed) {
        NetworkManager networks = NetworkManager.get(level);
        for (BlockPos pos : BlockPos.betweenClosed(record.min(), record.max())) {
            if (!record.isShell(pos) || !level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof UnitShellBlock && state.getValue(UnitShellBlock.FORMED) != formed) {
                level.setBlock(pos, state.setValue(UnitShellBlock.FORMED, formed), Block.UPDATE_CLIENTS);
            }
            if (state.getBlock() instanceof PortBlock) {
                networks.markChanged(pos);
                level.invalidateCapabilities(pos);
            }
        }
        if (level.isLoaded(record.controller())
                && level.getBlockEntity(record.controller()) instanceof UnitControllerBlockEntity controller) {
            controller.onFormedChanged();
        }
    }

    private static LongSet connectedShell(ServerLevel level, BlockPos controller) {
        LongSet shell = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        shell.add(controller.asLong());
        queue.enqueue(controller.asLong());
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        while (!queue.isEmpty()) {
            long position = queue.dequeueLong();
            for (Direction direction : DIRECTIONS) {
                long neighbour = BlockPos.offset(position, direction);
                cursor.set(neighbour);
                if (shell.contains(neighbour) || cursor.distManhattan(controller) > 3 * MAX_SPAN) {
                    continue;
                }
                if (Math.abs(cursor.getX() - controller.getX()) >= MAX_SPAN
                        || Math.abs(cursor.getY() - controller.getY()) >= MAX_SPAN
                        || Math.abs(cursor.getZ() - controller.getZ()) >= MAX_SPAN) {
                    return null;
                }
                if (level.isLoaded(cursor) && level.getBlockState(cursor).getBlock() instanceof UnitShellBlock) {
                    shell.add(neighbour);
                    queue.enqueue(neighbour);
                }
            }
        }
        return shell;
    }
}
