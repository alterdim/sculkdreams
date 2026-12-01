package li.gerard.sculkdreams.network;

import li.gerard.sculkdreams.composition.Composition;

public final class SegmentNode extends Node {
    private final long[] blocks;
    private final Parcel contents = new Parcel();
    private double capacity;

    SegmentNode(long[] blocksInPositionOrder) {
        super(blocksInPositionOrder[0]);
        this.blocks = blocksInPositionOrder;
    }

    public void push(Parcel parcel) {
        contents.add(parcel);
    }

    public void pull(double volume, Parcel into) {
        double pulled = contents.remove(volume);
        into.set(pulled, contents.composition());
    }

    public int blockCount() {
        return blocks.length;
    }

    public double volume() {
        return contents.volume();
    }

    public double capacity() {
        return capacity;
    }

    public Composition composition() {
        return contents.composition().toComposition();
    }

    long[] blocks() {
        return blocks;
    }

    Parcel contents() {
        return contents;
    }

    @Override
    void applySettings(NetworkSettings settings) {
        capacity = blocks.length * settings.pipeVolume();
    }

    @Override
    public double read(Quantity quantity) {
        double fromContents = quantity.readContents(contents, capacity);
        return Double.isNaN(fromContents) ? super.read(quantity) : fromContents;
    }

    @Override
    void transit(Parcel parcel) {
        push(parcel);
        double overflow = contents.volume() - capacity;
        if (overflow > 0.0) {
            pull(overflow, parcel);
        } else {
            parcel.clear();
        }
    }
}
