package li.gerard.sculkdreams.network;

import li.gerard.sculkdreams.composition.Composition;

public abstract class StorageNode extends Node {
    private final Parcel contents = new Parcel();
    private double capacity;

    protected StorageNode(long position) {
        super(position);
    }

    protected abstract double capacityFrom(NetworkSettings settings);

    public double volume() {
        return contents.volume();
    }

    public double capacity() {
        return capacity;
    }

    public Composition composition() {
        return contents.composition().toComposition();
    }

    public void setContents(double volume, Composition composition) {
        contents.set(volume, composition);
    }

    public Parcel contents() {
        return contents;
    }

    @Override
    void applySettings(NetworkSettings settings) {
        capacity = capacityFrom(settings);
    }

    @Override
    public double read(Quantity quantity) {
        double fromContents = quantity.readContents(contents, capacity);
        return Double.isNaN(fromContents) ? super.read(quantity) : fromContents;
    }

    @Override
    boolean isTerminal() {
        return true;
    }

    @Override
    double available() {
        return contents.volume();
    }

    @Override
    double free() {
        return Math.max(capacity - contents.volume(), 0.0);
    }

    @Override
    void extract(double volume, Parcel into) {
        double extracted = contents.remove(volume);
        into.set(extracted, contents.composition());
    }

    @Override
    void insert(Parcel parcel) {
        contents.add(parcel);
    }
}
