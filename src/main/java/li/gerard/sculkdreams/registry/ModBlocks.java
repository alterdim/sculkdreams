package li.gerard.sculkdreams.registry;

import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.block.DrainBlock;
import li.gerard.sculkdreams.block.InstrumentBlock;
import li.gerard.sculkdreams.block.IntakeBlock;
import li.gerard.sculkdreams.block.PipeBlock;
import li.gerard.sculkdreams.block.PortBlock;
import li.gerard.sculkdreams.block.PumpBlock;
import li.gerard.sculkdreams.block.TankBlock;
import li.gerard.sculkdreams.block.UnitCasingBlock;
import li.gerard.sculkdreams.block.UnitControllerBlock;
import li.gerard.sculkdreams.block.ValveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Function;

public final class ModBlocks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SculkDreams.MODID);

    public static final DeferredBlock<PipeBlock> PIPE = machine("pipe", PipeBlock::new);
    public static final DeferredBlock<TankBlock> TANK = machine("tank", TankBlock::new);
    public static final DeferredBlock<IntakeBlock> INTAKE = machine("intake", IntakeBlock::new);
    public static final DeferredBlock<DrainBlock> DRAIN = machine("drain", DrainBlock::new);
    public static final DeferredBlock<PumpBlock> PUMP = machine("pump", PumpBlock::new);
    public static final DeferredBlock<ValveBlock> VALVE = machine("valve", ValveBlock::new);
    public static final DeferredBlock<PortBlock> PORT = machine("port", PortBlock::new);
    public static final DeferredBlock<InstrumentBlock> INSTRUMENT = machine("instrument", InstrumentBlock::new);
    public static final DeferredBlock<UnitCasingBlock> UNIT_CASING = machine("unit_casing", UnitCasingBlock::new);
    public static final DeferredBlock<UnitControllerBlock> UNIT_CONTROLLER = machine("unit_controller", UnitControllerBlock::new);

    private ModBlocks() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }

    private static <B extends Block> DeferredBlock<B> machine(String name, Function<BlockBehaviour.Properties, B> factory) {
        DeferredBlock<B> block = BLOCKS.registerBlock(name, factory, properties -> properties
                .mapColor(MapColor.METAL)
                .strength(3.0F, 6.0F)
                .sound(SoundType.METAL));
        ModItems.registerBlockItem(block);
        return block;
    }
}
