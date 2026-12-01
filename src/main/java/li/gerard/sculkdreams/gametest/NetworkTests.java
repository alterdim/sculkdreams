package li.gerard.sculkdreams.gametest;

import com.mojang.serialization.DataResult;
import li.gerard.sculkdreams.block.PumpBlock;
import li.gerard.sculkdreams.block.ValveBlock;
import li.gerard.sculkdreams.composition.Axis;
import li.gerard.sculkdreams.composition.Composition;
import li.gerard.sculkdreams.data.WaterData;
import li.gerard.sculkdreams.network.FluidNetwork;
import li.gerard.sculkdreams.network.IntakeNode;
import li.gerard.sculkdreams.network.NetworkManager;
import li.gerard.sculkdreams.network.NetworkSettings;
import li.gerard.sculkdreams.network.Node;
import li.gerard.sculkdreams.network.SegmentNode;
import li.gerard.sculkdreams.network.TankNode;
import li.gerard.sculkdreams.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashSet;
import java.util.Set;

public final class NetworkTests {
    private static final double TOLERANCE = 1.0E-3;
    private static final int LEVEL = 2;
    private static final int FULL_SIGNAL = 15;
    private static final long SETTLE_TICKS = 3;
    private static final Composition DIRTY = Composition.PURE.with(Axis.SOLIDS, 400.0F).with(Axis.IONS, 90.0F);
    private static final Composition CLEAN = Composition.PURE.with(Axis.SOLIDS, 10.0F).with(Axis.ORGANICS, 6.0F);

    private NetworkTests() {
    }

    static void pumpMovesWaterAtRedstoneScaledRate(GameTestHelper helper) {
        NetworkSettings settings = settings(helper);

        BlockPos fullIntake = new BlockPos(1, LEVEL, 1);
        BlockPos fullPump = new BlockPos(3, LEVEL, 1);
        BlockPos fullTank = new BlockPos(5, LEVEL, 1);
        placeFedIntake(helper, fullIntake);
        helper.setBlock(new BlockPos(2, LEVEL, 1), ModBlocks.PIPE.get());
        helper.setBlock(fullPump, pump(Direction.EAST));
        helper.setBlock(new BlockPos(4, LEVEL, 1), ModBlocks.PIPE.get());
        helper.setBlock(fullTank, ModBlocks.TANK.get());
        helper.setBlock(fullPump.above(), Blocks.REDSTONE_BLOCK);

        BlockPos dimIntake = new BlockPos(10, LEVEL, 5);
        BlockPos dimPump = new BlockPos(10, LEVEL, 7);
        BlockPos dimTank = new BlockPos(10, LEVEL, 9);
        placeFedIntake(helper, dimIntake);
        helper.setBlock(new BlockPos(10, LEVEL, 6), ModBlocks.PIPE.get());
        helper.setBlock(dimPump, pump(Direction.SOUTH));
        helper.setBlock(new BlockPos(10, LEVEL, 8), ModBlocks.PIPE.get());
        helper.setBlock(dimTank, ModBlocks.TANK.get());
        for (int x = 6; x <= 9; x++) {
            helper.setBlock(new BlockPos(x, LEVEL - 1, 7), Blocks.STONE);
            helper.setBlock(new BlockPos(x, LEVEL, 7), Blocks.REDSTONE_WIRE);
        }
        helper.setBlock(new BlockPos(5, LEVEL, 7), Blocks.REDSTONE_BLOCK);

        double[] firstVolumes = new double[2];
        long[] firstSteps = new long[2];
        helper.runAtTickTime(50, () -> {
            helper.assertValueEqual(powerOf(helper, fullPump), FULL_SIGNAL, "power of the fully powered pump");
            int dimPower = powerOf(helper, dimPump);
            helper.assertTrue(dimPower > 0 && dimPower < FULL_SIGNAL, "dim pump power was " + dimPower);
            IntakeNode intake = node(helper, fullIntake, IntakeNode.class);
            helper.assertTrue(intake.isTouchingWater(), "intake does not see its water source");
            firstVolumes[0] = node(helper, fullTank, TankNode.class).volume();
            firstVolumes[1] = node(helper, dimTank, TankNode.class).volume();
            firstSteps[0] = network(helper, fullTank).stepCount();
            firstSteps[1] = network(helper, dimTank).stepCount();
            helper.assertTrue(firstVolumes[0] > 0.0 && firstVolumes[1] > 0.0, "no water reached the tanks");
        });
        helper.runAtTickTime(130, () -> {
            double fullRate = settings.pumpRate();
            double dimRate = settings.pumpRate() * powerOf(helper, dimPump) / FULL_SIGNAL;
            long fullSteps = network(helper, fullTank).stepCount() - firstSteps[0];
            long dimSteps = network(helper, dimTank).stepCount() - firstSteps[1];
            helper.assertTrue(fullSteps >= 3 && dimSteps >= 3, "networks did not step once per second");
            TankNode full = node(helper, fullTank, TankNode.class);
            TankNode dim = node(helper, dimTank, TankNode.class);
            assertClose(helper, full.volume() - firstVolumes[0], fullRate * fullSteps, "volume moved at full power");
            assertClose(helper, dim.volume() - firstVolumes[1], dimRate * dimSteps, "volume moved at reduced power");
            IntakeNode intake = node(helper, fullIntake, IntakeNode.class);
            assertClose(helper, full.composition().ppm(Axis.SOLIDS), intake.composition().ppm(Axis.SOLIDS), "tank solids");
            helper.succeed();
        });
    }

