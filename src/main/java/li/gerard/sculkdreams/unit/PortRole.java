package li.gerard.sculkdreams.unit;

public enum PortRole {
    IN,
    OUT,
    WASTE,
    REAGENT;

    public static final PortRole[] VALUES = values();

    public boolean feeds(PortRole exit) {
        return switch (this) {
            case IN, REAGENT -> exit == OUT || exit == WASTE;
            case OUT -> exit == IN;
            case WASTE -> false;
        };
    }

    public PortRole next() {
        return VALUES[(ordinal() + 1) % VALUES.length];
    }
}
