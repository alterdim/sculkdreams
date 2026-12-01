package li.gerard.sculkdreams.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Map;

public class PipeBlock extends BaseNetworkBlock {
    public static final Map<Direction, BooleanProperty> CONNECTION_BY_DIRECTION = net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION;

    private static final Direction[] DIRECTIONS = Direction.values();
    private static final double CORE_MIN = 5.0;
    private static final double CORE_MAX = 11.0;
    private static final VoxelShape[] SHAPE_BY_CONNECTIONS = buildShapes();

    public PipeBlock(Properties properties) {
        super(properties.noOcclusion());
        BlockState state = stateDefinition.any();
        for (BooleanProperty connection : CONNECTION_BY_DIRECTION.values()) {
            state = state.setValue(connection, false);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        for (Direction direction : DIRECTIONS) {
            builder.add(CONNECTION_BY_DIRECTION.get(direction));
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withConnections(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        return state.setValue(CONNECTION_BY_DIRECTION.get(directionToNeighbour), acceptsPipe(neighbourState, directionToNeighbour));
    }

    @Override
    protected void onAdded(BlockState state, ServerLevel level, BlockPos pos) {
        BlockState connected = withConnections(state, level, pos);
        if (connected != state) {
            level.setBlock(pos, connected, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int mask = 0;
        for (Direction direction : DIRECTIONS) {
            if (state.getValue(CONNECTION_BY_DIRECTION.get(direction))) {
                mask |= 1 << direction.ordinal();
            }
        }
        return SHAPE_BY_CONNECTIONS[mask];
    }

    private static BlockState withConnections(BlockState state, BlockGetter level, BlockPos pos) {
        BlockState result = state;
        for (Direction direction : DIRECTIONS) {
            BlockState neighbourState = level.getBlockState(pos.relative(direction));
            result = result.setValue(CONNECTION_BY_DIRECTION.get(direction), acceptsPipe(neighbourState, direction));
        }
        return result;
    }

    private static boolean acceptsPipe(BlockState neighbourState, Direction directionToNeighbour) {
        return neighbourState.getBlock() instanceof NetworkBlock neighbour
                && neighbour.connectsOn(neighbourState, directionToNeighbour.getOpposite());
    }

    private static VoxelShape armShape(Direction direction) {
        double minX = direction == Direction.WEST ? 0.0 : direction == Direction.EAST ? CORE_MAX : CORE_MIN;
        double maxX = direction == Direction.EAST ? 16.0 : direction == Direction.WEST ? CORE_MIN : CORE_MAX;
        double minY = direction == Direction.DOWN ? 0.0 : direction == Direction.UP ? CORE_MAX : CORE_MIN;
        double maxY = direction == Direction.UP ? 16.0 : direction == Direction.DOWN ? CORE_MIN : CORE_MAX;
        double minZ = direction == Direction.NORTH ? 0.0 : direction == Direction.SOUTH ? CORE_MAX : CORE_MIN;
        double maxZ = direction == Direction.SOUTH ? 16.0 : direction == Direction.NORTH ? CORE_MIN : CORE_MAX;
        return Block.box(minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static VoxelShape[] buildShapes() {
        VoxelShape core = Block.box(CORE_MIN, CORE_MIN, CORE_MIN, CORE_MAX, CORE_MAX, CORE_MAX);
        VoxelShape[] shapes = new VoxelShape[1 << DIRECTIONS.length];
        for (int mask = 0; mask < shapes.length; mask++) {
            VoxelShape shape = core;
            for (Direction direction : DIRECTIONS) {
                if ((mask & 1 << direction.ordinal()) != 0) {
                    shape = Shapes.or(shape, armShape(direction));
                }
            }
            shapes[mask] = shape;
        }
        return shapes;
    }
}
