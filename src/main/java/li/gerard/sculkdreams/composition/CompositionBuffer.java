package li.gerard.sculkdreams.composition;

import java.util.Arrays;

public final class CompositionBuffer {
    private final float[] ppm = new float[Axis.COUNT];
    private float pH = Composition.NEUTRAL_PH;
    private float tempC = Composition.AMBIENT_TEMP_C;

    public void set(Composition composition) {
        System.arraycopy(composition.rawPpm(), 0, ppm, 0, Axis.COUNT);
        pH = composition.pH();
        tempC = composition.tempC();
    }

    public void set(CompositionBuffer other) {
        System.arraycopy(other.ppm, 0, ppm, 0, Axis.COUNT);
        pH = other.pH;
        tempC = other.tempC;
    }

    public void reset() {
        Arrays.fill(ppm, 0.0F);
        pH = Composition.NEUTRAL_PH;
        tempC = Composition.AMBIENT_TEMP_C;
    }

    public void mixIn(double ownVolume, Composition other, double otherVolume) {
        mixIn(ownVolume, other.rawPpm(), other.pH(), other.tempC(), otherVolume);
    }

    public void mixIn(double ownVolume, CompositionBuffer other, double otherVolume) {
        mixIn(ownVolume, other.ppm, other.pH, other.tempC, otherVolume);
    }

    private void mixIn(double ownVolume, float[] otherPpm, float otherPH, float otherTempC, double otherVolume) {
        if (otherVolume <= 0.0) {
            return;
        }
        double total = Math.max(ownVolume, 0.0) + otherVolume;
        double otherShare = otherVolume / total;
        double ownShare = 1.0 - otherShare;
        for (int index = 0; index < Axis.COUNT; index++) {
            ppm[index] = (float) (ppm[index] * ownShare + otherPpm[index] * otherShare);
        }
        pH = (float) (pH * ownShare + otherPH * otherShare);
        tempC = (float) (tempC * ownShare + otherTempC * otherShare);
    }

    public float ppm(Axis axis) {
        return ppm[axis.ordinal()];
    }

    public void setPpm(Axis axis, float value) {
        ppm[axis.ordinal()] = value;
    }

    public float pH() {
        return pH;
    }

    public void setPH(float value) {
        pH = value;
    }

    public float tempC() {
        return tempC;
    }

    public void setTempC(float value) {
        tempC = value;
    }

    float[] rawPpm() {
        return ppm;
    }

    public Composition toComposition() {
        return new Composition(ppm, pH, tempC);
    }
}
