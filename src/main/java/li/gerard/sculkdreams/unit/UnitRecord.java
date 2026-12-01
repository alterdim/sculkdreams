package li.gerard.sculkdreams.unit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;

import java.util.List;

public record UnitRecord(BlockPos controller, BlockPos min, BlockPos max, List<BlockPos> ports) {
    public static final Codec<UnitRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("controller").forGetter(UnitRecord::controller),
            BlockPos.CODEC.fieldOf("min").forGetter(UnitRecord::min),
            BlockPos.CODEC.fieldOf("max").forGetter(UnitRecord::max),
            BlockPos.CODEC.listOf().fieldOf("ports").forGetter(UnitRecord::ports)
    ).apply(instance, UnitRecord::new));

    public int interiorVolume() {
        return (max.getX() - min.getX() - 1) * (max.getY() - min.getY() - 1) * (max.getZ() - min.getZ() - 1);
    }

    public boolean contains(BlockPos pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    public boolean isShell(BlockPos pos) {
        return contains(pos) && (pos.getX() == min.getX() || pos.getX() == max.getX()
                || pos.getY() == min.getY() || pos.getY() == max.getY()
                || pos.getZ() == min.getZ() || pos.getZ() == max.getZ());
    }
}
