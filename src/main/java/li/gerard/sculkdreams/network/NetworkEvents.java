package li.gerard.sculkdreams.network;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

public final class NetworkEvents {
    private NetworkEvents() {
    }

    public static void register(IEventBus gameEventBus) {
        gameEventBus.addListener(NetworkEvents::onLevelTick);
        gameEventBus.addListener(NetworkEvents::onChunkLoad);
        gameEventBus.addListener(NetworkEvents::onChunkUnload);
    }

    private static void onLevelTick(LevelTickEvent.Pre event) {
        if (event.getLevel() instanceof ServerLevel level) {
            NetworkManager.get(level).tick(level);
        }
    }

    private static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level) {
            NetworkManager.get(level).onChunkLoaded(event.getChunk());
        }
    }

    private static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            NetworkManager.get(level).onChunkUnloaded(event.getChunk());
        }
    }
}
