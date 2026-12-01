package li.gerard.sculkdreams.gametest;

import li.gerard.sculkdreams.SculkDreams;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;

public final class DataTests {
    private DataTests() {
    }

    static void everyItemIsCraftableAndEveryBlockDrops(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        int items = 0;
        for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
            if (id.getNamespace().equals(SculkDreams.MODID)) {
                items++;
                helper.assertTrue(server.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, id)).isPresent(),
                        "no recipe for " + id);
            }
        }
        int blocks = 0;
        for (Identifier id : BuiltInRegistries.BLOCK.keySet()) {
            if (id.getNamespace().equals(SculkDreams.MODID)) {
                blocks++;
                Block block = BuiltInRegistries.BLOCK.getValue(id);
                ResourceKey<LootTable> table = block.getLootTable()
                        .orElseThrow(() -> helper.assertionException("no loot table key for " + id));
                helper.assertTrue(server.reloadableRegistries().getLootTable(table) != LootTable.EMPTY, "no loot table for " + id);
            }
        }
        helper.assertTrue(items >= 12 && blocks >= 10, "expected the full item and block set but found " + items + " and " + blocks);
        helper.succeed();
    }
}
