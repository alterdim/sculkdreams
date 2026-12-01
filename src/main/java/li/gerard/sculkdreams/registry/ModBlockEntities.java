package li.gerard.sculkdreams.registry;

import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.blockentity.InstrumentBlockEntity;
import li.gerard.sculkdreams.blockentity.PortBlockEntity;
import li.gerard.sculkdreams.blockentity.PortMode;
import li.gerard.sculkdreams.blockentity.PumpBlockEntity;
import li.gerard.sculkdreams.blockentity.TankBlockEntity;
import li.gerard.sculkdreams.blockentity.UnitControllerBlockEntity;
import li.gerard.sculkdreams.blockentity.ValveBlockEntity;
import li.gerard.sculkdreams.unit.UnitManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModBlockEntities {
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES = DeferredRegister.create(
            Registries.BLOCK_ENTITY_TYPE, SculkDreams.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TankBlockEntity>> TANK =
            register("tank", TankBlockEntity::new, ModBlocks.TANK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PumpBlockEntity>> PUMP =
            register("pump", PumpBlockEntity::new, ModBlocks.PUMP);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ValveBlockEntity>> VALVE =
            register("valve", ValveBlockEntity::new, ModBlocks.VALVE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PortBlockEntity>> PORT =
            register("port", PortBlockEntity::new, ModBlocks.PORT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<InstrumentBlockEntity>> INSTRUMENT =
            register("instrument", InstrumentBlockEntity::new, ModBlocks.INSTRUMENT);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<UnitControllerBlockEntity>> UNIT_CONTROLLER =
            register("unit_controller", UnitControllerBlockEntity::new, ModBlocks.UNIT_CONTROLLER);

    private ModBlockEntities() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITY_TYPES.register(modEventBus);
        modEventBus.addListener(ModBlockEntities::registerCapabilities);
    }

    private static <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> register(
            String name, BlockEntityType.BlockEntitySupplier<T> factory, Supplier<? extends Block> block) {
        return BLOCK_ENTITY_TYPES.register(name, () -> new BlockEntityType<>(factory, block.get()));
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, PORT.get(), (port, side) -> {
            if (port.mode() != PortMode.FLUID || !(port.getLevel() instanceof ServerLevel level) || port.isOnFormedUnit()) {
                return null;
            }
            return port.fluidHandler(level);
        });
        event.registerBlockEntity(Capabilities.Item.BLOCK, PORT.get(), (port, side) -> {
            if (port.mode() != PortMode.ITEM || !(port.getLevel() instanceof ServerLevel level)) {
                return null;
            }
            BlockPos controller = UnitManager.get(level).controllerOf(port.getBlockPos());
            if (controller != null && level.isLoaded(controller)
                    && level.getBlockEntity(controller) instanceof UnitControllerBlockEntity unit) {
                return unit.modules();
            }
            return null;
        });
    }
}
