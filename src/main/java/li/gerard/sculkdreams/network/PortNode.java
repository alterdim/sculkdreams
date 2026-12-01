package li.gerard.sculkdreams.network;

public final class PortNode extends StorageNode {
    private final boolean networkMayDraw;
    private final boolean networkMayFill;

    public PortNode(long position, boolean networkMayDraw, boolean networkMayFill) {
        super(position);
        this.networkMayDraw = networkMayDraw;
        this.networkMayFill = networkMayFill;
    }

    @Override
    protected double capacityFrom(NetworkSettings settings) {
        return settings.portCapacity();
    }

    @Override
    double available() {
        return networkMayDraw ? super.available() : 0.0;
    }

    @Override
    double free() {
        return networkMayFill ? super.free() : 0.0;
    }
}
