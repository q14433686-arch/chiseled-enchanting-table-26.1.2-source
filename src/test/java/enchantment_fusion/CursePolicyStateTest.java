package enchantment_fusion;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import enchantment_fusion.model.CursePolicyState;
import enchantment_fusion.model.CursePolicyState.ReadStatus;
import enchantment_fusion.model.FusedEnchantmentList;
import enchantment_fusion.model.FusedPair;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.Test;

/** Model and codec tests only; no lock, death, payment, menu or game behavior is enabled here. */
class CursePolicyStateTest {
    private final UUID item = UUID.randomUUID(), installation = UUID.randomUUID(), owner = UUID.randomUUID();
    private final FusedPair binding = FusedPair.clean("minecraft:sharpness", 4, CursePolicyState.BINDING, 1);
    private final FusedPair vanishing = FusedPair.clean("minecraft:protection", 3, CursePolicyState.VANISHING, 1);

    private CursePolicyState installed() { return CursePolicyState.empty(item).install(0, installation, binding); }
    private CursePolicyState bound() { return installed().bind(0, installation, binding, owner).orElseThrow(); }
    private FusedEnchantmentList list(FusedPair... pairs) { return new FusedEnchantmentList(List.of(pairs)); }
    private CustomData fresh(CursePolicyState policy, CustomData previous, FusedEnchantmentList pairs) {
        return policy.writeIfUnchanged(previous, FusedEnchantmentList.EMPTY, null, pairs).orElseThrow();
    }

    @Test void absentMetadataRemainsLegacyEvenWhenThePairContainsACurse() {
        assertEquals(ReadStatus.ABSENT, CursePolicyState.read(null, list(binding)).status());
        assertEquals(ReadStatus.ABSENT, CursePolicyState.read(CustomData.EMPTY, list(vanishing)).status());
        CompoundTag other = new CompoundTag(); other.putString("another_mod:data", "keep");
        assertEquals(ReadStatus.ABSENT, CursePolicyState.read(CustomData.of(other), list(binding)).status());
    }

    @Test void persistentAndVanillaCustomDataWireRoundTripWithoutTouchingOtherData() {
        CursePolicyState policy = bound().release(item, 0, installation, binding, owner).orElseThrow();
        CompoundTag other = new CompoundTag(); other.putString("another_mod:data", "keep");
        CompoundTag nested = new CompoundTag(); nested.putInt("value", 17); other.put("nested", nested);
        CustomData original = CustomData.of(other), updated = fresh(policy, original, list(binding));
        assertFalse(original.copyTag().contains(CursePolicyState.STORAGE_KEY));
        assertEquals(other.get("another_mod:data"), updated.copyTag().get("another_mod:data"));
        assertEquals(other.get("nested"), updated.copyTag().get("nested"));
        var decoded = CursePolicyState.read(updated, list(binding));
        assertEquals(ReadStatus.VALID, decoded.status());
        assertEquals(policy, decoded.state());
        var json = CursePolicyState.CODEC.encodeStart(JsonOps.INSTANCE, policy).result().orElseThrow();
        assertEquals(policy, CursePolicyState.CODEC.parse(JsonOps.INSTANCE, json).result().orElseThrow());
        var bytes = Unpooled.buffer();
        try {
            CustomData.STREAM_CODEC.encode(bytes, updated);
            CustomData wire = CustomData.STREAM_CODEC.decode(bytes);
            assertEquals(0, bytes.readableBytes());
            assertEquals(updated, wire);
            assertEquals(policy, CursePolicyState.read(wire, list(binding)).state());
        } finally { bytes.release(); }
    }

