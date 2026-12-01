package li.gerard.sculkdreams.composition;

import com.mojang.serialization.Codec;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

public final class AxisValues {
    private final float[] values;

    private AxisValues(float[] values) {
        this.values = values;
    }

    public static AxisValues filled(float value) {
        float[] values = new float[Axis.COUNT];
        Arrays.fill(values, value);
        return new AxisValues(values);
    }

    public static AxisValues copyOf(float[] values) {
        return new AxisValues(Arrays.copyOf(values, Axis.COUNT));
    }

    public static Codec<AxisValues> codec(float defaultValue) {
        return Codec.unboundedMap(Axis.CODEC, Codec.FLOAT).xmap(
                map -> fromMap(map, defaultValue),
                values -> values.toMap(defaultValue));
    }

    public float get(Axis axis) {
        return values[axis.ordinal()];
    }

    public float get(int axisIndex) {
        return values[axisIndex];
    }

    public float[] toArray() {
        return values.clone();
    }

    private static AxisValues fromMap(Map<Axis, Float> map, float defaultValue) {
        float[] values = new float[Axis.COUNT];
        Arrays.fill(values, defaultValue);
        map.forEach((axis, value) -> values[axis.ordinal()] = value);
        return new AxisValues(values);
    }

    private Map<Axis, Float> toMap(float defaultValue) {
        Map<Axis, Float> map = new EnumMap<>(Axis.class);
        for (Axis axis : Axis.VALUES) {
            float value = values[axis.ordinal()];
            if (Float.compare(value, defaultValue) != 0) {
                map.put(axis, value);
            }
        }
        return map;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof AxisValues that && Arrays.equals(values, that.values);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(values);
    }

    @Override
    public String toString() {
        return toMap(Float.NaN).toString();
    }
}
