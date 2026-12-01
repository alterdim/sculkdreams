package li.gerard.sculkdreams.unit;

import li.gerard.sculkdreams.SculkDreams;
import net.minecraft.network.chat.Component;

import java.util.Locale;

public enum FormResult {
    FORMED,
    ALREADY_FORMED,
    BAD_SIZE,
    INCOMPLETE_SHELL,
    INTERIOR_NOT_EMPTY,
    EXTRA_CONTROLLER,
    OVERLAPS_UNIT,
    NOT_LOADED;

    public boolean isSuccess() {
        return this == FORMED;
    }

    public String translationKey() {
        return "message." + SculkDreams.MODID + ".form." + name().toLowerCase(Locale.ROOT);
    }

    public Component message() {
        return Component.translatable(translationKey());
    }
}
