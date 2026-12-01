package li.gerard.sculkdreams.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import li.gerard.sculkdreams.composition.Composition;
import net.minecraft.core.BlockPos;

public record StoredFluid(BlockPos pos, double volume, Composition composition) {
    public static final Codec<StoredFluid> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(StoredFluid::pos),
            Codec.doubleRange(0.0, Double.MAX_VALUE).fieldOf("volume").forGetter(StoredFluid::volume),
            Composition.CODEC.fieldOf("composition").forGetter(StoredFluid::composition)
    ).apply(instance, StoredFluid::new));
}
