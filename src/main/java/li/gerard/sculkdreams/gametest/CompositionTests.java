package li.gerard.sculkdreams.gametest;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import li.gerard.sculkdreams.composition.Axis;
import li.gerard.sculkdreams.composition.Composition;
import li.gerard.sculkdreams.composition.GradeTable;
import li.gerard.sculkdreams.composition.QuantisationScale;
import li.gerard.sculkdreams.data.IntakeProfile;
import li.gerard.sculkdreams.data.IntakeProfiles;
import li.gerard.sculkdreams.data.WaterData;
import li.gerard.sculkdreams.data.Weather;
import li.gerard.sculkdreams.fluid.ProcessWater;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.HashSet;
import java.util.Set;

public final class CompositionTests {
    private static final float TOLERANCE = 1.0E-4F;

    private CompositionTests() {
    }

    static void mixesByVolume(GameTestHelper helper) {
        Composition dirty = new Composition(axisRamp(100.0F), 6.0F, 10.0F);
        Composition clean = new Composition(axisRamp(20.0F), 8.0F, 30.0F);
        Composition mixed = Composition.mix(dirty, 300.0, clean, 100.0);
        for (Axis axis : Axis.VALUES) {
            float expected = (dirty.ppm(axis) * 300.0F + clean.ppm(axis) * 100.0F) / 400.0F;
            assertClose(helper, mixed.ppm(axis), expected, axis.getSerializedName());
        }
        assertClose(helper, mixed.pH(), 6.5F, "pH");
        assertClose(helper, mixed.tempC(), 15.0F, "tempC");
        helper.assertValueEqual(Composition.mix(dirty, 0.0, clean, 50.0), clean, "mix into an empty volume");
        helper.assertValueEqual(Composition.mix(dirty, 50.0, clean, 0.0), dirty, "mix of an empty volume");
        helper.succeed();
    }

    static void codecsRoundTrip(GameTestHelper helper) {
        Composition original = new Composition(axisRamp(3.25F), 5.5F, 42.0F);
        JsonElement json = Composition.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        helper.assertValueEqual(Composition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow(), original, "composition from JSON");

        RegistryAccess registries = helper.getLevel().registryAccess();
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries, ConnectionType.NEOFORGE);
        Composition.STREAM_CODEC.encode(buffer, original);
        helper.assertValueEqual(Composition.STREAM_CODEC.decode(buffer), original, "composition from stream");

