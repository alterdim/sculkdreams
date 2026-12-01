package li.gerard.sculkdreams.ui;

import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ProgressBar;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

public class GaugeBar extends UIElement {
    public static final String STYLE_CLASS = "sd-gauge";
    public static final String LABEL_CLASS = "sd-gauge-label";
    public static final String BAR_CLASS = "sd-gauge-bar";

    private static final float PERCENT = 100.0F;

    public GaugeBar(Component label, Supplier<Float> fraction) {
        this(label, fraction, () -> Component.literal(Math.round(fraction.get() * PERCENT) + "%"));
    }

    public GaugeBar(Component label, Supplier<Float> fraction, Supplier<Component> reading) {
        addClass(STYLE_CLASS);
        Label name = new Label();
        name.setValue(label);
        name.addClass(LABEL_CLASS);
        ProgressBar bar = new ProgressBar();
        bar.setRange(0.0F, 1.0F);
        bar.bindDataSource(SupplierDataSource.of(() -> Math.clamp(fraction.get(), 0.0F, 1.0F)));
        bar.label(text -> text.bindDataSource(SupplierDataSource.of(reading)));
        bar.addClass(BAR_CLASS);
        addChildren(name, bar);
    }
}
