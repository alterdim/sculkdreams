package li.gerard.sculkdreams.network;

import li.gerard.sculkdreams.composition.Composition;
import li.gerard.sculkdreams.composition.CompositionBuffer;

public final class Parcel {
    private double volume;
    private final CompositionBuffer composition = new CompositionBuffer();

    public double volume() {
        return volume;
    }

    public CompositionBuffer composition() {
        return composition;
    }

    public boolean isEmpty() {
        return volume <= 0.0;
    }

    public void clear() {
        volume = 0.0;
    }

    public void set(double newVolume, CompositionBuffer newComposition) {
        volume = newVolume;
        composition.set(newComposition);
    }

    public void set(double newVolume, Composition newComposition) {
        volume = newVolume;
        composition.set(newComposition);
    }

    public void add(double addedVolume, CompositionBuffer addedComposition) {
        if (addedVolume <= 0.0) {
            return;
        }
        composition.mixIn(volume, addedComposition, addedVolume);
        volume = Math.max(volume, 0.0) + addedVolume;
    }

    public void add(double addedVolume, Composition addedComposition) {
        if (addedVolume <= 0.0) {
            return;
        }
        composition.mixIn(volume, addedComposition, addedVolume);
        volume = Math.max(volume, 0.0) + addedVolume;
    }

    public void add(Parcel other) {
        add(other.volume, other.composition);
    }

    public double remove(double requestedVolume) {
        double removed = Math.min(Math.max(requestedVolume, 0.0), volume);
        volume -= removed;
        return removed;
    }
}
