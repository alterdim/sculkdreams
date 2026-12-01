package li.gerard.sculkdreams.composition;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;

import java.util.Arrays;

public record Composition(float[] ppm, float pH, float tempC) {
    public static final float NEUTRAL_PH = 7.0F;
    public static final float AMBIENT_TEMP_C = 20.0F;
    public static final Composition PURE = new Composition(new float[Axis.COUNT], NEUTRAL_PH, AMBIENT_TEMP_C);

    private static final Codec<AxisValues> PPM_CODEC = AxisValues.codec(0.0F).validate(Composition::requireNonNegative);

    public static final Codec<Composition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            PPM_CODEC.optionalFieldOf("ppm", AxisValues.filled(0.0F)).forGetter(composition -> AxisValues.copyOf(composition.ppm)),
            Codec.FLOAT.optionalFieldOf("ph", NEUTRAL_PH).forGetter(Composition::pH),
            Codec.FLOAT.optionalFieldOf("temp_c", AMBIENT_TEMP_C).forGetter(Composition::tempC)
    ).apply(instance, (ppm, pH, tempC) -> new Composition(ppm.toArray(), pH, tempC)));

    public static final StreamCodec<ByteBuf, Composition> STREAM_CODEC = StreamCodec.of(Composition::write, Composition::read);

    public Composition {
        if (ppm.length != Axis.COUNT) {
            throw new IllegalArgumentException("Expected " + Axis.COUNT + " axis values but got " + ppm.length);
        }
        ppm = ppm.clone();
    }

    public static Composition mix(Composition first, double firstVolume, Composition second, double secondVolume) {
        CompositionBuffer buffer = new CompositionBuffer();
        buffer.set(first);
        buffer.mixIn(firstVolume, second, secondVolume);
        return buffer.toComposition();
    }

    @Override
    public float[] ppm() {
        return ppm.clone();
    }

    public float ppm(Axis axis) {
        return ppm[axis.ordinal()];
    }

    public Composition with(Axis axis, float value) {
        float[] changed = ppm.clone();
        changed[axis.ordinal()] = value;
        return new Composition(changed, pH, tempC);
    }

    public Composition scaled(AxisValues factors) {
        float[] changed = ppm.clone();
        for (int index = 0; index < Axis.COUNT; index++) {
            changed[index] *= factors.get(index);
        }
        return new Composition(changed, pH, tempC);
    }

    float[] rawPpm() {
        return ppm;
    }

    private static DataResult<AxisValues> requireNonNegative(AxisValues values) {
        for (Axis axis : Axis.VALUES) {
            float value = values.get(axis);
            if (!(value >= 0.0F) || Float.isInfinite(value)) {
                return DataResult.error(() -> "ppm of " + axis.getSerializedName() + " must be a finite non-negative number");
            }
        }
        return DataResult.success(values);
    }

    private static void write(ByteBuf buffer, Composition composition) {
        for (int index = 0; index < Axis.COUNT; index++) {
            buffer.writeFloat(composition.ppm[index]);
        }
        buffer.writeFloat(composition.pH);
        buffer.writeFloat(composition.tempC);
    }

    private static Composition read(ByteBuf buffer) {
        float[] ppm = new float[Axis.COUNT];
        for (int index = 0; index < Axis.COUNT; index++) {
            ppm[index] = buffer.readFloat();
        }
        return new Composition(ppm, buffer.readFloat(), buffer.readFloat());
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Composition that
                && Arrays.equals(ppm, that.ppm)
                && Float.compare(pH, that.pH) == 0
                && Float.compare(tempC, that.tempC) == 0;
    }

    @Override
    public int hashCode() {
        return 31 * (31 * Arrays.hashCode(ppm) + Float.hashCode(pH)) + Float.hashCode(tempC);
    }

    @Override
    public String toString() {
        return "Composition[ppm=" + AxisValues.copyOf(ppm) + ", pH=" + pH + ", tempC=" + tempC + "]";
    }
}
