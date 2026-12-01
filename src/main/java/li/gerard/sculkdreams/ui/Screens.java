package li.gerard.sculkdreams.ui;

import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Switch;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextField;
import com.lowdragmc.lowdraglib2.gui.ui.elements.inventory.InventorySlots;
import com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager;
import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.blockentity.InstrumentBlockEntity;
import li.gerard.sculkdreams.blockentity.PortBlockEntity;
import li.gerard.sculkdreams.blockentity.PortMode;
import li.gerard.sculkdreams.blockentity.PumpBlockEntity;
import li.gerard.sculkdreams.blockentity.TankBlockEntity;
import li.gerard.sculkdreams.blockentity.UnitControllerBlockEntity;
import li.gerard.sculkdreams.blockentity.ValveBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Locale;
import java.util.function.Supplier;

public final class Screens {
    public static final Identifier STYLESHEET = SculkDreams.id("lss/machines.lss");
    public static final String ROOT_CLASS = "sd-root";
    public static final String ROW_CLASS = "sd-row";
    public static final String VALUE_CLASS = "sd-value";
    public static final String CAPTION_CLASS = "sd-caption";
    public static final String SLOT_ROW_CLASS = "sd-slots";

    private static final String KEY_PREFIX = "gui." + SculkDreams.MODID + ".";

    private Screens() {
    }

    public static ModularUI tank(TankBlockEntity tank, BlockUIMenuType.BlockUIHolder holder) {
        UIElement root = root("tank");
        root.addChild(new GaugeBar(text("fill"), tank::fill));
        root.addChild(value("volume", () -> tank.volume()));
        root.addChild(new CompositionPanel(text("contents"), tank::readout));
        return open(root, holder);
    }

    public static ModularUI pump(PumpBlockEntity pump, BlockUIMenuType.BlockUIHolder holder) {
        UIElement root = root("pump");
        root.addChild(value("configured_rate", () -> pump.configuredRate()));
        root.addChild(value("moved_last_step", () -> pump.movedLastStep()));
        return open(root, holder);
    }

    public static ModularUI valve(ValveBlockEntity valve, BlockUIMenuType.BlockUIHolder holder) {
        UIElement root = root("valve");
        root.addChild(new GaugeBar(text("opening"), valve::opening));
        root.addChild(value("flow", () -> valve.flow()));
        Switch invert = new Switch();
        invert.setOn(valve.isInverted(), false);
        invert.setOnSwitchChanged(inverted -> {
            if (holder.player.level().isClientSide()) {
                valve.requestInverted(inverted);
            }
        });
        root.addChild(row(caption(text("inverted")), invert));
        return open(root, holder);
    }

    public static ModularUI port(PortBlockEntity port, BlockUIMenuType.BlockUIHolder holder) {
        UIElement root = root("port");
        root.addChild(cycleRow("mode", () -> enumText("mode", port.mode()), holder, () -> port.rpcToServer(PortBlockEntity.CYCLE_MODE)));
        root.addChild(cycleRow("direction", () -> enumText("direction", port.direction()), holder,
                () -> port.rpcToServer(PortBlockEntity.CYCLE_DIRECTION)));
        root.addChild(cycleRow("role", () -> port.isOnFormedUnit() ? enumText("role", port.role()) : text("role.none"), holder,
                () -> port.rpcToServer(PortBlockEntity.CYCLE_ROLE)));
        TextField filter = new TextField();
        filter.setText(port.filter(), false);
        filter.setTextResponder(typed -> {
            if (holder.player.level().isClientSide()) {
                port.rpcToServer(PortBlockEntity.SET_FILTER, typed);
            }
        });
        root.addChild(row(caption(text("filter")), filter));
        if (port.mode() == PortMode.FLUID && !port.isOnFormedUnit()) {
            root.addChild(new GaugeBar(text("fill"), port::fill));
            root.addChild(new CompositionPanel(text("contents"), port::readout));
        }
        return open(root, holder);
    }

