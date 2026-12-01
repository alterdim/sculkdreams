package li.gerard.sculkdreams.composition;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public enum Axis implements StringRepresentable {
    SOLIDS,
    IONS,
    ORGANICS,
    MICROBES,
    METALS,
    GAS,
    OXIDANT,
    ENDOTOXIN;

    public static final Axis[] VALUES = values();
    public static final int COUNT = VALUES.length;
    public static final Codec<Axis> CODEC = StringRepresentable.fromEnum(Axis::values);

    private final String serializedName = name().toLowerCase(Locale.ROOT);

    @Override
    public String getSerializedName() {
        return serializedName;
    }
}