    @Test void badFutureOrMismatchedMetadataIsInvalidNotLegacy() {
        CompoundTag wrongType = new CompoundTag(); wrongType.putString(CursePolicyState.STORAGE_KEY, "not a compound");
        assertEquals(ReadStatus.INVALID, CursePolicyState.read(CustomData.of(wrongType), list(binding)).status());
        CustomData encoded = fresh(installed(), CustomData.EMPTY, list(binding));
        assertEquals(ReadStatus.INVALID, CursePolicyState.read(encoded, list(vanishing)).status());
        assertEquals(ReadStatus.INVALID, CursePolicyState.read(encoded, FusedEnchantmentList.EMPTY).status());
        CompoundTag future = encoded.copyTag();
        ((CompoundTag) future.get(CursePolicyState.STORAGE_KEY)).putInt("version", CursePolicyState.VERSION + 1);
        assertEquals(ReadStatus.INVALID, CursePolicyState.read(CustomData.of(future), list(binding)).status());
    }

    @Test void storagePreparationRejectsCorruptionStaleStateAndDifferentItems() {
        CursePolicyState oldState = bound();
        CustomData before = fresh(oldState, CustomData.EMPTY, list(binding));
        CursePolicyState next = oldState.release(item, 0, installation, binding, owner).orElseThrow();
        CustomData changed = next.writeIfUnchanged(before, list(binding), oldState, list(binding)).orElseThrow();
        assertEquals(next, CursePolicyState.read(changed, list(binding)).state());
        assertEquals(oldState, CursePolicyState.read(before, list(binding)).state(), "preparation leaves the input untouched");
        assertTrue(next.writeIfUnchanged(changed, list(binding), oldState, list(binding)).isEmpty(), "stale expected policy");
        assertTrue(next.writeIfUnchanged(before, list(binding), null, list(binding)).isEmpty(), "not a legacy item");
        assertTrue(next.writeIfUnchanged(before, list(vanishing), oldState, list(binding)).isEmpty(), "old pair changed");
        assertTrue(next.writeIfUnchanged(before, list(binding), oldState, list(vanishing)).isEmpty(), "new pair mismatch");
        CursePolicyState differentItem = CursePolicyState.empty(UUID.randomUUID()).install(0, UUID.randomUUID(), binding);
        assertTrue(differentItem.writeIfUnchanged(before, list(binding), oldState, list(binding)).isEmpty());
        CompoundTag bad = before.copyTag(); bad.putString(CursePolicyState.STORAGE_KEY, "future or corrupt");
        CustomData corrupt = CustomData.of(bad);
        assertTrue(next.writeIfUnchanged(corrupt, list(binding), null, list(binding)).isEmpty());
        assertTrue(next.writeIfUnchanged(corrupt, list(binding), oldState, list(binding)).isEmpty());
        assertEquals("future or corrupt", corrupt.copyTag().getStringOr(CursePolicyState.STORAGE_KEY, ""));
    }

    @Test void releaseIsBoundToItemInstallationPairAndOwnerAndCannotBeReplayed() {
        CursePolicyState state = bound();
        assertTrue(installed().release(item, 0, installation, binding, owner).isEmpty(), "unbound is not proof of owner");
        assertTrue(state.release(UUID.randomUUID(), 0, installation, binding, owner).isEmpty());
        assertTrue(state.release(item, 0, UUID.randomUUID(), binding, owner).isEmpty());
        assertTrue(state.release(item, 0, installation, binding.withPrimaryLevel(3), owner).isEmpty());
        assertTrue(state.release(item, 1, installation, binding, owner).isEmpty());
        assertTrue(state.release(item, 0, installation, binding, UUID.randomUUID()).isEmpty());
        CursePolicyState released = state.release(item, 0, installation, binding, owner).orElseThrow();
        assertFalse(state.entry(0).orElseThrow().released(), "preparation does not mutate the original state");
        assertTrue(released.entry(0).orElseThrow().released());
        assertEquals(binding, released.entry(0).orElseThrow().pair());
        assertEquals(owner, released.entry(0).orElseThrow().boundOwner().orElseThrow());
        assertTrue(released.release(item, 0, installation, binding, owner).isEmpty());
    }

