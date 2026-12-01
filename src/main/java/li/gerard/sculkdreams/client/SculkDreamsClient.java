package li.gerard.sculkdreams.client;

import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.registry.ModFluids;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.fluid.FluidTintSources;

@Mod(value = SculkDreams.MODID, dist = Dist.CLIENT)
public class SculkDreamsClient {
    public SculkDreamsClient(IEventBus modEventBus) {
        modEventBus.addListener(WrenchOverlay::register);
        modEventBus.addListener(SculkDreamsClient::registerFluidModels);
    }

    private static void registerFluidModels(RegisterFluidModelsEvent event) {
        event.register(new FluidModel.Unbaked(
                new Material(Identifier.withDefaultNamespace("block/water_still")),
                new Material(Identifier.withDefaultNamespace("block/water_flow")),
                new Material(Identifier.withDefaultNamespace("block/water_overlay")),
                FluidTintSources.water()), ModFluids.PROCESS_WATER.get());
    }
}
