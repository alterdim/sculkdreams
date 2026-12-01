package li.gerard.sculkdreams.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record NetworkSettings(double pipeVolume, double tankCapacity, double pumpRate, double portCapacity) {
    private static final Codec<Double> POSITIVE = Codec.doubleRange(Double.MIN_NORMAL, Double.MAX_VALUE);

    public static final Codec<NetworkSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            POSITIVE.fieldOf("pipe_volume_mb").forGetter(NetworkSettings::pipeVolume),
            POSITIVE.fieldOf("tank_capacity_mb").forGetter(NetworkSettings::tankCapacity),
            POSITIVE.fieldOf("pump_rate_mb_per_second").forGetter(NetworkSettings::pumpRate),
            POSITIVE.fieldOf("port_capacity_mb").forGetter(NetworkSettings::portCapacity)
    ).apply(instance, NetworkSettings::new));
}
