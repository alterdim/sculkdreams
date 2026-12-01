package li.gerard.sculkdreams.network;

import li.gerard.sculkdreams.composition.Axis;
import li.gerard.sculkdreams.data.WaterData;

import java.util.ArrayList;
import java.util.List;

public record Quantity(Kind kind, String name) {
    public static final String UNIT_PREFIX = "unit:";
    public static final Quantity FLOW = new Quantity(Kind.FLOW, "flow");
    public static final Quantity FILL = new Quantity(Kind.FILL, "fill");
    public static final Quantity GRADE = new Quantity(Kind.GRADE, "grade");
    public static final Quantity PH = new Quantity(Kind.PH, "ph");
    public static final Quantity TEMP_C = new Quantity(Kind.TEMP_C, "temp_c");

    public enum Kind {
        AXIS,
        PH,
        TEMP_C,
        GRADE,
        FLOW,
        FILL,
        UNIT
    }

    public static Quantity axis(Axis axis) {
        return new Quantity(Kind.AXIS, axis.getSerializedName());
    }

    public static Quantity unitValue(String valueName) {
        return new Quantity(Kind.UNIT, valueName);
    }

    public static List<Quantity> fixedChoices() {
        List<Quantity> choices = new ArrayList<>();
        for (Axis axis : Axis.VALUES) {
            choices.add(axis(axis));
        }
        choices.addAll(List.of(PH, TEMP_C, GRADE, FLOW, FILL));
        return choices;
    }

    public static Quantity parse(String id) {
        if (id.startsWith(UNIT_PREFIX)) {
            return unitValue(id.substring(UNIT_PREFIX.length()));
        }
        for (Quantity choice : fixedChoices()) {
            if (choice.id().equals(id)) {
                return choice;
            }
        }
        return FLOW;
    }

    public String id() {
        return kind == Kind.UNIT ? UNIT_PREFIX + name : name;
    }

    public Axis axis() {
        for (Axis axis : Axis.VALUES) {
            if (axis.getSerializedName().equals(name)) {
                return axis;
            }
        }
        return Axis.SOLIDS;
    }

    public double readContents(Parcel contents, double capacity) {
        return switch (kind) {
            case AXIS -> contents.isEmpty() ? 0.0 : contents.composition().ppm(axis());
            case PH -> contents.composition().pH();
            case TEMP_C -> contents.composition().tempC();
            case GRADE -> WaterData.gradeTable().gradeOf(contents.composition());
            case FILL -> capacity > 0.0 ? contents.volume() / capacity : 0.0;
            case FLOW, UNIT -> Double.NaN;
        };
    }
}
