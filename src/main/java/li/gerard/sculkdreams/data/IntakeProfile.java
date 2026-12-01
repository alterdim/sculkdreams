package li.gerard.sculkdreams.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import li.gerard.sculkdreams.composition.AxisValues;
import li.gerard.sculkdreams.composition.Composition;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.level.biome.Biome;

import java.util.List;

public record IntakeProfile(List<ExtraCodecs.TagOrElementLocation> biomes, Composition composition, WeatherFactors weather) {
    public static final Codec<IntakeProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.TAG_OR_ELEMENT_ID.listOf().optionalFieldOf("biomes", List.of()).forGetter(IntakeProfile::biomes),
            Composition.CODEC.fieldOf("composition").forGetter(IntakeProfile::composition),
            WeatherFactors.CODEC.optionalFieldOf("weather", WeatherFactors.NONE).forGetter(IntakeProfile::weather)
    ).apply(instance, IntakeProfile::new));

    public boolean isFallback() {
        return biomes.isEmpty();
    }

    public boolean namesBiome(Holder<Biome> biome) {
        for (ExtraCodecs.TagOrElementLocation entry : biomes) {
            if (!entry.tag() && biome.is(ResourceKey.create(Registries.BIOME, entry.id()))) {
                return true;
            }
        }
        return false;
    }

    public boolean namesTagOf(Holder<Biome> biome) {
        for (ExtraCodecs.TagOrElementLocation entry : biomes) {
            if (entry.tag() && biome.is(TagKey.create(Registries.BIOME, entry.id()))) {
                return true;
            }
        }
        return false;
    }

    public Composition compositionIn(Weather weather) {
        return switch (weather) {
            case CLEAR -> composition;
            case RAIN -> composition.scaled(this.weather.rain());
            case THUNDER -> composition.scaled(this.weather.thunder());
        };
    }

    public record WeatherFactors(AxisValues rain, AxisValues thunder) {
        private static final AxisValues UNCHANGED = AxisValues.filled(1.0F);
        public static final WeatherFactors NONE = new WeatherFactors(UNCHANGED, UNCHANGED);

        public static final Codec<WeatherFactors> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                AxisValues.codec(1.0F).optionalFieldOf("rain", UNCHANGED).forGetter(WeatherFactors::rain),
                AxisValues.codec(1.0F).optionalFieldOf("thunder", UNCHANGED).forGetter(WeatherFactors::thunder)
        ).apply(instance, WeatherFactors::new));
    }
}
