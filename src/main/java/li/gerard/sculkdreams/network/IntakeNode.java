package li.gerard.sculkdreams.network;

import li.gerard.sculkdreams.composition.Composition;
import li.gerard.sculkdreams.data.IntakeProfiles;
import li.gerard.sculkdreams.data.WaterData;
import li.gerard.sculkdreams.data.Weather;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;

public final class IntakeNode extends Node {
    private final Holder<Biome> biome;
    private boolean touchingWater;
    private IntakeProfiles profilesInUse;
    private Weather weatherInUse;
    private Composition composition;

    public IntakeNode(long position, Holder<Biome> biome, boolean touchingWater) {
        super(position);
        this.biome = biome;
        this.touchingWater = touchingWater;
    }

    public boolean isTouchingWater() {
        return touchingWater;
    }

    public void setTouchingWater(boolean touching) {
        touchingWater = touching;
    }

    public Composition composition() {
        return composition;
    }

    void refreshComposition(Weather weather) {
        IntakeProfiles profiles = WaterData.intakeProfiles();
        if (profiles != profilesInUse || weather != weatherInUse) {
            profilesInUse = profiles;
            weatherInUse = weather;
            composition = profiles.compositionFor(biome, weather).orElse(null);
        }
    }

    @Override
    boolean isTerminal() {
        return true;
    }

    @Override
    double available() {
        return touchingWater && composition != null ? Double.POSITIVE_INFINITY : 0.0;
    }

    @Override
    void extract(double volume, Parcel into) {
        into.set(volume, composition);
    }
}
