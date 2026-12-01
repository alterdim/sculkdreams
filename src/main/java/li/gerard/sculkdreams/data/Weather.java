package li.gerard.sculkdreams.data;

import net.minecraft.world.level.Level;

public enum Weather {
    CLEAR,
    RAIN,
    THUNDER;

    public static Weather of(Level level) {
        if (level.isThundering()) {
            return THUNDER;
        }
        return level.isRaining() ? RAIN : CLEAR;
    }
}
