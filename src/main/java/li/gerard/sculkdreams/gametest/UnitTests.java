package li.gerard.sculkdreams.gametest;

import com.mojang.serialization.DataResult;
import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.block.InstrumentBlock;
import li.gerard.sculkdreams.block.PumpBlock;
import li.gerard.sculkdreams.block.UnitShellBlock;
import li.gerard.sculkdreams.block.ValveBlock;
import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import li.gerard.sculkdreams.blockentity.InstrumentBlockEntity;
import li.gerard.sculkdreams.blockentity.ManagedBlockEntity;
import li.gerard.sculkdreams.blockentity.PortBlockEntity;
import li.gerard.sculkdreams.blockentity.PortDirection;
import li.gerard.sculkdreams.blockentity.PortMode;
import li.gerard.sculkdreams.blockentity.UnitControllerBlockEntity;
import li.gerard.sculkdreams.blockentity.ValveBlockEntity;
import li.gerard.sculkdreams.composition.Axis;
import li.gerard.sculkdreams.composition.Composition;
import li.gerard.sculkdreams.data.WaterData;
import li.gerard.sculkdreams.fluid.ProcessWater;
import li.gerard.sculkdreams.network.DrainNode;
import li.gerard.sculkdreams.network.NetworkManager;
import li.gerard.sculkdreams.network.NetworkSettings;
import li.gerard.sculkdreams.network.Node;
import li.gerard.sculkdreams.network.PortNode;
import li.gerard.sculkdreams.network.PumpNode;
import li.gerard.sculkdreams.network.Quantity;
import li.gerard.sculkdreams.network.TankNode;
import li.gerard.sculkdreams.registry.ModBlocks;
import li.gerard.sculkdreams.registry.ModItems;
import li.gerard.sculkdreams.unit.FormResult;
import li.gerard.sculkdreams.unit.MediaFilterUnit;
import li.gerard.sculkdreams.unit.PortRole;
import li.gerard.sculkdreams.unit.UnitDefinitions;
import li.gerard.sculkdreams.unit.UnitManager;
import li.gerard.sculkdreams.unit.UnitRecord;
import li.gerard.sculkdreams.unit.UnitRuntime;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.TagValueInput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidStacksResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class UnitTests {
    private static final double TOLERANCE = 2.0E-3;
    private static final long SETTLE_TICKS = 3;
    private static final int FULL_SIGNAL = 15;
    private static final double CLOG_PER_SERVICE_STEP = 0.15;

    private UnitTests() {
    }

    static void mediaFilterRemovesSolidsAndClogs(GameTestHelper helper) {
        MediaFilterUnit.Definition definition = definition(helper);
        NetworkSettings settings = settings(helper);
        BlockPos controller = new BlockPos(5, 3, 2);
        BlockPos inlet = new BlockPos(4, 2, 2);
        BlockPos outlet = new BlockPos(6, 2, 2);
        BlockPos dirtyTank = new BlockPos(1, 2, 2);
        BlockPos pumpPos = new BlockPos(2, 2, 2);
        BlockPos cleanTank = new BlockPos(8, 2, 2);
        buildFilter(helper, new BlockPos(4, 1, 1), controller, inlet, outlet);
        helper.setBlock(dirtyTank, ModBlocks.TANK.get());
        helper.setBlock(pumpPos, pump(Direction.EAST));
        helper.setBlock(new BlockPos(3, 2, 2), ModBlocks.PIPE.get());
        helper.setBlock(new BlockPos(7, 2, 2), ModBlocks.PIPE.get());
        helper.setBlock(cleanTank, ModBlocks.TANK.get());

        float dirtySolids = (float) (CLOG_PER_SERVICE_STEP * definition.solidsCapacityPerBlock()
                / (settings.pumpRate() * definition.removal()));
        Composition dirty = Composition.PURE.with(Axis.SOLIDS, dirtySolids).with(Axis.IONS, 80.0F);
        double[] earlyCap = new double[1];
        helper.runAtTickTime(SETTLE_TICKS, () -> {
            form(helper, controller);
            node(helper, dirtyTank, TankNode.class).setContents(settings.tankCapacity(), dirty);
            helper.setBlock(pumpPos.above(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAtTickTime(75, () -> {
            UnitRuntime runtime = runtime(helper, controller);
            MediaFilterUnit filter = filter(helper, runtime);
            TankNode clean = node(helper, cleanTank, TankNode.class);
            helper.assertTrue(clean.volume() > 0.0, "no filtered water reached the clean tank");
            helper.assertTrue(filter.clog() > 0.0 && filter.clog() < definition.clogThreshold(),
                    "early clog was " + filter.clog());
            assertClose(helper, clean.composition().ppm(Axis.SOLIDS), dirtySolids * (1.0 - definition.removal()), "filtered solids");
            assertClose(helper, clean.composition().ppm(Axis.IONS), dirty.ppm(Axis.IONS), "untouched ions");
            assertClose(helper, runtime.flowCap(PortRole.IN), definition.baseFlow() * (1.0 - filter.clog()), "flow cap");
            earlyCap[0] = runtime.flowCap(PortRole.IN);
        });
        helper.runAtTickTime(380, () -> {
            UnitRuntime runtime = runtime(helper, controller);
            MediaFilterUnit filter = filter(helper, runtime);
            double clog = filter.clog();
            helper.assertTrue(clog > definition.clogThreshold(), "late clog was only " + clog);
            double cap = runtime.flowCap(PortRole.IN);
            helper.assertTrue(cap < earlyCap[0], "flow cap did not fall");
            assertClose(helper, cap, definition.baseFlow() * (1.0 - clog), "late flow cap");
            PumpNode pump = node(helper, pumpPos, PumpNode.class);
            helper.assertTrue(pump.movedThisStep() < settings.pumpRate() && pump.movedThisStep() <= definition.baseFlow() * (1.0 - clog) + 400.0,
                    "pump still moved " + pump.movedThisStep() + " through a clogged filter");
            helper.assertTrue(filter.removalAt(clog) < definition.removal(), "removal did not degrade past the threshold");
            double inSolids = runtime.lastInput().composition().ppm(Axis.SOLIDS);
            double outSolids = runtime.lastOutput().composition().ppm(Axis.SOLIDS);
            double observedRemoval = 1.0 - outSolids / inSolids;
            helper.assertTrue(observedRemoval < definition.removal() - 0.01 && observedRemoval >= definition.removalAtFullClog() - 0.01,
                    "observed removal past the threshold was " + observedRemoval);
            helper.succeed();
        });
    }

    static void backwashLowersClogAndFlushesSolids(GameTestHelper helper) {
        MediaFilterUnit.Definition definition = definition(helper);
        BlockPos controller = new BlockPos(5, 3, 2);
        BlockPos inlet = new BlockPos(4, 2, 2);
        BlockPos outlet = new BlockPos(6, 2, 2);
        BlockPos wasteTank = new BlockPos(3, 2, 2);
        BlockPos pumpPos = new BlockPos(7, 2, 2);
        BlockPos washTank = new BlockPos(8, 2, 2);
        buildFilter(helper, new BlockPos(4, 1, 1), controller, inlet, outlet);
        helper.setBlock(wasteTank, ModBlocks.TANK.get());
        helper.setBlock(pumpPos, pump(Direction.WEST));
        helper.setBlock(washTank, ModBlocks.TANK.get());

        double startClog = 0.6;
        helper.runAtTickTime(SETTLE_TICKS, () -> {
            form(helper, controller);
            runtime(helper, controller).state().set(MediaFilterUnit.CLOG, startClog);
            node(helper, washTank, TankNode.class).setContents(8000.0, Composition.PURE);
            helper.setBlock(pumpPos.above(), Blocks.REDSTONE_BLOCK);
        });
        helper.runAtTickTime(150, () -> {
            UnitRuntime runtime = runtime(helper, controller);
            MediaFilterUnit filter = filter(helper, runtime);
            assertClose(helper, filter.clog(), 0.0, "clog after backwash");
            TankNode waste = node(helper, wasteTank, TankNode.class);
            helper.assertTrue(waste.volume() > 0.0, "backwash water did not leave through IN");
            double flushedSolids = waste.volume() * waste.composition().ppm(Axis.SOLIDS);
            assertClose(helper, flushedSolids, startClog * definition.solidsCapacityPerBlock() * runtime.interiorVolume(),
                    "solids flushed out through IN");
            helper.assertTrue(waste.composition().ppm(Axis.SOLIDS) <= definition.backwashCarryPpm() * (1.0 + TOLERANCE),
                    "backwash carried more solids than its definition allows");
            helper.succeed();
        });
    }

    static void unitStateSurvivesReload(GameTestHelper helper) {
        BlockPos controller = new BlockPos(5, 3, 2);
        buildFilter(helper, new BlockPos(4, 1, 1), controller, new BlockPos(4, 2, 2), new BlockPos(6, 2, 2));
        helper.runAtTickTime(SETTLE_TICKS, () -> {
            form(helper, controller);
            ServerLevel level = helper.getLevel();
            BlockPos absolute = helper.absolutePos(controller);
            UnitControllerBlockEntity original = controllerEntity(helper, controller);
            original.runtime().state().set(MediaFilterUnit.CLOG, 0.37);

            CompoundTag saved = original.saveWithoutMetadata(level.registryAccess());
            UnitControllerBlockEntity restored = new UnitControllerBlockEntity(absolute, level.getBlockState(absolute));
            restored.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
            assertClose(helper, restored.runtime().state().get(MediaFilterUnit.CLOG, 0.0), 0.37, "restored clog");
            helper.assertTrue(restored.modules().getResource(UnitControllerBlockEntity.CORE_MODULE_SLOT).getItem() == ModItems.FILTER_MEDIA.get(),
                    "restored controller lost its core module");

            UnitManager manager = UnitManager.get(level);
            DataResult<Tag> encoded = UnitManager.CODEC.encodeStart(NbtOps.INSTANCE, manager);
            UnitManager decoded = UnitManager.CODEC.parse(NbtOps.INSTANCE, encoded.getOrThrow()).getOrThrow();
            UnitRecord record = decoded.recordOf(absolute);
            helper.assertTrue(record != null, "unit record was not saved");
            helper.assertValueEqual(record, manager.recordOf(absolute), "restored unit record");
            helper.assertValueEqual(decoded.controllerOf(helper.absolutePos(new BlockPos(4, 1, 1))), absolute, "restored member lookup");
            helper.assertValueEqual(record.interiorVolume(), 1, "interior volume");

            helper.setBlock(new BlockPos(4, 1, 1), Blocks.AIR);
            helper.assertTrue(manager.recordOf(absolute) == null, "breaking a casing did not unform the unit");
            helper.assertFalse(helper.getBlockState(controller).getValue(UnitShellBlock.FORMED), "controller still shows as formed");
            helper.assertValueEqual(manager.tryForm(level, absolute), FormResult.INCOMPLETE_SHELL, "forming a broken shell");
            helper.succeed();
        });
    }

    static void instrumentDrivesFilterRotation(GameTestHelper helper) {
        MediaFilterUnit.Definition definition = definition(helper);
        NetworkSettings settings = settings(helper);
        BlockPos firstController = new BlockPos(1, 2, 2);
        BlockPos firstInlet = new BlockPos(2, 2, 3);
        BlockPos firstOutlet = new BlockPos(2, 3, 2);
        BlockPos secondController = new BlockPos(5, 1, 7);
        BlockPos secondInlet = new BlockPos(4, 1, 6);
        BlockPos secondOutlet = new BlockPos(4, 2, 7);
        buildFilter(helper, new BlockPos(1, 1, 1), firstController, firstInlet, firstOutlet);
        buildFilter(helper, new BlockPos(3, 0, 6), secondController, secondInlet, secondOutlet);

        BlockPos instrumentPos = new BlockPos(3, 1, 4);
        BlockPos firstServiceValve = new BlockPos(3, 2, 4);
        BlockPos firstDrainValve = new BlockPos(2, 1, 4);
        BlockPos secondServiceValve = new BlockPos(4, 1, 4);
        BlockPos secondDrainValve = new BlockPos(3, 1, 5);
        BlockPos firstDrain = new BlockPos(2, 0, 4);
        BlockPos secondDrain = new BlockPos(2, 1, 5);
        BlockPos dirtyTank = new BlockPos(6, 2, 3);
        BlockPos pumpPos = new BlockPos(5, 2, 3);
        BlockPos cleanTank = new BlockPos(2, 5, 5);

        helper.setBlock(new BlockPos(2, 2, 4), ModBlocks.PIPE.get());
        helper.setBlock(firstServiceValve, valve(Direction.Axis.X).setValue(ValveBlock.INVERTED, true));
        helper.setBlock(firstDrainValve, valve(Direction.Axis.Y));
        helper.setBlock(firstDrain, ModBlocks.DRAIN.get());
        helper.setBlock(new BlockPos(4, 1, 5), ModBlocks.PIPE.get());
        helper.setBlock(secondServiceValve, valve(Direction.Axis.Z));
        helper.setBlock(secondDrainValve, valve(Direction.Axis.X).setValue(ValveBlock.INVERTED, true));
        helper.setBlock(secondDrain, ModBlocks.DRAIN.get());
        helper.setBlock(new BlockPos(4, 2, 4), ModBlocks.PIPE.get());
        helper.setBlock(new BlockPos(4, 1, 3), ModBlocks.PIPE.get());
        helper.setBlock(new BlockPos(4, 2, 3), ModBlocks.PIPE.get());
        helper.setBlock(pumpPos, pump(Direction.WEST));
        helper.setBlock(dirtyTank, ModBlocks.TANK.get());
        int[][] header = {{2, 4, 2}, {2, 4, 3}, {2, 4, 4}, {2, 4, 5}, {2, 4, 6}, {2, 4, 7}, {3, 4, 7}, {4, 4, 7}, {4, 3, 7}};
        for (int[] pipe : header) {
            helper.setBlock(new BlockPos(pipe[0], pipe[1], pipe[2]), ModBlocks.PIPE.get());
        }
        helper.setBlock(cleanTank, ModBlocks.TANK.get());
        helper.setBlock(instrumentPos, ModBlocks.INSTRUMENT.get().defaultBlockState().setValue(InstrumentBlock.FACING, Direction.NORTH));

        float dirtySolids = (float) (CLOG_PER_SERVICE_STEP * definition.solidsCapacityPerBlock()
                / (settings.pumpRate() * definition.removal()));
        Composition dirty = Composition.PURE.with(Axis.SOLIDS, dirtySolids);
        float switchPoint = 0.3F;
        helper.runAtTickTime(SETTLE_TICKS, () -> {
            form(helper, firstController);
            form(helper, secondController);
            InstrumentBlockEntity instrument = (InstrumentBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(instrumentPos));
            instrument.configure(Quantity.unitValue(MediaFilterUnit.CLOG), switchPoint, switchPoint + 0.001F);
            node(helper, dirtyTank, TankNode.class).setContents(settings.tankCapacity(), dirty);
            helper.setBlock(pumpPos.above(), Blocks.REDSTONE_BLOCK);
        });

        int[] switches = new int[1];
        int[] lastSignal = {-1};
        double[] peakClog = new double[2];
        double[] lowestClogAfterPeak = {Double.MAX_VALUE, Double.MAX_VALUE};
        int[] refills = new int[1];
        helper.onEachTick(() -> {
            if (helper.getTick() <= SETTLE_TICKS + 1) {
                return;
            }
            int signal = helper.getBlockState(instrumentPos).getValue(InstrumentBlock.POWER);
            if (lastSignal[0] >= 0 && (signal == 0) != (lastSignal[0] == 0)) {
                switches[0]++;
                boolean firstInBackwash = signal > 0;
                assertValve(helper, firstServiceValve, !firstInBackwash);
                assertValve(helper, firstDrainValve, firstInBackwash);
                assertValve(helper, secondServiceValve, firstInBackwash);
                assertValve(helper, secondDrainValve, !firstInBackwash);
            }
            lastSignal[0] = signal;
            BlockPos[] controllers = {firstController, secondController};
            for (int index = 0; index < controllers.length; index++) {
                double clog = filter(helper, runtime(helper, controllers[index])).clog();
                helper.assertTrue(clog < 0.95, "filter " + index + " clogged up to " + clog);
                if (clog > peakClog[index]) {
                    peakClog[index] = clog;
                    lowestClogAfterPeak[index] = clog;
                }
                lowestClogAfterPeak[index] = Math.min(lowestClogAfterPeak[index], clog);
            }
            if (helper.getTick() % 100 == 0) {
                node(helper, dirtyTank, TankNode.class).setContents(settings.tankCapacity(), dirty);
                TankNode clean = node(helper, cleanTank, TankNode.class);
                if (clean.volume() > 0.0) {
                    helper.assertTrue(clean.composition().ppm(Axis.SOLIDS) < dirtySolids * 0.2,
                            "clean tank holds " + clean.composition().ppm(Axis.SOLIDS) + " ppm solids");
                    refills[0]++;
                }
                clean.setContents(0.0, Composition.PURE);
            }
        });
        helper.runAtTickTime(790, () -> {
            helper.assertTrue(switches[0] >= 6, "instrument only switched " + switches[0] + " times");
            helper.assertTrue(refills[0] >= 3, "clean tank only filled in " + refills[0] + " periods");
            for (int index = 0; index < peakClog.length; index++) {
                helper.assertTrue(peakClog[index] > 0.05, "filter " + index + " was never in service");
                helper.assertTrue(lowestClogAfterPeak[index] < peakClog[index] - 0.02, "filter " + index + " was never backwashed");
            }
            helper.assertTrue(node(helper, firstDrain, DrainNode.class).voidedInTotal() > 0.0, "first filter never drained backwash water");
            helper.assertTrue(node(helper, secondDrain, DrainNode.class).voidedInTotal() > 0.0, "second filter never drained backwash water");
            helper.succeed();
        });
    }

    static void portServesPlainFluidHandlers(GameTestHelper helper) {
        BlockPos portPos = new BlockPos(2, 2, 2);
        helper.setBlock(portPos, ModBlocks.PORT.get());
        helper.runAtTickTime(SETTLE_TICKS, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos absolute = helper.absolutePos(portPos);
            ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, absolute, Direction.UP);
            helper.assertTrue(handler != null, "port exposes no fluid handler");
            PortNode node = node(helper, portPos, PortNode.class);
            Composition vanilla = WaterData.vanillaWater().orElseThrow(() -> helper.assertionException("no vanilla water profile"));

            try (Transaction transaction = Transaction.openRoot()) {
                helper.assertValueEqual(handler.insert(FluidResource.of(Fluids.WATER), 600, transaction), 600, "aborted insert");
            }
            assertClose(helper, node.volume(), 0.0, "volume after an aborted insert");

            try (Transaction transaction = Transaction.openRoot()) {
                helper.assertValueEqual(handler.insert(FluidResource.of(Fluids.WATER), 600, transaction), 600, "inserted vanilla water");
                helper.assertValueEqual(handler.insert(FluidResource.of(Fluids.LAVA), 600, transaction), 0, "inserted lava");
                transaction.commit();
            }
            assertClose(helper, node.volume(), 600.0, "volume after inserting water");
            assertClose(helper, node.composition().ppm(Axis.SOLIDS), vanilla.ppm(Axis.SOLIDS), "vanilla water solids");

            FluidStacksResourceHandler plainTank = new FluidStacksResourceHandler(1, 10000);
            FluidResource firstDrawn = handler.getResource(0);
            helper.assertValueEqual(handler.getAmountAsInt(0), 600, "reported amount");
            try (Transaction transaction = Transaction.openRoot()) {
                int extracted = handler.extract(firstDrawn, 250, transaction);
                helper.assertValueEqual(plainTank.insert(firstDrawn, extracted, transaction), 250, "moved into a plain tank");
                transaction.commit();
            }

            Composition nearlySame = vanilla.with(Axis.SOLIDS, vanilla.ppm(Axis.SOLIDS) * 1.02F);
            try (Transaction transaction = Transaction.openRoot()) {
                FluidResource processWater = FluidResource.of(ProcessWater.stack(1, nearlySame));
                helper.assertValueEqual(handler.insert(processWater, 300, transaction), 300, "inserted process water");
                transaction.commit();
            }
            helper.assertFalse(node.composition().equals(vanilla), "exact composition did not change");
            FluidResource secondDrawn = handler.getResource(0);
            helper.assertValueEqual(secondDrawn, firstDrawn, "quantised resource after a small change");
            try (Transaction transaction = Transaction.openRoot()) {
                int extracted = handler.extract(secondDrawn, 400, transaction);
                helper.assertValueEqual(plainTank.insert(secondDrawn, extracted, transaction), 400, "moved the second draw");
                transaction.commit();
            }
            helper.assertValueEqual(plainTank.getAmountAsInt(0), 650, "merged stack in the plain tank");
            assertClose(helper, node.volume(), 250.0, "volume left in the port");

            PortBlockEntity port = (PortBlockEntity) level.getBlockEntity(absolute);
            port.configure(PortMode.FLUID, PortDirection.OUT_OF_NETWORK, PortRole.IN);
            try (Transaction transaction = Transaction.openRoot()) {
                helper.assertValueEqual(handler.insert(FluidResource.of(Fluids.WATER), 100, transaction), 0, "insert into an output port");
            }
            helper.succeed();
        });
    }

    static void screensBuildAndRpcMethodsResolve(GameTestHelper helper) {
        BlockPos controller = new BlockPos(5, 3, 2);
        BlockPos inlet = new BlockPos(4, 2, 2);
        buildFilter(helper, new BlockPos(4, 1, 1), controller, inlet, new BlockPos(6, 2, 2));
        BlockPos[] machines = {controller, inlet, new BlockPos(1, 2, 5), new BlockPos(2, 2, 5), new BlockPos(3, 2, 5), new BlockPos(1, 2, 6)};
        helper.setBlock(machines[2], ModBlocks.TANK.get());
        helper.setBlock(machines[3], pump(Direction.EAST));
        helper.setBlock(machines[4], valve(Direction.Axis.X));
        helper.setBlock(machines[5], ModBlocks.INSTRUMENT.get().defaultBlockState().setValue(InstrumentBlock.FACING, Direction.NORTH));
        helper.runAtTickTime(SETTLE_TICKS, () -> {
            form(helper, controller);
            Player player = helper.makeMockPlayer(GameType.CREATIVE);
            for (BlockPos machine : machines) {
                BlockPos absolute = helper.absolutePos(machine);
                BlockState state = helper.getLevel().getBlockState(absolute);
                ManagedBlockEntity entity = (ManagedBlockEntity) helper.getLevel().getBlockEntity(absolute);
                BlockUIMenuType.BlockUI blockUi = (BlockUIMenuType.BlockUI) state.getBlock();
                helper.assertTrue(entity.createUI(blockUi.createUIHolder(player, absolute, state)) != null, "no screen for " + state);
                helper.assertTrue(entity.getSyncStorage().getSyncFields().length > 0, "no synced fields on " + state);
            }
            assertRpc(helper, port(helper, inlet), PortBlockEntity.CYCLE_MODE, PortBlockEntity.CYCLE_DIRECTION,
                    PortBlockEntity.CYCLE_ROLE, PortBlockEntity.SET_FILTER);
            assertRpc(helper, (ManagedBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(machines[4])), ValveBlockEntity.SET_INVERTED);
            assertRpc(helper, (ManagedBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(machines[5])),
                    InstrumentBlockEntity.CYCLE_QUANTITY, InstrumentBlockEntity.SET_RANGE);
            helper.succeed();
        });
    }

    private static void assertRpc(GameTestHelper helper, ManagedBlockEntity entity, String... methods) {
        for (String method : methods) {
            helper.assertTrue(entity.getRPCMethod(entity, method) != null, "no RPC method " + method + " on " + entity.getBlockState());
        }
    }

    private static void assertValve(GameTestHelper helper, BlockPos valvePos, boolean expectedOpen) {
        BlockState state = helper.getBlockState(valvePos);
        boolean powered = state.getValue(ValveBlock.POWER) == FULL_SIGNAL;
        boolean unpowered = state.getValue(ValveBlock.POWER) == 0;
        boolean inverted = state.getValue(ValveBlock.INVERTED);
        boolean open = inverted ? unpowered : powered;
        boolean shut = inverted ? powered : unpowered;
        helper.assertTrue(expectedOpen ? open : shut, "valve at " + valvePos + " is in the wrong position");
    }

    private static void buildFilter(GameTestHelper helper, BlockPos corner, BlockPos controller, BlockPos inlet, BlockPos outlet) {
        for (BlockPos pos : BlockPos.betweenClosed(corner, corner.offset(2, 2, 2))) {
            if (!pos.equals(corner.offset(1, 1, 1))) {
                helper.setBlock(pos.immutable(), ModBlocks.UNIT_CASING.get());
            }
        }
        helper.setBlock(controller, ModBlocks.UNIT_CONTROLLER.get());
        helper.setBlock(inlet, ModBlocks.PORT.get());
        helper.setBlock(outlet, ModBlocks.PORT.get());
        port(helper, inlet).configure(PortMode.FLUID, PortDirection.BOTH, PortRole.IN);
        port(helper, outlet).configure(PortMode.FLUID, PortDirection.BOTH, PortRole.OUT);
        controllerEntity(helper, controller).modules().set(
                UnitControllerBlockEntity.CORE_MODULE_SLOT, ItemResource.of(ModItems.FILTER_MEDIA.get()), 1);
    }

    private static void form(GameTestHelper helper, BlockPos controller) {
        FormResult result = UnitManager.get(helper.getLevel()).tryForm(helper.getLevel(), helper.absolutePos(controller));
        helper.assertValueEqual(result, FormResult.FORMED, "forming the unit at " + controller);
        helper.assertTrue(helper.getBlockState(controller).getValue(UnitShellBlock.FORMED), "controller does not show as formed");
    }

    private static PortBlockEntity port(GameTestHelper helper, BlockPos pos) {
        return (PortBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    private static UnitControllerBlockEntity controllerEntity(GameTestHelper helper, BlockPos pos) {
        return (UnitControllerBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos));
    }

    private static UnitRuntime runtime(GameTestHelper helper, BlockPos controller) {
        return controllerEntity(helper, controller).runtime();
    }

    private static MediaFilterUnit filter(GameTestHelper helper, UnitRuntime runtime) {
        if (!(runtime.unit() instanceof MediaFilterUnit filter)) {
            throw helper.assertionException("controller runs no media filter");
        }
        return filter;
    }

    private static MediaFilterUnit.Definition definition(GameTestHelper helper) {
        return (MediaFilterUnit.Definition) UnitDefinitions.definitionOf(MediaFilterUnit.TYPE)
                .orElseThrow(() -> helper.assertionException("media filter definition did not load"));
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

    private static <T extends Node> T node(GameTestHelper helper, BlockPos pos, Class<T> type) {
        Node node = NetworkManager.get(helper.getLevel()).nodeAt(helper.absolutePos(pos));
        if (!type.isInstance(node)) {
            throw helper.assertionException("expected " + type.getSimpleName() + " at " + pos + " but found " + node);
        }
        return type.cast(node);
    }

    private static void assertClose(GameTestHelper helper, double actual, double expected, String name) {
        double allowed = TOLERANCE * Math.max(1.0, Math.abs(expected));
        helper.assertTrue(Math.abs(actual - expected) <= allowed, name + " was " + actual + " but expected " + expected);
    }
}
