package li.gerard.sculkdreams.network;

public final class DrainNode extends Node {
    private double voidedThisStep;
    private double voidedInTotal;

    public DrainNode(long position) {
        super(position);
    }

    public double voidedThisStep() {
        return voidedThisStep;
    }

    public double voidedInTotal() {
        return voidedInTotal;
    }

    @Override
    void beginStep(NetworkSettings settings) {
        super.beginStep(settings);
        voidedThisStep = 0.0;
    }

    @Override
    boolean isTerminal() {
        return true;
    }

    @Override
    double free() {
        return Double.POSITIVE_INFINITY;
    }

    @Override
    void insert(Parcel parcel) {
        voidedThisStep += parcel.volume();
        voidedInTotal += parcel.volume();
    }
}
