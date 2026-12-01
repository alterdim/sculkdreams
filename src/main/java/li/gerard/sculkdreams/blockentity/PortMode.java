package li.gerard.sculkdreams.blockentity;

public enum PortMode {
    FLUID,
    ITEM;

    public PortMode next() {
        return this == FLUID ? ITEM : FLUID;
    }
}
