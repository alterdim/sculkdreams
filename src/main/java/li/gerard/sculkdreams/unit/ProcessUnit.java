package li.gerard.sculkdreams.unit;

import java.util.List;

public interface ProcessUnit {
    void process(UnitFlows flows);

    double flowCap(PortRole entryRole);

    List<String> valueNames();

    double value(String name);
}
