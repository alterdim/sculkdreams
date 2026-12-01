package li.gerard.sculkdreams.unit;

import li.gerard.sculkdreams.SculkDreams;

import java.util.Locale;

public enum UnitStatus {
    UNFORMED,
    NO_CORE_MODULE,
    PAUSED,
    RUNNING;

    public String translationKey() {
        return "gui." + SculkDreams.MODID + ".status." + name().toLowerCase(Locale.ROOT);
    }
}
