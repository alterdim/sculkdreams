package li.gerard.sculkdreams.gametest;

import li.gerard.sculkdreams.SculkDreams;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class ModGameTests {
    private static final Identifier EMPTY_STRUCTURE = Identifier.withDefaultNamespace("empty");
    private static final Identifier TEST_BAY_STRUCTURE = SculkDreams.id("test_bay");
    private static final String SHARED_ENVIRONMENT = "default";
    private static final String ISOLATED_ENVIRONMENT = "isolated";
    private static final int SHORT_TEST_TICKS = 100;
    private static final int NETWORK_TEST_TICKS = 200;
    private static final int LONG_TEST_TICKS = 400;
    private static final int ROTATION_TEST_TICKS = 800;

    private static final DeferredRegister<Consumer<GameTestHelper>> TEST_FUNCTIONS = DeferredRegister.create(
            Registries.TEST_FUNCTION, SculkDreams.MODID);
    private static final List<Definition> DEFINITIONS = new ArrayList<>();

    static {
        add("composition_mixes_by_volume", CompositionTests::mixesByVolume, EMPTY_STRUCTURE, SHORT_TEST_TICKS, SHARED_ENVIRONMENT);
        add("composition_codecs_round_trip", CompositionTests::codecsRoundTrip, EMPTY_STRUCTURE, SHORT_TEST_TICKS, SHARED_ENVIRONMENT);
        add("grade_follows_json_limits", CompositionTests::gradeFollowsJsonLimits, EMPTY_STRUCTURE, SHORT_TEST_TICKS, SHARED_ENVIRONMENT);
        add("quantised_stacks_merge", CompositionTests::quantisedStacksMerge, EMPTY_STRUCTURE, SHORT_TEST_TICKS, SHARED_ENVIRONMENT);
        add("intake_profiles_follow_biome_and_weather", CompositionTests::intakeProfilesFollowBiomeAndWeather,
                EMPTY_STRUCTURE, SHORT_TEST_TICKS, SHARED_ENVIRONMENT);
        add("every_item_is_craftable_and_every_block_drops", DataTests::everyItemIsCraftableAndEveryBlockDrops,
                EMPTY_STRUCTURE, SHORT_TEST_TICKS, SHARED_ENVIRONMENT);
        add("pump_moves_water_at_redstone_scaled_rate", NetworkTests::pumpMovesWaterAtRedstoneScaledRate,
                TEST_BAY_STRUCTURE, NETWORK_TEST_TICKS, SHARED_ENVIRONMENT);
        add("sources_blend_by_volume", NetworkTests::sourcesBlendByVolume, TEST_BAY_STRUCTURE, NETWORK_TEST_TICKS, SHARED_ENVIRONMENT);
        add("junction_splits_by_valve_opening", NetworkTests::junctionSplitsByValveOpening,
                TEST_BAY_STRUCTURE, NETWORK_TEST_TICKS, SHARED_ENVIRONMENT);
        add("breaking_pipe_conserves_fluid", NetworkTests::breakingPipeConservesFluid,
                TEST_BAY_STRUCTURE, NETWORK_TEST_TICKS, SHARED_ENVIRONMENT);
        add("media_filter_removes_solids_and_clogs", UnitTests::mediaFilterRemovesSolidsAndClogs,
                TEST_BAY_STRUCTURE, LONG_TEST_TICKS, SHARED_ENVIRONMENT);
        add("backwash_lowers_clog_and_flushes_solids", UnitTests::backwashLowersClogAndFlushesSolids,
                TEST_BAY_STRUCTURE, NETWORK_TEST_TICKS, SHARED_ENVIRONMENT);
        add("unit_state_survives_reload", UnitTests::unitStateSurvivesReload, TEST_BAY_STRUCTURE, SHORT_TEST_TICKS, SHARED_ENVIRONMENT);
        add("instrument_drives_filter_rotation", UnitTests::instrumentDrivesFilterRotation,
                TEST_BAY_STRUCTURE, ROTATION_TEST_TICKS, SHARED_ENVIRONMENT);
        add("screens_build_and_rpc_methods_resolve", UnitTests::screensBuildAndRpcMethodsResolve,
                TEST_BAY_STRUCTURE, SHORT_TEST_TICKS, SHARED_ENVIRONMENT);
        add("port_serves_plain_fluid_handlers", UnitTests::portServesPlainFluidHandlers,
                TEST_BAY_STRUCTURE, SHORT_TEST_TICKS, SHARED_ENVIRONMENT);
        add("network_contents_survive_reload", NetworkTests::networkContentsSurviveReload,
                TEST_BAY_STRUCTURE, NETWORK_TEST_TICKS, ISOLATED_ENVIRONMENT);
    }

    private ModGameTests() {
    }

    public static void register(IEventBus modEventBus) {
        TEST_FUNCTIONS.register(modEventBus);
        modEventBus.addListener(ModGameTests::registerTests);
    }

    private static void add(String name, Consumer<GameTestHelper> function, Identifier structure, int maxTicks, String environment) {
        DEFINITIONS.add(new Definition(name, structure, maxTicks, environment));
        TEST_FUNCTIONS.register(name, () -> function);
    }

    private static void registerTests(RegisterGameTestsEvent event) {
        Map<String, Holder<TestEnvironmentDefinition<?>>> environments = new HashMap<>();
        for (Definition definition : DEFINITIONS) {
            Holder<TestEnvironmentDefinition<?>> environment = environments.computeIfAbsent(
                    definition.environment(), name -> event.registerEnvironment(SculkDreams.id(name)));
            Identifier id = SculkDreams.id(definition.name());
            TestData<Holder<TestEnvironmentDefinition<?>>> data = new TestData<>(
                    environment, definition.structure(), definition.maxTicks(), 0, true);
            event.registerTest(id, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, id), data));
        }
    }

    private record Definition(String name, Identifier structure, int maxTicks, String environment) {
    }
}
