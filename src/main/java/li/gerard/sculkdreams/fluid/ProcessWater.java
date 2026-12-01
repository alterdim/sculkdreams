package li.gerard.sculkdreams.fluid;

import li.gerard.sculkdreams.composition.Composition;
import li.gerard.sculkdreams.data.WaterData;
import li.gerard.sculkdreams.registry.ModDataComponents;
import li.gerard.sculkdreams.registry.ModFluids;
import net.neoforged.neoforge.fluids.FluidStack;

public final class ProcessWater {
    private ProcessWater() {
    }

    public static FluidStack stack(int millibuckets, Composition composition) {
        FluidStack stack = new FluidStack(ModFluids.PROCESS_WATER.get(), millibuckets);
        stack.set(ModDataComponents.COMPOSITION.get(), composition);
        return stack;
    }

    public static FluidStack quantisedStack(int millibuckets, Composition composition) {
        return stack(millibuckets, WaterData.quantise(composition));
    }

    public static boolean isProcessWater(FluidStack stack) {
        return stack.getFluid() == ModFluids.PROCESS_WATER.get();
    }

    public static Composition compositionOf(FluidStack stack) {
        Composition composition = stack.getComponents().get(ModDataComponents.COMPOSITION.get());
        return composition != null ? composition : Composition.PURE;
    }
}
