package li.gerard.sculkdreams.registry;

import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.composition.Composition;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    private static final DeferredRegister.DataComponents DATA_COMPONENTS = DeferredRegister.createDataComponents(
            Registries.DATA_COMPONENT_TYPE, SculkDreams.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Composition>> COMPOSITION = DATA_COMPONENTS.registerComponentType(
            "composition", builder -> builder.persistent(Composition.CODEC).networkSynchronized(Composition.STREAM_CODEC));

    private ModDataComponents() {
    }

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }
}
