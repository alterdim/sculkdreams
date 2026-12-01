package li.gerard.sculkdreams.network;

import it.unimi.dsi.fastutil.ints.IntAVLTreeSet;
import it.unimi.dsi.fastutil.ints.IntSortedSet;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongArrays;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import li.gerard.sculkdreams.block.DeviceBlock;
import li.gerard.sculkdreams.block.NetworkBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class NetworkBuilder {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int JUNCTION_DEGREE = 3;

    private final ServerLevel level;
    private final Long2ObjectLinkedOpenHashMap<BlockState> states = new Long2ObjectLinkedOpenHashMap<>();
    private final LongSet awaitedChunks = new LongOpenHashSet();
    private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

    private NetworkBuilder(ServerLevel level) {
        this.level = level;
    }

    static BlockState loadedState(ServerLevel level, long position) {
        int x = BlockPos.getX(position);
        int z = BlockPos.getZ(position);
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        return chunk == null ? null : chunk.getBlockState(BlockPos.of(position));
    }

    static int comparePositions(long first, long second) {
        int byY = Integer.compare(BlockPos.getY(first), BlockPos.getY(second));
        if (byY != 0) {
            return byY;
        }
        int byZ = Integer.compare(BlockPos.getZ(first), BlockPos.getZ(second));
        return byZ != 0 ? byZ : Integer.compare(BlockPos.getX(first), BlockPos.getX(second));
    }

    static FluidNetwork build(ServerLevel level, long seed, int id, NetworkSettings settings) {
        BlockState seedState = loadedState(level, seed);
        if (seedState == null || !(seedState.getBlock() instanceof NetworkBlock)) {
            return null;
        }
        NetworkBuilder builder = new NetworkBuilder(level);
        builder.flood(seed, seedState);
        return builder.assemble(id, settings);
    }

    private void flood(long seed, BlockState seedState) {
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        states.put(seed, seedState);
        queue.enqueue(seed);
        while (!queue.isEmpty()) {
            long position = queue.dequeueLong();
            BlockState state = states.get(position);
            NetworkBlock block = (NetworkBlock) state.getBlock();
            if (block instanceof DeviceBlock device) {
                for (BlockPos linked : device.linkedPositions(level, BlockPos.of(position), state)) {
                    visit(linked.asLong(), null, queue);
                }
            }
            for (Direction direction : DIRECTIONS) {
                if (!block.connectsOn(state, direction)) {
                    continue;
                }
                visit(BlockPos.offset(position, direction), direction.getOpposite(), queue);
            }
        }
    }

    private void visit(long position, Direction connectingSide, LongArrayFIFOQueue queue) {
        if (states.containsKey(position)) {
            return;
        }
        int chunkX = BlockPos.getX(position) >> 4;
        int chunkZ = BlockPos.getZ(position) >> 4;
        LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
        if (chunk == null) {
            awaitedChunks.add(ChunkPos.pack(chunkX, chunkZ));
            return;
        }
        BlockState state = chunk.getBlockState(cursor.set(position));
        if (state.getBlock() instanceof NetworkBlock block
                && (connectingSide == null || block.connectsOn(state, connectingSide))) {
            states.put(position, state);
            queue.enqueue(position);
        }
    }

    private boolean connected(long position, BlockState state, Direction direction) {
        if (!((NetworkBlock) state.getBlock()).connectsOn(state, direction)) {
            return false;
        }
        BlockState neighbourState = states.get(BlockPos.offset(position, direction));
        return neighbourState != null
                && ((NetworkBlock) neighbourState.getBlock()).connectsOn(neighbourState, direction.getOpposite());
    }

    private int degree(long position, BlockState state) {
        int degree = 0;
        for (Direction direction : DIRECTIONS) {
            if (connected(position, state, direction)) {
                degree++;
            }
        }
        return degree;
    }

    private boolean isChainPipe(long position, BlockState state) {
        return !(state.getBlock() instanceof DeviceBlock) && degree(position, state) < JUNCTION_DEGREE;
    }

    private FluidNetwork assemble(int id, NetworkSettings settings) {
        List<Node> nodeList = new ArrayList<>();
        Long2ObjectMap<Node> nodeOfBlock = new Long2ObjectLinkedOpenHashMap<>();
        for (Long2ObjectMap.Entry<BlockState> entry : states.long2ObjectEntrySet()) {
            long position = entry.getLongKey();
            BlockState state = entry.getValue();
            if (nodeOfBlock.containsKey(position)) {
                continue;
            }
            if (state.getBlock() instanceof DeviceBlock device) {
                Node node = device.createNode(level, BlockPos.of(position), state);
                nodeOfBlock.put(position, node);
                nodeList.add(node);
            } else if (isChainPipe(position, state)) {
                nodeList.add(collectChain(position, nodeOfBlock));
            } else {
                Node junction = new SegmentNode(new long[] {position});
                nodeOfBlock.put(position, junction);
                nodeList.add(junction);
            }
        }

        nodeList.sort(Comparator.comparing(Node::position, NetworkBuilder::comparePositions));
        Node[] nodes = nodeList.toArray(Node[]::new);
        for (int index = 0; index < nodes.length; index++) {
            nodes[index].index = index;
        }

        Long2IntOpenHashMap nodeByPosition = new Long2IntOpenHashMap(states.size());
        nodeByPosition.defaultReturnValue(-1);
        LongSet chunks = new LongOpenHashSet();
        IntSortedSet[] links = new IntSortedSet[nodes.length];
        for (int index = 0; index < nodes.length; index++) {
            links[index] = new IntAVLTreeSet();
        }
        for (Long2ObjectMap.Entry<BlockState> entry : states.long2ObjectEntrySet()) {
            long position = entry.getLongKey();
            BlockState state = entry.getValue();
            Node node = nodeOfBlock.get(position);
            nodeByPosition.put(position, node.index);
            chunks.add(ChunkPos.pack(BlockPos.getX(position) >> 4, BlockPos.getZ(position) >> 4));
            for (Direction direction : DIRECTIONS) {
                if (!connected(position, state, direction)) {
                    continue;
                }
                Node neighbour = nodeOfBlock.get(BlockPos.offset(position, direction));
                if (neighbour == node) {
                    continue;
                }
                links[node.index].add(neighbour.index);
                if (node instanceof PumpNode pump) {
                    if (direction == pump.facing()) {
                        pump.outlet = neighbour.index;
                    } else if (direction == pump.facing().getOpposite()) {
                        pump.inlet = neighbour.index;
                    }
                }
            }
        }
        for (int index = 0; index < nodes.length; index++) {
            nodes[index].neighbours = links[index].toIntArray();
        }
        for (Long2ObjectMap.Entry<BlockState> entry : states.long2ObjectEntrySet()) {
            if (entry.getValue().getBlock() instanceof DeviceBlock device) {
                Node node = nodeOfBlock.get(entry.getLongKey());
                IntSortedSet siblings = new IntAVLTreeSet();
                for (BlockPos linked : device.linkedPositions(level, BlockPos.of(entry.getLongKey()), entry.getValue())) {
                    Node sibling = nodeOfBlock.get(linked.asLong());
                    if (sibling instanceof UnitPortNode && node instanceof UnitPortNode) {
                        siblings.add(sibling.index);
                    }
                }
                node.siblings = siblings.toIntArray();
            }
        }
        return new FluidNetwork(id, nodes, nodeByPosition, chunks, awaitedChunks, settings);
    }

    private SegmentNode collectChain(long start, Long2ObjectMap<Node> nodeOfBlock) {
        LongArrayList members = new LongArrayList();
        LongSet seen = new LongOpenHashSet();
        LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
        seen.add(start);
        queue.enqueue(start);
        while (!queue.isEmpty()) {
            long position = queue.dequeueLong();
            BlockState state = states.get(position);
            members.add(position);
            for (Direction direction : DIRECTIONS) {
                if (!connected(position, state, direction)) {
                    continue;
                }
                long neighbour = BlockPos.offset(position, direction);
                if (!seen.contains(neighbour) && isChainPipe(neighbour, states.get(neighbour))) {
                    seen.add(neighbour);
                    queue.enqueue(neighbour);
                }
            }
        }
        long[] blocks = members.toLongArray();
        LongArrays.quickSort(blocks, NetworkBuilder::comparePositions);
        SegmentNode segment = new SegmentNode(blocks);
        for (long block : blocks) {
            nodeOfBlock.put(block, segment);
        }
        return segment;
    }
}
