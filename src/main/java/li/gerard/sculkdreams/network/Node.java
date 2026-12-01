package li.gerard.sculkdreams.network;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public abstract class Node {
    private static final int[] NONE = new int[0];

    private final long position;
    int index = -1;
    int[] neighbours = NONE;
    int[] siblings = NONE;
    final Parcel inbox = new Parcel();
    double plannedIn;
    double plannedOut;
    double plannedThrough;
    private double throughput;
    private NodeView view;

    protected Node(long position) {
        this.position = position;
    }

    public final long position() {
        return position;
    }

    public final BlockPos blockPos() {
        return BlockPos.of(position);
    }

    public final double throughput() {
        return throughput;
    }

    public final void setView(NodeView newView) {
        view = newView;
    }

    final boolean hasView() {
        return view != null;
    }

    final void publish() {
        view.show(this);
    }

    public double read(Quantity quantity) {
        return quantity.kind() == Quantity.Kind.FLOW ? throughput : Double.NaN;
    }

    final boolean isSibling(int nodeIndex) {
        for (int sibling : siblings) {
            if (sibling == nodeIndex) {
                return true;
            }
        }
        return false;
    }

    void applySettings(NetworkSettings settings) {
    }

    void beginStep(NetworkSettings settings) {
        applySettings(settings);
        plannedIn = 0.0;
        plannedOut = 0.0;
        plannedThrough = 0.0;
        throughput = 0.0;
        inbox.clear();
    }

    final void countThroughput(double volume) {
        throughput += volume;
    }

    boolean isTerminal() {
        return false;
    }

    boolean isOpen() {
        return true;
    }

    double splitWeight() {
        return 1.0;
    }

    double available() {
        return 0.0;
    }

    double free() {
        return 0.0;
    }

    void extract(double volume, Parcel into) {
        into.clear();
    }

    void insert(Parcel parcel) {
    }

    void transit(Parcel parcel) {
    }

    boolean readState(BlockState state) {
        return true;
    }
}
