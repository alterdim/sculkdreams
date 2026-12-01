package li.gerard.sculkdreams.unit;

import com.lowdragmc.lowdraglib2.syncdata.IPersistedSerializable;
import com.lowdragmc.lowdraglib2.syncdata.annotation.Persisted;

import java.util.Arrays;

public final class UnitState implements IPersistedSerializable {
    @Persisted
    private String[] names = new String[0];
    @Persisted
    private double[] values = new double[0];

    public double get(String name, double fallback) {
        int index = indexOf(name);
        return index >= 0 && index < values.length ? values[index] : fallback;
    }

    public void set(String name, double value) {
        int index = indexOf(name);
        if (index < 0 || index >= values.length) {
            String[] grownNames = Arrays.copyOf(names, names.length + 1);
            double[] grownValues = Arrays.copyOf(values, names.length + 1);
            grownNames[names.length] = name;
            grownValues[names.length] = value;
            names = grownNames;
            values = grownValues;
        } else {
            values[index] = value;
        }
    }

    private int indexOf(String name) {
        for (int index = 0; index < names.length; index++) {
            if (names[index].equals(name)) {
                return index;
            }
        }
        return -1;
    }
}