    static void sourcesBlendByVolume(GameTestHelper helper) {
        BlockPos dirtyTank = new BlockPos(1, LEVEL, 1);
        BlockPos mixedTank = new BlockPos(3, LEVEL, 1);
        BlockPos cleanTank = new BlockPos(5, LEVEL, 1);
        BlockPos dirtyPump = new BlockPos(2, LEVEL, 1);
        BlockPos cleanPump = new BlockPos(4, LEVEL, 1);
        helper.setBlock(dirtyTank, ModBlocks.TANK.get());
        helper.setBlock(dirtyPump, pump(Direction.EAST));
        helper.setBlock(mixedTank, ModBlocks.TANK.get());
        helper.setBlock(cleanPump, pump(Direction.WEST));
        helper.setBlock(cleanTank, ModBlocks.TANK.get());

        double dirtyVolume = 700.0;
        double cleanVolume = 3000.0;
        helper.runAtTickTime(SETTLE_TICKS, () -> {
            node(helper, dirtyTank, TankNode.class).setContents(dirtyVolume, DIRTY);
            node(helper, cleanTank, TankNode.class).setContents(cleanVolume, CLEAN.with(Axis.METALS, 2.0F));
            helper.setBlock(dirtyPump.above(), Blocks.REDSTONE_BLOCK);
            helper.setBlock(cleanPump.above(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAtTickTime(130, () -> {
            Composition clean = CLEAN.with(Axis.METALS, 2.0F);
            Composition expected = Composition.mix(DIRTY, dirtyVolume, clean, cleanVolume);
            TankNode mixed = node(helper, mixedTank, TankNode.class);
            assertClose(helper, node(helper, dirtyTank, TankNode.class).volume(), 0.0, "volume left in the dirty tank");
            assertClose(helper, node(helper, cleanTank, TankNode.class).volume(), 0.0, "volume left in the clean tank");
            assertClose(helper, mixed.volume(), dirtyVolume + cleanVolume, "blended volume");
            assertSameComposition(helper, mixed.composition(), expected, "blend");
            helper.succeed();
        });
    }

    static void junctionSplitsByValveOpening(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, LEVEL, 3);
        BlockPos pumpPos = new BlockPos(2, LEVEL, 3);
        BlockPos junction = new BlockPos(3, LEVEL, 3);
        BlockPos openValve = new BlockPos(3, LEVEL, 2);
        BlockPos throttledValve = new BlockPos(3, LEVEL, 4);
        BlockPos shutValve = new BlockPos(4, LEVEL, 3);
        BlockPos openTank = new BlockPos(3, LEVEL, 1);
        BlockPos throttledTank = new BlockPos(3, LEVEL, 5);
        BlockPos shutTank = new BlockPos(5, LEVEL, 3);

        helper.setBlock(source, ModBlocks.TANK.get());
        helper.setBlock(pumpPos, pump(Direction.EAST));
        helper.setBlock(junction, ModBlocks.PIPE.get());
        helper.setBlock(openValve, valve(Direction.Axis.Z).setValue(ValveBlock.INVERTED, true));
        helper.setBlock(throttledValve, valve(Direction.Axis.Z));
        helper.setBlock(shutValve, valve(Direction.Axis.X));
        helper.setBlock(openTank, ModBlocks.TANK.get());
        helper.setBlock(throttledTank, ModBlocks.TANK.get());
        helper.setBlock(shutTank, ModBlocks.TANK.get());
        for (int x = 4; x <= 6; x++) {
            helper.setBlock(new BlockPos(x, LEVEL - 1, 4), Blocks.STONE);
            helper.setBlock(new BlockPos(x, LEVEL, 4), Blocks.REDSTONE_WIRE);
        }
        helper.setBlock(new BlockPos(7, LEVEL, 4), Blocks.REDSTONE_BLOCK);

        double startVolume = 8000.0;
        helper.runAtTickTime(SETTLE_TICKS, () -> {
            node(helper, source, TankNode.class).setContents(startVolume, DIRTY);
            helper.setBlock(pumpPos.above(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAtTickTime(130, () -> {
            int throttledPower = helper.getBlockState(throttledValve).getValue(ValveBlock.POWER);
            helper.assertTrue(throttledPower > 0 && throttledPower < FULL_SIGNAL, "throttled valve power was " + throttledPower);
            helper.assertValueEqual(helper.getBlockState(shutValve).getValue(ValveBlock.POWER), 0, "power of the shut valve");
            double open = node(helper, openTank, TankNode.class).volume();
            double throttled = node(helper, throttledTank, TankNode.class).volume();
            double shut = node(helper, shutTank, TankNode.class).volume();
            helper.assertTrue(open > 0.0 && throttled > 0.0, "no water passed the valves");
            assertClose(helper, shut, 0.0, "volume past the shut valve");
            assertClose(helper, throttled / open, throttledPower / (double) FULL_SIGNAL, "split ratio");
            assertClose(helper, totalVolume(helper, source, openTank, throttledTank, shutTank, junction), startVolume, "total volume");
            helper.succeed();
        });
    }

    static void breakingPipeConservesFluid(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, LEVEL, 1);
        BlockPos pumpPos = new BlockPos(2, LEVEL, 1);
        BlockPos firstPipe = new BlockPos(3, LEVEL, 1);
        BlockPos brokenPipe = new BlockPos(5, LEVEL, 1);
        BlockPos lastPipe = new BlockPos(7, LEVEL, 1);
        BlockPos sink = new BlockPos(8, LEVEL, 1);
        helper.setBlock(source, ModBlocks.TANK.get());
        helper.setBlock(pumpPos, pump(Direction.EAST));
        for (int x = firstPipe.getX(); x <= lastPipe.getX(); x++) {
            helper.setBlock(new BlockPos(x, LEVEL, 1), ModBlocks.PIPE.get());
        }
        helper.setBlock(sink, ModBlocks.TANK.get());

        double startVolume = 3000.0;
        double startSolids = startVolume * DIRTY.ppm(Axis.SOLIDS);
        helper.runAtTickTime(SETTLE_TICKS, () -> {
            node(helper, source, TankNode.class).setContents(startVolume, DIRTY);
            helper.setBlock(pumpPos.above(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAtTickTime(120, () -> {
            helper.setBlock(pumpPos.above(), Blocks.AIR);
            SegmentNode whole = node(helper, firstPipe, SegmentNode.class);
            helper.assertValueEqual(whole.blockCount(), 5, "blocks in the unbroken segment");
            assertClose(helper, whole.volume(), whole.capacity(), "volume in the primed segment");
            assertClose(helper, totalVolume(helper, source, firstPipe, sink), startVolume, "total volume before the break");
            helper.setBlock(brokenPipe, Blocks.AIR);
        });
        helper.runAtTickTime(120 + SETTLE_TICKS, () -> {
            helper.assertFalse(network(helper, firstPipe) == network(helper, lastPipe), "network did not split");
            SegmentNode near = node(helper, firstPipe, SegmentNode.class);
            SegmentNode far = node(helper, lastPipe, SegmentNode.class);
            helper.assertValueEqual(near.blockCount(), 2, "blocks in the near segment");
            helper.assertValueEqual(far.blockCount(), 2, "blocks in the far segment");
            assertClose(helper, near.volume(), far.volume(), "pooled volume per segment");
            assertClose(helper, totalVolume(helper, source, firstPipe, lastPipe, sink), startVolume, "total volume after the break");
            assertClose(helper, totalSolids(helper, source, firstPipe, lastPipe, sink), startSolids, "total solids after the break");
            helper.setBlock(brokenPipe, ModBlocks.PIPE.get());
        });
        helper.runAtTickTime(120 + 2 * SETTLE_TICKS, () -> {
            helper.assertTrue(network(helper, firstPipe) == network(helper, lastPipe), "network did not rejoin");
            helper.assertValueEqual(node(helper, firstPipe, SegmentNode.class).blockCount(), 5, "blocks in the rejoined segment");
            assertClose(helper, totalVolume(helper, source, firstPipe, sink), startVolume, "total volume after the repair");
            assertClose(helper, totalSolids(helper, source, firstPipe, sink), startSolids, "total solids after the repair");
            helper.succeed();
        });
    }

    static void networkContentsSurviveReload(GameTestHelper helper) {
        BlockPos source = new BlockPos(1, LEVEL, 1);
        BlockPos pumpPos = new BlockPos(2, LEVEL, 1);
        BlockPos pipe = new BlockPos(3, LEVEL, 1);
        BlockPos sink = new BlockPos(6, LEVEL, 1);
        helper.setBlock(source, ModBlocks.TANK.get());
        helper.setBlock(pumpPos, pump(Direction.EAST));
        for (int x = pipe.getX(); x < sink.getX(); x++) {
            helper.setBlock(new BlockPos(x, LEVEL, 1), ModBlocks.PIPE.get());
        }
        helper.setBlock(sink, ModBlocks.TANK.get());

        helper.runAtTickTime(SETTLE_TICKS, () -> {
            node(helper, source, TankNode.class).setContents(9000.0, DIRTY);
            node(helper, sink, TankNode.class).setContents(500.0, CLEAN);
            helper.setBlock(pumpPos.above(), Blocks.REDSTONE_BLOCK);
        });

        double[] volumes = new double[3];
        Composition[] compositions = new Composition[3];
        helper.runAtTickTime(50, () -> {
            helper.setBlock(pumpPos.above(), Blocks.AIR);
            TankNode sourceNode = node(helper, source, TankNode.class);
            SegmentNode segment = node(helper, pipe, SegmentNode.class);
            TankNode sinkNode = node(helper, sink, TankNode.class);
            helper.assertTrue(sourceNode.volume() > 0.0 && segment.volume() > 0.0 && sinkNode.volume() > 500.0,
                    "fluid is not spread over tanks and pipes");
            volumes[0] = sourceNode.volume();
            volumes[1] = segment.volume();
            volumes[2] = sinkNode.volume();
            compositions[0] = sourceNode.composition();
            compositions[1] = segment.composition();
            compositions[2] = sinkNode.composition();

            NetworkManager manager = NetworkManager.get(helper.getLevel());
            FluidNetwork before = network(helper, source);
            DataResult<Tag> encoded = NetworkManager.CODEC.encodeStart(NbtOps.INSTANCE, manager);
            NetworkManager decoded = NetworkManager.CODEC.parse(NbtOps.INSTANCE, encoded.getOrThrow()).getOrThrow();
            manager.restore(decoded.snapshot());
            helper.assertTrue(manager.networkAt(helper.absolutePos(source)) != before, "old network survived the reload");
        });
        helper.runAtTickTime(50 + SETTLE_TICKS, () -> {
            TankNode sourceNode = node(helper, source, TankNode.class);
            SegmentNode segment = node(helper, pipe, SegmentNode.class);
            TankNode sinkNode = node(helper, sink, TankNode.class);
            assertClose(helper, sourceNode.volume(), volumes[0], "source volume after reload");
            assertClose(helper, segment.volume(), volumes[1], "segment volume after reload");
            assertClose(helper, sinkNode.volume(), volumes[2], "sink volume after reload");
            assertSameComposition(helper, sourceNode.composition(), compositions[0], "source after reload");
            assertSameComposition(helper, segment.composition(), compositions[1], "segment after reload");
            assertSameComposition(helper, sinkNode.composition(), compositions[2], "sink after reload");
            helper.succeed();
        });
    }

    private static NetworkSettings settings(GameTestHelper helper) {
        return WaterData.networkSettings().orElseThrow(() -> helper.assertionException("network settings did not load"));
    }

    private static BlockState pump(Direction facing) {
        return ModBlocks.PUMP.get().defaultBlockState().setValue(PumpBlock.FACING, facing);
    }

    private static BlockState valve(Direction.Axis axis) {
        return ModBlocks.VALVE.get().defaultBlockState().setValue(ValveBlock.AXIS, axis);
    }

    private static int powerOf(GameTestHelper helper, BlockPos pumpPos) {
        return helper.getBlockState(pumpPos).getValue(PumpBlock.POWER);
    }

    private static void placeFedIntake(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.INTAKE.get());
        BlockPos water = pos.above();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            helper.setBlock(water.relative(side), Blocks.GLASS);
        }
        helper.setBlock(water, Blocks.WATER);
    }

    private static FluidNetwork network(GameTestHelper helper, BlockPos pos) {
        FluidNetwork network = NetworkManager.get(helper.getLevel()).networkAt(helper.absolutePos(pos));
        if (network == null) {
            throw helper.assertionException("no network at " + pos);
        }
        return network;
    }

    private static <T extends Node> T node(GameTestHelper helper, BlockPos pos, Class<T> type) {
        Node node = network(helper, pos).nodeAt(helper.absolutePos(pos));
        if (!type.isInstance(node)) {
            throw helper.assertionException("expected " + type.getSimpleName() + " at " + pos + " but found " + node);
        }
        return type.cast(node);
    }

    private static Set<Node> distinctNodes(GameTestHelper helper, BlockPos... positions) {
        Set<Node> nodes = new LinkedHashSet<>();
        for (BlockPos pos : positions) {
            nodes.add(node(helper, pos, Node.class));
        }
        return nodes;
    }

    private static double totalVolume(GameTestHelper helper, BlockPos... positions) {
        double total = 0.0;
        for (Node node : distinctNodes(helper, positions)) {
            if (node instanceof TankNode tank) {
                total += tank.volume();
            } else if (node instanceof SegmentNode segment) {
                total += segment.volume();
            }
        }
        return total;
    }

    private static double totalSolids(GameTestHelper helper, BlockPos... positions) {
        double total = 0.0;
        for (Node node : distinctNodes(helper, positions)) {
            if (node instanceof TankNode tank) {
                total += tank.volume() * tank.composition().ppm(Axis.SOLIDS);
            } else if (node instanceof SegmentNode segment) {
                total += segment.volume() * segment.composition().ppm(Axis.SOLIDS);
            }
        }
        return total;
    }

    private static void assertSameComposition(GameTestHelper helper, Composition actual, Composition expected, String name) {
        for (Axis axis : Axis.VALUES) {
            assertClose(helper, actual.ppm(axis), expected.ppm(axis), name + " " + axis.getSerializedName());
        }
        assertClose(helper, actual.pH(), expected.pH(), name + " pH");
        assertClose(helper, actual.tempC(), expected.tempC(), name + " tempC");
    }

    private static void assertClose(GameTestHelper helper, double actual, double expected, String name) {
        double allowed = TOLERANCE * Math.max(1.0, Math.abs(expected));
        helper.assertTrue(Math.abs(actual - expected) <= allowed, name + " was " + actual + " but expected " + expected);
    }
}