        FluidStack stack = ProcessWater.stack(750, original);
        JsonElement stackJson = FluidStack.CODEC.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), stack).getOrThrow();
        FluidStack decoded = FluidStack.CODEC.parse(registries.createSerializationContext(JsonOps.INSTANCE), stackJson).getOrThrow();
        helper.assertTrue(FluidStack.matches(stack, decoded), "fluid stack changed in codec round trip");
        helper.assertValueEqual(ProcessWater.compositionOf(decoded), original, "composition component from JSON");

        FluidStack.STREAM_CODEC.encode(buffer, stack);
        FluidStack streamed = FluidStack.STREAM_CODEC.decode(buffer);
        helper.assertTrue(FluidStack.matches(stack, streamed), "fluid stack changed in stream round trip");
        helper.assertValueEqual(ProcessWater.compositionOf(new FluidStack(stack.getFluid(), 1)), Composition.PURE, "composition of a bare stack");
        helper.succeed();
    }

    static void gradeFollowsJsonLimits(GameTestHelper helper) {
        GradeTable table = WaterData.gradeTable();
        helper.assertValueEqual(table.gradeOf(Composition.PURE), GradeTable.MAX_GRADE, "grade of pure water");
        helper.assertValueEqual(GradeTable.EMPTY.gradeOf(Composition.PURE), 0, "grade without a table");

        Composition filthy = new Composition(axisRamp(1.0E9F), Composition.NEUTRAL_PH, Composition.AMBIENT_TEMP_C);
        helper.assertValueEqual(table.gradeOf(filthy), 0, "grade of filthy water");

        int previous = GradeTable.MAX_GRADE;
        float solids = 0.001F;
        while (solids < 1.0E6F) {
            int grade = table.gradeOf(Composition.PURE.with(Axis.SOLIDS, solids));
            helper.assertTrue(grade <= previous, "grade rose from " + previous + " to " + grade + " at " + solids + " ppm solids");
            previous = grade;
            solids *= 2.0F;
        }
        helper.assertValueEqual(previous, 0, "grade at extreme solids");
        helper.succeed();
    }

    static void quantisedStacksMerge(GameTestHelper helper) {
        QuantisationScale scale = WaterData.quantisationScale()
                .orElseThrow(() -> helper.assertionException("quantisation scale did not load"));
        helper.assertValueEqual(scale.steps(), 16, "quantisation steps");

        Composition first = Composition.PURE.with(Axis.SOLIDS, 100.0F).with(Axis.IONS, 3.1F);
        Composition second = Composition.PURE.with(Axis.SOLIDS, 101.5F).with(Axis.IONS, 3.0F);
        FluidStack firstStack = ProcessWater.quantisedStack(400, first);
        FluidStack secondStack = ProcessWater.quantisedStack(600, second);
        helper.assertFalse(FluidStack.isSameFluidSameComponents(ProcessWater.stack(400, first), ProcessWater.stack(600, second)),
                "exact compositions should differ");
        helper.assertTrue(FluidStack.isSameFluidSameComponents(firstStack, secondStack), "quantised stacks do not merge");

        Set<Float> levels = new HashSet<>();
        float ppm = scale.minPpm() / 1000.0F;
        while (ppm < scale.maxPpm() * 1000.0F) {
            float quantised = scale.quantisePpm(ppm);
            levels.add(quantised);
            assertClose(helper, scale.quantisePpm(quantised), quantised, "re-quantised " + ppm);
            ppm *= 1.07F;
        }
        levels.add(scale.quantisePpm(0.0F));
        helper.assertValueEqual(levels.size(), scale.steps(), "distinct quantised levels");
        helper.assertValueEqual(scale.quantisePpm(0.0F), 0.0F, "quantised zero");
        helper.succeed();
    }

    static void intakeProfilesFollowBiomeAndWeather(GameTestHelper helper) {
        IntakeProfiles profiles = WaterData.intakeProfiles();
        IntakeProfile river = profileOf(helper, profiles, Biomes.RIVER);
        IntakeProfile swamp = profileOf(helper, profiles, Biomes.SWAMP);
        IntakeProfile plains = profileOf(helper, profiles, Biomes.PLAINS);
        helper.assertFalse(river.isFallback(), "river uses the fallback profile");
        helper.assertFalse(swamp.isFallback(), "swamp uses the fallback profile");
        helper.assertTrue(plains.isFallback(), "plains does not use the fallback profile");
        helper.assertFalse(river.equals(swamp), "river and swamp share a profile");

        for (Axis axis : Axis.VALUES) {
            float clear = swamp.compositionIn(Weather.CLEAR).ppm(axis);
            assertClose(helper, clear, swamp.composition().ppm(axis), "clear " + axis.getSerializedName());
            assertClose(helper, swamp.compositionIn(Weather.RAIN).ppm(axis), clear * swamp.weather().rain().get(axis),
                    "rain " + axis.getSerializedName());
            assertClose(helper, swamp.compositionIn(Weather.THUNDER).ppm(axis), clear * swamp.weather().thunder().get(axis),
                    "thunder " + axis.getSerializedName());
        }
        helper.assertTrue(swamp.compositionIn(Weather.THUNDER).ppm(Axis.SOLIDS) > swamp.composition().ppm(Axis.SOLIDS),
                "thunder does not raise swamp solids");
        helper.succeed();
    }

    private static IntakeProfile profileOf(GameTestHelper helper, IntakeProfiles profiles, ResourceKey<Biome> biomeKey) {
        Holder<Biome> biome = helper.getLevel().registryAccess().lookupOrThrow(Registries.BIOME).getOrThrow(biomeKey);
        return profiles.profileFor(biome)
                .orElseThrow(() -> helper.assertionException("no intake profile for " + biomeKey.identifier()));
    }

    private static float[] axisRamp(float scale) {
        float[] ppm = new float[Axis.COUNT];
        for (int index = 0; index < Axis.COUNT; index++) {
            ppm[index] = scale * (index + 1);
        }
        return ppm;
    }

    private static void assertClose(GameTestHelper helper, float actual, float expected, String name) {
        float allowed = TOLERANCE * Math.max(1.0F, Math.abs(expected));
        helper.assertTrue(Math.abs(actual - expected) <= allowed, name + " was " + actual + " but expected " + expected);
    }
}
