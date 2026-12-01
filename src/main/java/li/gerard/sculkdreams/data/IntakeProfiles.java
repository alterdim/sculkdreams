package li.gerard.sculkdreams.data;

import li.gerard.sculkdreams.composition.Composition;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.Biome;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

public final class IntakeProfiles {
    public static final IntakeProfiles EMPTY = new IntakeProfiles(Map.of());

    private final List<IntakeProfile> profilesInIdOrder;
    private final Map<Holder<Biome>, Optional<IntakeProfile>> profileByBiome = new HashMap<>();

    public IntakeProfiles(Map<Identifier, IntakeProfile> profiles) {
        this.profilesInIdOrder = profiles.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(Map.Entry::getValue)
                .toList();
    }

    public int size() {
        return profilesInIdOrder.size();
    }

    public Optional<IntakeProfile> profileFor(Holder<Biome> biome) {
        return profileByBiome.computeIfAbsent(biome, this::findProfile);
    }

    public Optional<Composition> compositionFor(Holder<Biome> biome, Weather weather) {
        return profileFor(biome).map(profile -> profile.compositionIn(weather));
    }

    private Optional<IntakeProfile> findProfile(Holder<Biome> biome) {
        return first(profile -> profile.namesBiome(biome))
                .or(() -> first(profile -> profile.namesTagOf(biome)))
                .or(() -> first(IntakeProfile::isFallback));
    }

    private Optional<IntakeProfile> first(Predicate<IntakeProfile> condition) {
        return profilesInIdOrder.stream().filter(condition).findFirst();
    }
}
