package li.gerard.sculkdreams.unit;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.composition.Axis;
import li.gerard.sculkdreams.composition.CompositionBuffer;
import li.gerard.sculkdreams.network.Parcel;

import java.util.List;

public final class MediaFilterUnit implements ProcessUnit {
    public static final String CLOG = "clog";
    public static final UnitType<Definition> TYPE = new UnitType<>(
            SculkDreams.id("media_filter"), Definition.CODEC, MediaFilterUnit::new);

    private static final List<String> VALUE_NAMES = List.of(CLOG);

    private final Definition definition;
    private final UnitState state;
    private final double solidsCapacity;
    private final CompositionBuffer scratch = new CompositionBuffer();

    public MediaFilterUnit(Definition definition, UnitState state, int interiorVolume) {
        this.definition = definition;
        this.state = state;
        this.solidsCapacity = definition.solidsCapacityPerBlock() * interiorVolume;
    }

    public double clog() {
        return state.get(CLOG, 0.0);
    }

    public double removalAt(double clog) {
        if (clog <= definition.clogThreshold()) {
            return definition.removal();
        }
        double beyond = (clog - definition.clogThreshold()) / (1.0 - definition.clogThreshold());
        return definition.removal() + (definition.removalAtFullClog() - definition.removal()) * Math.min(beyond, 1.0);
    }

    @Override
    public double flowCap(PortRole entryRole) {
        return switch (entryRole) {
            case IN -> definition.baseFlow() * (1.0 - clog());
            case OUT -> definition.backwashFlow();
            case WASTE, REAGENT -> 0.0;
        };
    }

    @Override
    public void process(UnitFlows flows) {
        double clog = clog();
        Parcel service = flows.entered(PortRole.IN);
        if (!service.isEmpty()) {
            scratch.set(service.composition());
            double incoming = service.volume() * scratch.ppm(Axis.SOLIDS);
            double captured = Math.min(incoming * removalAt(clog), (1.0 - clog) * solidsCapacity);
            scratch.setPpm(Axis.SOLIDS, (float) ((incoming - captured) / service.volume()));
            clog = Math.min(clog + captured / solidsCapacity, 1.0);
            flows.emit(PortRole.OUT, service.volume(), scratch);
        }
        Parcel backwash = flows.entered(PortRole.OUT);
        if (!backwash.isEmpty()) {
            scratch.set(backwash.composition());
            double released = Math.min(clog * solidsCapacity, backwash.volume() * definition.backwashCarryPpm());
            double carried = backwash.volume() * scratch.ppm(Axis.SOLIDS) + released;
            scratch.setPpm(Axis.SOLIDS, (float) (carried / backwash.volume()));
            clog = Math.max(clog - released / solidsCapacity, 0.0);
            flows.emit(PortRole.IN, backwash.volume(), scratch);
        }
        state.set(CLOG, clog);
    }

    @Override
    public List<String> valueNames() {
        return VALUE_NAMES;
    }

    @Override
    public double value(String name) {
        return CLOG.equals(name) ? clog() : Double.NaN;
    }

    public record Definition(double baseFlow, double backwashFlow, double removal, double clogThreshold,
                             double removalAtFullClog, double solidsCapacityPerBlock, double backwashCarryPpm) {
        private static final Codec<Double> FRACTION = Codec.doubleRange(0.0, 1.0);
        private static final Codec<Double> POSITIVE = Codec.doubleRange(Double.MIN_NORMAL, Double.MAX_VALUE);

        public static final Codec<Definition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                POSITIVE.fieldOf("base_flow_mb_per_second").forGetter(Definition::baseFlow),
                POSITIVE.fieldOf("backwash_flow_mb_per_second").forGetter(Definition::backwashFlow),
                FRACTION.fieldOf("solids_removal").forGetter(Definition::removal),
                Codec.doubleRange(0.0, 0.999).fieldOf("clog_threshold").forGetter(Definition::clogThreshold),
                FRACTION.fieldOf("solids_removal_at_full_clog").forGetter(Definition::removalAtFullClog),
                POSITIVE.fieldOf("solids_capacity_mb_ppm_per_interior_block").forGetter(Definition::solidsCapacityPerBlock),
                POSITIVE.fieldOf("backwash_carry_ppm").forGetter(Definition::backwashCarryPpm)
        ).apply(instance, Definition::new));
    }
}
