package li.gerard.sculkdreams.registry;

import li.gerard.sculkdreams.SculkDreams;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final String CREATIVE_TAB_TITLE_KEY = "itemGroup." + SculkDreams.MODID;

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SculkDreams.MODID);
    private static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(
            Registries.CREATIVE_MODE_TAB, SculkDreams.MODID);

    public static final DeferredItem<Item> WRENCH = ITEMS.registerSimpleItem("wrench", properties -> properties.stacksTo(1));
    public static final DeferredItem<Item> FILTER_MEDIA = ITEMS.registerSimpleItem("filter_media");

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CREATIVE_TAB = CREATIVE_TABS.register(
            "main", () -> CreativeModeTab.builder()
                    .title(Component.translatable(CREATIVE_TAB_TITLE_KEY))
                    .icon(() -> new ItemStack(ModBlocks.PIPE.get()))
                    .displayItems((parameters, output) -> {
                        for (DeferredHolder<Item, ? extends Item> item : ITEMS.getEntries()) {
                            output.accept(item.get());
                        }
                    })
                    .build());

    private ModItems() {
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        CREATIVE_TABS.register(modEventBus);
    }

    static DeferredItem<BlockItem> registerBlockItem(DeferredBlock<? extends Block> block) {
        return ITEMS.registerSimpleBlockItem(block.getId().getPath(), block);
    }
}
