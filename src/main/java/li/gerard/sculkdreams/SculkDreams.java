package li.gerard.sculkdreams;

import com.mojang.logging.LogUtils;
import li.gerard.sculkdreams.data.WaterData;
import li.gerard.sculkdreams.gametest.ModGameTests;
import li.gerard.sculkdreams.network.NetworkEvents;
import li.gerard.sculkdreams.registry.ModBlockEntities;
import li.gerard.sculkdreams.registry.ModBlocks;
import li.gerard.sculkdreams.registry.ModDataComponents;
import li.gerard.sculkdreams.registry.ModFluids;
import li.gerard.sculkdreams.registry.ModItems;
import li.gerard.sculkdreams.unit.UnitEvents;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(SculkDreams.MODID)
public class SculkDreams {
    public static final String MODID = "sculkdreams";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SculkDreams(IEventBus modEventBus, ModContainer modContainer) {
        ModFluids.register(modEventBus);
        ModDataComponents.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModGameTests.register(modEventBus);
        NeoForge.EVENT_BUS.addListener(WaterData::addReloadListeners);
        NetworkEvents.register(NeoForge.EVENT_BUS);
        UnitEvents.register(NeoForge.EVENT_BUS);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