    @Test void ownerCannotBeReassignedAndNonBindingDirectionsCannotBeReleased() {
        CursePolicyState state = bound();
        assertTrue(state.bind(0, installation, binding, UUID.randomUUID()).isEmpty());
        assertSame(state, state.bind(0, installation, binding, owner).orElseThrow());
        CursePolicyState vanish = CursePolicyState.empty(item).install(0, installation, vanishing);
        assertTrue(vanish.bind(0, installation, vanishing, owner).isEmpty());
        assertTrue(vanish.release(item, 0, installation, vanishing, owner).isEmpty());
    }

    @Test void explicitTransformsKeepThisInstallationButUnrelatedReplacementDoesNot() {
        CursePolicyState released = bound().release(item, 0, installation, binding, owner).orElseThrow();
        FusedPair raised = binding.withPrimaryLevel(5);
        CursePolicyState upgraded = released.transform(0, installation, binding, raised).orElseThrow();
        assertTrue(upgraded.matches(list(raised)));
        assertTrue(upgraded.entry(0).orElseThrow().released());
        assertEquals(installation, upgraded.entry(0).orElseThrow().installationId());
        CursePolicyState flipped = upgraded.transform(0, installation, raised, raised.flipped()).orElseThrow();
        assertTrue(flipped.entry(0).orElseThrow().released());
        assertTrue(flipped.release(item, 0, installation, raised.flipped(), owner).isEmpty());
        assertEquals(upgraded, flipped.transform(0, installation, raised.flipped(), raised).orElseThrow());
        assertTrue(upgraded.transform(0, UUID.randomUUID(), raised, raised.flipped()).isEmpty());
        assertTrue(upgraded.transform(0, installation, binding, binding.flipped()).isEmpty());
        assertTrue(upgraded.transform(0, installation, raised, vanishing).isEmpty());
    }

    @Test void extractionCompactsOtherEntriesAndNewInstallationNeverInheritsRelease() {
        UUID otherInstall = UUID.randomUUID();
        CursePolicyState both = bound().release(item, 0, installation, binding, owner).orElseThrow()
            .install(1, otherInstall, vanishing);
        CursePolicyState compacted = both.removeAndCompact(0);
        assertTrue(compacted.matches(list(vanishing)));
        assertEquals(otherInstall, compacted.entry(0).orElseThrow().installationId());
        assertFalse(compacted.entry(0).orElseThrow().released());
        UUID replacement = UUID.randomUUID();
        CursePolicyState reinstalled = compacted.install(1, replacement, binding);
        assertTrue(reinstalled.matches(list(vanishing, binding)));
        assertTrue(reinstalled.entry(1).orElseThrow().boundOwner().isEmpty());
        assertFalse(reinstalled.entry(1).orElseThrow().released());
        assertTrue(reinstalled.release(item, 1, installation, binding, owner).isEmpty());
        CursePolicyState onAnotherItem = CursePolicyState.empty(UUID.randomUUID()).install(0, UUID.randomUUID(), binding);
        assertFalse(onAnotherItem.entry(0).orElseThrow().released());
    }

    @Test void duplicateSlotsInstallationsAndUnownedReleaseAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> installed().install(0, UUID.randomUUID(), vanishing));
        assertThrows(IllegalArgumentException.class, () -> installed().install(1, installation, vanishing));
        JsonObject json = CursePolicyState.CODEC.encodeStart(JsonOps.INSTANCE, installed()).result().orElseThrow().getAsJsonObject();
        json.getAsJsonArray("entries").add(json.getAsJsonArray("entries").get(0).deepCopy());
        assertTrue(CursePolicyState.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent());
        JsonObject noOwner = CursePolicyState.CODEC.encodeStart(JsonOps.INSTANCE, installed()).result().orElseThrow().getAsJsonObject();
        noOwner.getAsJsonArray("entries").get(0).getAsJsonObject().addProperty("released", true);
        assertTrue(CursePolicyState.CODEC.parse(JsonOps.INSTANCE, noOwner).error().isPresent());
    }
}
