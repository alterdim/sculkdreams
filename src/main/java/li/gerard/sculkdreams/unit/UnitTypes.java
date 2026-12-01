package li.gerard.sculkdreams.unit;

import li.gerard.sculkdreams.registry.ModItems;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public final class UnitTypes {
    private static final List<Entry> ENTRIES = new ArrayList<>();

    static {
        register(ModItems.FILTER_MEDIA, MediaFilterUnit.TYPE);
    }

    private UnitTypes() {
    }

    public static void register(Supplier<? extends Item> coreModule, UnitType<?> type) {
        ENTRIES.add(new Entry(coreModule, type));
    }

    public static Optional<UnitType<?>> forCoreModule(ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        for (Entry entry : ENTRIES) {
            if (stack.is(entry.coreModule().get())) {
                return Optional.of(entry.type());
            }
        }
        return Optional.empty();
    }

    public static Optional<UnitType<?>> byId(Identifier id) {
        for (Entry entry : ENTRIES) {
            if (entry.type().id().equals(id)) {
                return Optional.of(entry.type());
            }
        }
        return Optional.empty();
    }

    public static Optional<ProcessUnit> create(ItemStack coreModule, UnitState state, int interiorVolume) {
        return forCoreModule(coreModule).flatMap(type -> UnitDefinitions.definitionOf(type)
                .map(definition -> type.createUnchecked(definition, state, interiorVolume)));
    }

    private record Entry(Supplier<? extends Item> coreModule, UnitType<?> type) {
    }
}
