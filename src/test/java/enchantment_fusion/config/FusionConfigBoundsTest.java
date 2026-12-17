package enchantment_fusion.config;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Configuration validation tests, not evidence of in-game skill execution. */
class FusionConfigBoundsTest {
    @Test
    void allBundledSignatureNumbersAcceptTheirDefaultsAndActualRuntimeBoundaries() throws Exception {
        Path source = Path.of("src/main/resources/data/enchantment_fusion/enchantment_fusion/signatures.json");
        JsonObject signatures = JsonParser.parseString(Files.readString(source, StandardCharsets.UTF_8))
            .getAsJsonObject().getAsJsonObject("signatures");
        int count = 0;
        for (var signature : signatures.entrySet()) {
            for (var field : signature.getValue().getAsJsonObject().entrySet()) {
                if (!field.getValue().isJsonPrimitive() || !field.getValue().getAsJsonPrimitive().isNumber()) continue;
                List<String> path = List.of("signatures", signature.getKey(), field.getKey());
                var bounds = SignatureConfigBounds.forPath(path);
                assertNotNull(bounds, "Missing signature bounds for " + path);
                FusionConfigStore.validateLeaf("signatures", path, field.getValue(), field.getValue());
                FusionConfigStore.validateLeaf("signatures", path, field.getValue(), new JsonPrimitive(bounds.min()));
                FusionConfigStore.validateLeaf("signatures", path, field.getValue(), new JsonPrimitive(bounds.max()));
                assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateLeaf(
                    "signatures", path, field.getValue(), new JsonPrimitive(bounds.min() - 1)), path.toString());
                assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateLeaf(
                    "signatures", path, field.getValue(), new JsonPrimitive(bounds.max() + 1)), path.toString());
                assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateLeaf(
                    "signatures", path, field.getValue(), new JsonPrimitive(bounds.min() + 0.5)), path.toString());
                count++;
            }
        }
        assertTrue(count >= 100, "Expected bundled numeric parameter coverage");
    }

    @Test
    void intTypeDoesNotDependOnDatapackNumberSpelling() {
        List<String> path = List.of("signatures", "phantom_assassin_step", "energy_capacity_ticks");
        JsonPrimitive previous = new JsonPrimitive(200.0);
        assertDoesNotThrow(() -> FusionConfigStore.validateLeaf("signatures", path, previous, new JsonPrimitive(200)));
        assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateLeaf(
            "signatures", path, previous, new JsonPrimitive(200.5)));
        assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateLeaf(
            "signatures", path, previous, new JsonPrimitive(Double.NaN)));
        assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateLeaf(
            "signatures", path, previous, new JsonPrimitive(Double.POSITIVE_INFINITY)));
        assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateLeaf(
            "signatures", path, previous, new JsonPrimitive("200")));
    }

    @Test
    void sameLeafNameCanHaveDistinctSignatureBounds() {
        var fire = SignatureConfigBounds.forPath(List.of("signatures", "wildfire_arc", "lifetime_ticks"));
        var wind = SignatureConfigBounds.forPath(List.of("signatures", "cyclone_repulse", "lifetime_ticks"));
        assertEquals(new SignatureConfigBounds.Bounds(20, 400), fire);
        assertEquals(new SignatureConfigBounds.Bounds(10, 400), wind);
        assertNull(SignatureConfigBounds.forPath(List.of("signatures", "third_party", "lifetime_ticks")));
        // A datapack may add a field already consumed by the reverse signature.
        List<String> optional = List.of("signatures", "crystal_snare", "candidate_ticks");
        assertDoesNotThrow(() -> FusionConfigStore.validateLeaf("signatures", optional,
            new JsonPrimitive(40), new JsonPrimitive(400)));
        assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateLeaf("signatures", optional,
            new JsonPrimitive(40), new JsonPrimitive(401)));
        // Other datapack-defined fields retain their existing generic validation.
        assertDoesNotThrow(() -> FusionConfigStore.validateLeaf("signatures",
            List.of("signatures", "third_party", "custom_probability"), new JsonPrimitive(0.5), new JsonPrimitive(0.75)));
        assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateLeaf("signatures",
            List.of("signatures", "third_party", "custom_probability"), new JsonPrimitive(0.5), new JsonPrimitive(2)));
    }

    @Test
    void legacyOverridesKeepPreviouslyAcceptedValuesWithoutAllowingNewInvalidUpdates() {
        JsonObject base = JsonParser.parseString("""
            {"signatures":{"signatures":{"phantom_assassin_step":{"energy_capacity_ticks":200},
              "overflow_plating":{"growth_cap_percent":200}}},"economy":{"low_fail_chance":0.0}}
            """).getAsJsonObject();
        JsonObject oldOverrides = JsonParser.parseString("""
            {"signatures":{"signatures":{"phantom_assassin_step":{"energy_capacity_ticks":0}}},
             "economy":{"low_fail_chance":0.25}}
            """).getAsJsonObject();
        List<String> path = List.of("signatures", "phantom_assassin_step", "energy_capacity_ticks");
        assertDoesNotThrow(() -> FusionConfigStore.validateOverrides(base, oldOverrides),
            "Do not discard unrelated overrides when an old 0..1 value was previously allowed");
        assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateLeaf(
            "signatures", path, new JsonPrimitive(200), new JsonPrimitive(0)),
            "A new UI edit must use the real runtime range");
        oldOverrides.getAsJsonObject("signatures").getAsJsonObject("signatures")
            .getAsJsonObject("phantom_assassin_step").addProperty("energy_capacity_ticks", 1201);
        assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateOverrides(base, oldOverrides));
        JsonObject notPreviouslyAllowed = JsonParser.parseString("""
            {"signatures":{"signatures":{"overflow_plating":{"growth_cap_percent":1}}}}
            """).getAsJsonObject();
        assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateOverrides(base, notPreviouslyAllowed),
            "Legacy fallback must honor old explicit bounds, not allow any 0..1 value");
    }

    @Test
    void bindingReleaseFeeIsAnIntegralLevelCountForUiAndSavedOverrides() {
        List<String> path = List.of("binding_release_xp");
        JsonPrimitive old = new JsonPrimitive(10.0);
        for (int allowed : List.of(0, 10, 100)) {
            assertDoesNotThrow(() -> FusionConfigStore.validateLeaf("economy", path, old, new JsonPrimitive(allowed)));
        }
        for (double rejected : List.of(-1.0, 10.5, 101.0)) {
            assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateLeaf(
                "economy", path, old, new JsonPrimitive(rejected)));
        }
        JsonObject base = JsonParser.parseString("{\"economy\":{\"binding_release_xp\":10}}").getAsJsonObject();
        JsonObject changed = JsonParser.parseString("{\"economy\":{\"binding_release_xp\":25}}").getAsJsonObject();
        assertDoesNotThrow(() -> FusionConfigStore.validateOverrides(base, changed));
        changed.getAsJsonObject("economy").addProperty("binding_release_xp", 100.1);
        assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateOverrides(base, changed));
    }

    @Test
    void savedOverridesUseTheSameChecksAndStillRejectUnknownLeaves() {
        JsonObject base = JsonParser.parseString("""
            {"signatures":{"signatures":{"phantom_assassin_step":{"energy_capacity_ticks":200}}}}
            """).getAsJsonObject();
        JsonObject valid = JsonParser.parseString("""
            {"signatures":{"signatures":{"phantom_assassin_step":{"energy_capacity_ticks":1200}}}}
            """).getAsJsonObject();
        assertDoesNotThrow(() -> FusionConfigStore.validateOverrides(base, valid));
        valid.getAsJsonObject("signatures").getAsJsonObject("signatures").getAsJsonObject("phantom_assassin_step")
            .addProperty("energy_capacity_ticks", 1201);
        assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateOverrides(base, valid));
        JsonObject unknown = JsonParser.parseString("""
            {"signatures":{"signatures":{"phantom_assassin_step":{"not_an_existing_field":200}}}}
            """).getAsJsonObject();
        assertThrows(IllegalArgumentException.class, () -> FusionConfigStore.validateOverrides(base, unknown));
    }
}
