package li.gerard.sculkdreams.data;

import li.gerard.sculkdreams.SculkDreams;
import li.gerard.sculkdreams.composition.Composition;
import li.gerard.sculkdreams.composition.GradeTable;
import li.gerard.sculkdreams.composition.QuantisationScale;
import li.gerard.sculkdreams.network.NetworkSettings;
import li.gerard.sculkdreams.unit.UnitDefinitions;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

import java.util.Map;
import java.util.Optional;

public final class WaterData {
    public static final Identifier GRADE_LIMITS_FILE = SculkDreams.id("water/grade_limits.json");
    public static final Identifier QUANTISATION_FILE = SculkDreams.id("water/quantisation.json");
    public static final Identifier NETWORK_SETTINGS_FILE = SculkDreams.id("water/network.json");
    public static final Identifier VANILLA_WATER_FILE = SculkDreams.id("water/vanilla_water.json");
    public static final String INTAKE_PROFILE_DIRECTORY = "water/intake_profile";

    private static volatile GradeTable gradeTable = GradeTable.EMPTY;
    private static volatile Optional<QuantisationScale> quantisationScale = Optional.empty();
    private static volatile IntakeProfiles intakeProfiles = IntakeProfiles.EMPTY;
    private static volatile Optional<NetworkSettings> networkSettings = Optional.empty();
    private static volatile Optional<Composition> vanillaWater = Optional.empty();

    private WaterData() {
    }

    public static GradeTable gradeTable() {
        return gradeTable;
    }

    public static Optional<QuantisationScale> quantisationScale() {
        return quantisationScale;
    }

    public static IntakeProfiles intakeProfiles() {
        return intakeProfiles;
    }

    public static Optional<NetworkSettings> networkSettings() {
        return networkSettings;
    }

    public static Optional<Composition> vanillaWater() {
        return vanillaWater;
    }

    public static int gradeOf(Composition composition) {
        return gradeTable.gradeOf(composition);
    }

    public static Composition quantise(Composition composition) {
        return quantisationScale.map(scale -> scale.quantise(composition)).orElse(composition);
    }

    public static void addReloadListeners(AddServerReloadListenersEvent event) {
        event.addListener(SculkDreams.id("grade_limits"), new SingleJsonReloadListener<>(
                GRADE_LIMITS_FILE, GradeTable.CODEC, loaded -> gradeTable = loaded.orElse(GradeTable.EMPTY)));
        event.addListener(SculkDreams.id("quantisation"), new SingleJsonReloadListener<>(
                QUANTISATION_FILE, QuantisationScale.CODEC, loaded -> quantisationScale = loaded));
        event.addListener(SculkDreams.id("network_settings"), new SingleJsonReloadListener<>(
                NETWORK_SETTINGS_FILE, NetworkSettings.CODEC, loaded -> networkSettings = loaded));
        event.addListener(SculkDreams.id("vanilla_water"), new SingleJsonReloadListener<>(
                VANILLA_WATER_FILE, Composition.CODEC, loaded -> vanillaWater = loaded));
        event.addListener(SculkDreams.id("unit_definitions"), new UnitDefinitions());
        event.addListener(SculkDreams.id("intake_profiles"), new IntakeProfileListener());
    }

    private static final class IntakeProfileListener extends SimpleJsonResourceReloadListener<IntakeProfile> {
        private IntakeProfileListener() {
            super(IntakeProfile.CODEC, FileToIdConverter.json(INTAKE_PROFILE_DIRECTORY));
        }

        @Override
        protected void apply(Map<Identifier, IntakeProfile> profiles, ResourceManager manager, ProfilerFiller profiler) {
            intakeProfiles = new IntakeProfiles(profiles);
            SculkDreams.LOGGER.info("Loaded {} intake profiles", profiles.size());
        }
    }
}
