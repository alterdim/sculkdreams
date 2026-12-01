package li.gerard.sculkdreams.composition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record QuantisationScale(int steps, float minPpm, float maxPpm, float phStep, float tempStepC) {
    public static final Codec<QuantisationScale> CODEC = RecordCodecBuilder.<QuantisationScale>create(instance -> instance.group(
            Codec.intRange(3, 4096).fieldOf("steps").forGetter(QuantisationScale::steps),
            Codec.floatRange(Float.MIN_NORMAL, Float.MAX_VALUE).fieldOf("min_ppm").forGetter(QuantisationScale::minPpm),
            Codec.floatRange(Float.MIN_NORMAL, Float.MAX_VALUE).fieldOf("max_ppm").forGetter(QuantisationScale::maxPpm),
            Codec.floatRange(Float.MIN_NORMAL, Float.MAX_VALUE).fieldOf("ph_step").forGetter(QuantisationScale::phStep),
            Codec.floatRange(Float.MIN_NORMAL, Float.MAX_VALUE).fieldOf("temp_step_c").forGetter(QuantisationScale::tempStepC)
    ).apply(instance, QuantisationScale::new)).validate(QuantisationScale::requireAscendingRange);

    public Composition quantise(Composition composition) {
        float[] ppm = composition.ppm();
        for (int index = 0; index < Axis.COUNT; index++) {
            ppm[index] = quantisePpm(ppm[index]);
        }
        return new Composition(ppm, snap(composition.pH(), phStep), snap(composition.tempC(), tempStepC));
    }

    public float quantisePpm(float ppm) {
        return ppmOfLevel(levelOf(ppm));
    }

    public int levelOf(float ppm) {
        if (!(ppm > 0.0F)) {
            return 0;
        }
        double position = Math.log(ppm / (double) minPpm) / Math.log(maxPpm / (double) minPpm);
        long level = Math.round(position * (steps - 2)) + 1;
        return (int) Math.clamp(level, 0, steps - 1);
    }

    public float ppmOfLevel(int level) {
        if (level <= 0) {
            return 0.0F;
        }
        double position = (Math.min(level, steps - 1) - 1) / (double) (steps - 2);
        return (float) (minPpm * Math.pow(maxPpm / (double) minPpm, position));
    }

    public float position(float ppm) {
        if (!(ppm > minPpm)) {
            return 0.0F;
        }
        double position = Math.log(ppm / (double) minPpm) / Math.log(maxPpm / (double) minPpm);
        return (float) Math.min(position, 1.0);
    }

    private static float snap(float value, float step) {
        return Math.round(value / step) * step;
    }

    private static DataResult<QuantisationScale> requireAscendingRange(QuantisationScale scale) {
        if (scale.maxPpm <= scale.minPpm) {
            return DataResult.error(() -> "max_ppm must be greater than min_ppm");
        }
        return DataResult.success(scale);
    }
}
