package li.gerard.sculkdreams.unit;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import li.gerard.sculkdreams.SculkDreams;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.StrictJsonParser;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public final class UnitDefinitions extends SimplePreparableReloadListener<Map<Identifier, Object>> {
    public static final String DIRECTORY = "unit";

    private static final FileToIdConverter FILES = FileToIdConverter.json(DIRECTORY);
    private static volatile Map<Identifier, Object> definitions = Map.of();
    private static volatile int generation;

    public static Optional<Object> definitionOf(UnitType<?> type) {
        return Optional.ofNullable(definitions.get(type.id()));
    }

    public static int generation() {
        return generation;
    }

    @Override
    protected Map<Identifier, Object> prepare(ResourceManager manager, ProfilerFiller profiler) {
        Map<Identifier, Object> loaded = new HashMap<>();
        for (Map.Entry<Identifier, Resource> entry : FILES.listMatchingResources(manager).entrySet()) {
            Identifier id = FILES.fileToId(entry.getKey());
            Optional<UnitType<?>> type = UnitTypes.byId(id);
            if (type.isEmpty()) {
                SculkDreams.LOGGER.error("Unit definition '{}' has no registered unit type", id);
                continue;
            }
            try (Reader reader = entry.getValue().openAsReader()) {
                JsonElement json = StrictJsonParser.parse(reader);
                type.get().definitionCodec().parse(JsonOps.INSTANCE, json)
                        .resultOrPartial(error -> SculkDreams.LOGGER.error("Couldn't parse unit definition '{}': {}", id, error))
                        .ifPresent(definition -> loaded.put(id, definition));
            } catch (JsonParseException | IOException exception) {
                SculkDreams.LOGGER.error("Couldn't read unit definition '{}'", id, exception);
            }
        }
        return loaded;
    }

    @Override
    protected void apply(Map<Identifier, Object> loaded, ResourceManager manager, ProfilerFiller profiler) {
        definitions = Map.copyOf(loaded);
        generation++;
        SculkDreams.LOGGER.info("Loaded {} unit definitions", loaded.size());
    }
}
