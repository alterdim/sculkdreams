package li.gerard.sculkdreams.composition;

import li.gerard.sculkdreams.data.WaterData;

import java.util.Arrays;
import java.util.Optional;

public final class CompositionReadout {
    public static final int LENGTH = 2 * Axis.COUNT + 3;
    public static float[] empty() {
        return new float[LENGTH];
    }

    private static final int PPM_OFFSET = Axis.COUNT;
    private static final int GRADE_INDEX = 2 * Axis.COUNT;
    private static final int PH_INDEX = GRADE_INDEX + 1;
    private static final int TEMP_INDEX = GRADE_INDEX + 2;
    private static final float ROUNDING = 100.0F;
    private static final float[] SCRATCH = new float[LENGTH];

    private CompositionReadout() {
    }

    public static float round(double value) {
        return Math.round(value * ROUNDING) / ROUNDING;
    }

    public static float[] refreshed(float[] previous, CompositionBuffer composition, boolean hasFluid) {
        float[] readout = SCRATCH;
        Arrays.fill(readout, 0.0F);
        if (hasFluid) {
            Optional<QuantisationScale> scale = WaterData.quantisationScale();
            for (Axis axis : Axis.VALUES) {
                float ppm = composition.ppm(axis);
                readout[axis.ordinal()] = round(scale.map(present -> present.position(ppm)).orElse(0.0F));
                readout[PPM_OFFSET + axis.ordinal()] = round(ppm);
            }
            readout[GRADE_INDEX] = WaterData.gradeTable().gradeOf(composition);
            readout[PH_INDEX] = round(composition.pH());
            readout[TEMP_INDEX] = round(composition.tempC());
        }
        return Arrays.equals(previous, readout) ? previous : readout.clone();
    }

    public static float level(float[] readout, Axis axis) {
        return readout.length == LENGTH ? readout[axis.ordinal()] : 0.0F;
    }

    public static float ppm(float[] readout, Axis axis) {
        return readout.length == LENGTH ? readout[PPM_OFFSET + axis.ordinal()] : 0.0F;
    }

    public static int grade(float[] readout) {
        return readout.length == LENGTH ? Math.round(readout[GRADE_INDEX]) : 0;
    }

    public static float pH(float[] readout) {
        return readout.length == LENGTH ? readout[PH_INDEX] : 0.0F;
    }

    public static float tempC(float[] readout) {
        return readout.length == LENGTH ? readout[TEMP_INDEX] : 0.0F;
    }
}
