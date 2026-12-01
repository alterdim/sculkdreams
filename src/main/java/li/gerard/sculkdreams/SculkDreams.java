package li.gerard.sculkdreams;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;

@Mod(SculkDreams.MODID)
public class SculkDreams {
    public static final String MODID = "sculkdreams";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SculkDreams(IEventBus modEventBus, ModContainer modContainer) {
    }
}
