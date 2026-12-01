package li.gerard.sculkdreams.ui;

import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.SupplierDataSource;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.composition.Axis;
import li.gerard.sculkdreams.composition.CompositionReadout;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

public class CompositionPanel extends UIElement {
    public static final String STYLE_CLASS = "sd-composition";
    public static final String TITLE_CLASS = "sd-title";
    public static final String SUMMARY_CLASS = "sd-summary";

    public CompositionPanel(Component title, Supplier<float[]> readout) {
        addClass(STYLE_CLASS);
        Label heading = new Label();
        heading.setValue(title);
        heading.addClass(TITLE_CLASS);
        addChild(heading);
        for (Axis axis : Axis.VALUES) {
            addChild(new GaugeBar(axisName(axis), () -> CompositionReadout.level(readout.get(), axis),
                    () -> Component.translatable("gui." + SculkDreams.MODID + ".ppm", String.valueOf(CompositionReadout.ppm(readout.get(), axis)))));
        }
        Label summary = new Label();
        summary.addClass(SUMMARY_CLASS);
        summary.bindDataSource(SupplierDataSource.of(() -> {
            float[] values = readout.get();
            if (CompositionReadout.pH(values) == 0.0F) {
                return Component.translatable("gui." + SculkDreams.MODID + ".composition.empty");
            }
            return Component.translatable("gui." + SculkDreams.MODID + ".composition.summary",
                    CompositionReadout.grade(values),
                    String.valueOf(CompositionReadout.pH(values)),
                    String.valueOf(CompositionReadout.tempC(values)));
        }));
        addChild(summary);
    }

    public static Component axisName(Axis axis) {
        return Component.translatable("gui." + SculkDreams.MODID + ".axis." + axis.getSerializedName());
    }
}
