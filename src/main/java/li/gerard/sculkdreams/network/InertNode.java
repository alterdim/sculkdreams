package li.gerard.sculkdreams.network;

public final class InertNode extends Node {
    public InertNode(long position) {
        super(position);
    }

    @Override
    boolean isTerminal() {
        return true;
    }
}
