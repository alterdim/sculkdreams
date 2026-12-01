package li.gerard.sculkdreams.unit;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;

public record UnitType<D>(Identifier id, Codec<D> definitionCodec, Factory<D> factory) {
    @FunctionalInterface
    public interface Factory<D> {
        ProcessUnit create(D definition, UnitState state, int interiorVolume);
    }

    @SuppressWarnings("unchecked")
    ProcessUnit createUnchecked(Object definition, UnitState state, int interiorVolume) {
        return factory.create((D) definition, state, interiorVolume);
    }
}
