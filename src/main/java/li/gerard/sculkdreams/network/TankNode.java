package li.gerard.sculkdreams.network;

public final class TankNode extends StorageNode {
    public TankNode(long position) {
        super(position);
    }

    @Override
    protected double capacityFrom(NetworkSettings settings) {
        return settings.tankCapacity();
    }
}
