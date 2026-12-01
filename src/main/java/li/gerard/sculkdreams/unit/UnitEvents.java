package li.gerard.sculkdreams.unit;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

public final class UnitEvents {
    private UnitEvents() {
    }

    public static void register(IEventBus gameEventBus) {
        gameEventBus.addListener(EventPriority.LOWEST, false, UnitEvents::onBlockBroken);
    }

    private static void onBlockBroken(BreakBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            UnitManager.get(level).unformAt(level, event.getPos());
        }
    }
}
