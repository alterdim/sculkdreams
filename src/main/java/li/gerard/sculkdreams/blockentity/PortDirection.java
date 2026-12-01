package li.gerard.sculkdreams.blockentity;

public enum PortDirection {
    BOTH(true, true),
    INTO_NETWORK(true, false),
    OUT_OF_NETWORK(false, true);

    private static final PortDirection[] VALUES = values();

    private final boolean acceptsFromOutside;
    private final boolean givesToOutside;

    PortDirection(boolean acceptsFromOutside, boolean givesToOutside) {
        this.acceptsFromOutside = acceptsFromOutside;
        this.givesToOutside = givesToOutside;
    }

    public boolean acceptsFromOutside() {
        return acceptsFromOutside;
    }

    public boolean givesToOutside() {
        return givesToOutside;
    }

    public PortDirection next() {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }
}
