package li.gerard.sculkdreams.registry;

import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.fluid.ProcessWaterFluid;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModFluids {
    private static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, SculkDreams.MODID);
    private static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, SculkDreams.MODID);

    public static final DeferredHolder<FluidType, FluidType> PROCESS_WATER_TYPE = FLUID_TYPES.register(
            "process_water", () -> new FluidType(FluidType.Properties.create()));
    public static final DeferredHolder<Fluid, ProcessWaterFluid> PROCESS_WATER = FLUIDS.register(
            "process_water", ProcessWaterFluid::new);

    private ModFluids() {
    }

    public static void register(IEventBus modEventBus) {
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
    }
}
