package li.gerard.sculkdreams.client;

import com.lowdragmc.lowdraglib2.gui.hud.ModularHudLayer;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager;
import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.blockentity.PortBlockEntity;
import li.gerard.sculkdreams.registry.ModItems;
import li.gerard.sculkdreams.ui.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class WrenchOverlay {
    public static final String HUD_CLASS = "sd-hud";

    private static final int RADIUS = 8;
    private static final int MAX_LINES = 8;
    private static final int REFRESH_TICKS = 10;
    private static final String KEY_PREFIX = "gui." + SculkDreams.MODID + ".";

    private static ModularUI overlay;
    private static List<Component> lines = List.of();
    private static long linesComputedAt = Long.MIN_VALUE;

    private WrenchOverlay() {
    }

    static void register(RegisterGuiLayersEvent event) {
        event.registerAboveAll(SculkDreams.id("wrench_overlay"), (ModularHudLayer) WrenchOverlay::currentOverlay);
    }

    private static ModularUI currentOverlay() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !player.isHolding(ModItems.WRENCH.get())) {
            return null;
        }
        if (overlay == null) {
            overlay = ModularUI.of(UI.of(buildRoot(),
                    StylesheetManager.INSTANCE.getStylesheetSafe(StylesheetManager.MC),
                    StylesheetManager.INSTANCE.getStylesheetSafe(Screens.STYLESHEET)));
        }
        return overlay;
    }

    private static UIElement buildRoot() {
        UIElement root = new UIElement();
        root.addClass(HUD_CLASS);
        for (int line = 0; line < MAX_LINES; line++) {
            int lineIndex = line;
            Label label = new Label();
            label.bindDataSource(SupplierDataSource.of(() -> lineAt(lineIndex)));
            root.addChild(label);
        }
        return root;
    }

    private static Component lineAt(int index) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return Component.empty();
        }
        long now = player.level().getGameTime();
        if (now - linesComputedAt >= REFRESH_TICKS || now < linesComputedAt) {
            linesComputedAt = now;
            lines = describeNearbyPorts(player);
        }
        return index < lines.size() ? lines.get(index) : Component.empty();
    }

    private static List<Component> describeNearbyPorts(LocalPlayer player) {
        BlockPos center = player.blockPosition();
        List<PortBlockEntity> ports = new ArrayList<>();
        for (int chunkX = (center.getX() - RADIUS) >> 4; chunkX <= (center.getX() + RADIUS) >> 4; chunkX++) {
            for (int chunkZ = (center.getZ() - RADIUS) >> 4; chunkZ <= (center.getZ() + RADIUS) >> 4; chunkZ++) {
                LevelChunk chunk = player.level().getChunkSource().getChunkNow(chunkX, chunkZ);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof PortBlockEntity port && port.getBlockPos().closerThan(center, RADIUS)) {
                        ports.add(port);
                    }
                }
            }
        }
        ports.sort(Comparator.comparingDouble(port -> port.getBlockPos().distSqr(center)));
        List<Component> described = new ArrayList<>();
        described.add(Component.translatable(KEY_PREFIX + "overlay.title", ports.size()));
        for (PortBlockEntity port : ports) {
            if (described.size() >= MAX_LINES) {
                break;
            }
            BlockPos pos = port.getBlockPos();
            Component role = port.isOnFormedUnit() ? enumText("role", port.role()) : Component.translatable(KEY_PREFIX + "role.none");
            described.add(Component.translatable(KEY_PREFIX + "overlay.port", pos.getX(), pos.getY(), pos.getZ(),
                    enumText("mode", port.mode()), enumText("direction", port.direction()), role));
        }
        return described;
    }

    private static Component enumText(String group, Enum<?> value) {
        return Component.translatable(KEY_PREFIX + group + "." + value.name().toLowerCase(Locale.ROOT));
    }
}