    public static ModularUI instrument(InstrumentBlockEntity instrument, BlockUIMenuType.BlockUIHolder holder) {
        UIElement root = root("instrument");
        root.addChild(cycleRow("quantity", () -> Component.literal(instrument.quantityId()), holder,
                () -> instrument.rpcToServer(InstrumentBlockEntity.CYCLE_QUANTITY)));
        TextField minimum = rangeField(instrument.rangeMin());
        TextField maximum = rangeField(instrument.rangeMax());
        Runnable sendRange = () -> {
            if (holder.player.level().isClientSide()) {
                instrument.rpcToServer(InstrumentBlockEntity.SET_RANGE,
                        parse(minimum.getValue(), instrument.rangeMin()), parse(maximum.getValue(), instrument.rangeMax()));
            }
        };
        minimum.setTextResponder(typed -> sendRange.run());
        maximum.setTextResponder(typed -> sendRange.run());
        root.addChild(row(caption(text("range_min")), minimum));
        root.addChild(row(caption(text("range_max")), maximum));
        root.addChild(value("measured", () -> instrument.value()));
        root.addChild(new GaugeBar(text("output"), () -> instrument.output() / (float) InstrumentBlockEntity.FULL_SIGNAL,
                () -> Component.literal(instrument.output() + " / " + InstrumentBlockEntity.FULL_SIGNAL)));
        return open(root, holder);
    }

    public static ModularUI unit(UnitControllerBlockEntity unit, BlockUIMenuType.BlockUIHolder holder) {
        UIElement root = root("unit");
        Label status = new Label();
        status.addClass(VALUE_CLASS);
        status.bindDataSource(SupplierDataSource.of(() -> Component.translatable(KEY_PREFIX + "status",
                Component.translatable(unit.status().translationKey()))));
        root.addChild(status);
        String[] gauges = unit.gaugeNames();
        for (int index = 0; index < gauges.length; index++) {
            int gaugeIndex = index;
            root.addChild(new GaugeBar(Component.translatable(KEY_PREFIX + "unit_value." + gauges[index]),
                    () -> unit.gaugeValue(gaugeIndex)));
        }
        root.addChild(row(
                new CompositionPanel(text("last_input"), unit::lastInput),
                new CompositionPanel(text("last_output"), unit::lastOutput)));
        UIElement modules = new UIElement();
        modules.addClass(SLOT_ROW_CLASS);
        for (int slot = 0; slot < UnitControllerBlockEntity.MODULE_SLOTS; slot++) {
            modules.addChild(new ItemSlot().bind(unit.modules(), slot));
        }
        root.addChild(row(caption(text("modules")), modules));
        root.addChild(new InventorySlots());
        return open(root, holder);
    }

    private static ModularUI open(UIElement root, BlockUIMenuType.BlockUIHolder holder) {
        StylesheetManager stylesheets = StylesheetManager.INSTANCE;
        return ModularUI.of(UI.of(root, stylesheets.getStylesheetSafe(StylesheetManager.MC), stylesheets.getStylesheetSafe(STYLESHEET)),
                holder.player);
    }

    private static UIElement root(String titleKey) {
        UIElement root = new UIElement();
        root.addClass(ROOT_CLASS);
        Label title = label(text("title." + titleKey));
        title.addClass(CompositionPanel.TITLE_CLASS);
        root.addChild(title);
        return root;
    }

    private static UIElement row(UIElement... children) {
        UIElement row = new UIElement();
        row.addClass(ROW_CLASS);
        row.addChildren(children);
        return row;
    }

    private static Label caption(Component text) {
        Label caption = label(text);
        caption.addClass(CAPTION_CLASS);
        return caption;
    }

    private static Label label(Component text) {
        Label label = new Label();
        label.setValue(text);
        return label;
    }

    private static Label value(String key, Supplier<Float> number) {
        Label label = new Label();
        label.addClass(VALUE_CLASS);
        label.bindDataSource(SupplierDataSource.of(() -> Component.translatable(KEY_PREFIX + key, String.valueOf(number.get()))));
        return label;
    }

    private static UIElement cycleRow(String key, Supplier<Component> current, BlockUIMenuType.BlockUIHolder holder, Runnable request) {
        Label shown = new Label();
        shown.addClass(VALUE_CLASS);
        shown.bindDataSource(SupplierDataSource.of(() -> Component.translatable(KEY_PREFIX + key, current.get())));
        Button next = new Button();
        next.setText(KEY_PREFIX + "next", true);
        next.setOnClick(event -> {
            if (holder.player.level().isClientSide()) {
                request.run();
            }
        });
        return row(shown, next);
    }

    private static TextField rangeField(float initial) {
        TextField field = new TextField();
        field.setNumbersOnlyFloat(-Float.MAX_VALUE, Float.MAX_VALUE);
        field.setText(String.valueOf(initial), false);
        return field;
    }

    private static float parse(String typed, float fallback) {
        try {
            return Float.parseFloat(typed);
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private static Component text(String key) {
        return Component.translatable(KEY_PREFIX + key);
    }

    private static Component enumText(String group, Enum<?> value) {
        return Component.translatable(KEY_PREFIX + group + "." + value.name().toLowerCase(Locale.ROOT));
    }
}
