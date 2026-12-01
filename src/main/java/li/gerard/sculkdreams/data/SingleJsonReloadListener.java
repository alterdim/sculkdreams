package li.gerard.sculkdreams.data;

import com.google.gson.JsonParseException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import li.gerard.sculkdreams.SculkDreams;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.StrictJsonParser;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.IOException;
import java.io.Reader;
import java.util.Optional;
import java.util.function.Consumer;

public final class SingleJsonReloadListener<T> extends SimplePreparableReloadListener<Optional<T>> {
    private final Identifier file;
    private final Codec<T> codec;
    private final Consumer<Optional<T>> receiver;

    public SingleJsonReloadListener(Identifier file, Codec<T> codec, Consumer<Optional<T>> receiver) {
        this.file = file;
        this.codec = codec;
        this.receiver = receiver;
    }

    @Override
    protected Optional<T> prepare(ResourceManager manager, ProfilerFiller profiler) {
        Optional<Resource> resource = manager.getResource(file);
        if (resource.isEmpty()) {
            SculkDreams.LOGGER.error("Missing data file '{}'", file);
            return Optional.empty();
        }
        try (Reader reader = resource.get().openAsReader()) {
            return codec.parse(JsonOps.INSTANCE, StrictJsonParser.parse(reader))
                    .resultOrPartial(error -> SculkDreams.LOGGER.error("Couldn't parse data file '{}': {}", file, error));
        } catch (JsonParseException | IOException exception) {
            SculkDreams.LOGGER.error("Couldn't read data file '{}'", file, exception);
            return Optional.empty();
        }
    }

    @Override
    protected void apply(Optional<T> loaded, ResourceManager manager, ProfilerFiller profiler) {
        receiver.accept(loaded);
    }
}
