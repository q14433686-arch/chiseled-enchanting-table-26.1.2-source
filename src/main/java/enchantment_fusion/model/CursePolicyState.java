package enchantment_fusion.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * Versioned, per-installation data for the proposed secondary-curse policy.
 * This model is deliberately not connected to station creation, player inventory,
 * death or skills yet. In particular, an absent tag means legacy, not a new lock.
 *
 * The eventual storage uses a namespaced entry in vanilla custom_data rather than
 * changing FusedPair's existing disk/network representation. It must be integrated
 * with all pair transformations and the held-item release transaction before any
 * runtime constraint is enabled.
 */
public record CursePolicyState(UUID itemId, List<Entry> entries) {
    public static final int VERSION = 1;
    public static final String STORAGE_KEY = "enchantment_fusion:curse_policy";
    public static final String BINDING = "minecraft:binding_curse";
    public static final String VANISHING = "minecraft:vanishing_curse";

    /** A unique installation on this item, not merely a slot number or pair fingerprint. */
    public record Entry(int slot, UUID installationId, FusedPair pair, Optional<UUID> boundOwner, boolean released) {
        public Entry {
            if (slot < 0 || slot >= FusedEnchantmentList.HARD_MAX_VESSEL_SLOTS)
                throw new IllegalArgumentException("invalid curse policy slot");
            Objects.requireNonNull(installationId, "installationId");
            Objects.requireNonNull(pair, "pair");
            Objects.requireNonNull(boundOwner, "boundOwner");
            if (!pair.involves(BINDING) && !pair.involves(VANISHING))
                throw new IllegalArgumentException("entry must contain a supported curse");
            if (released && (!pair.involves(BINDING) || boundOwner.isEmpty()))
                throw new IllegalArgumentException("release requires an owner and a binding curse");
        }
    }

    private record RawEntry(int slot, UUID installationId, FusedPair pair, Optional<UUID> owner, boolean released) {}
    private static final Codec<RawEntry> RAW_ENTRY_CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.intRange(0, FusedEnchantmentList.HARD_MAX_VESSEL_SLOTS - 1).fieldOf("slot").forGetter(RawEntry::slot),
        UUIDUtil.CODEC.fieldOf("installation_id").forGetter(RawEntry::installationId),
        FusedPair.CODEC.fieldOf("pair").forGetter(RawEntry::pair),
        UUIDUtil.CODEC.optionalFieldOf("bound_owner").forGetter(RawEntry::owner),
        Codec.BOOL.optionalFieldOf("released", false).forGetter(RawEntry::released)
    ).apply(instance, RawEntry::new));
    private static final Codec<Entry> ENTRY_CODEC = RAW_ENTRY_CODEC.comapFlatMap(raw -> {
        try { return DataResult.success(new Entry(raw.slot(), raw.installationId(), raw.pair(), raw.owner(), raw.released())); }
        catch (IllegalArgumentException | NullPointerException ex) { return DataResult.error(ex::getMessage); }
    }, entry -> new RawEntry(entry.slot(), entry.installationId(), entry.pair(), entry.boundOwner(), entry.released()));

    private record RawState(int version, UUID itemId, List<Entry> entries) {}
    private static final Codec<RawState> RAW_STATE_CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.INT.fieldOf("version").forGetter(RawState::version),
        UUIDUtil.CODEC.fieldOf("item_id").forGetter(RawState::itemId),
        ENTRY_CODEC.listOf(0, FusedEnchantmentList.HARD_MAX_VESSEL_SLOTS).fieldOf("entries").forGetter(RawState::entries)
    ).apply(instance, RawState::new));
    public static final Codec<CursePolicyState> CODEC = RAW_STATE_CODEC.comapFlatMap(raw -> {
        if (raw.version() != VERSION) return DataResult.error(() -> "unsupported curse policy version: " + raw.version());
        try { return DataResult.success(new CursePolicyState(raw.itemId(), raw.entries())); }
        catch (IllegalArgumentException | NullPointerException ex) { return DataResult.error(ex::getMessage); }
    }, state -> new RawState(VERSION, state.itemId(), state.entries()));

    public CursePolicyState {
        Objects.requireNonNull(itemId, "itemId");
        entries = List.copyOf(Objects.requireNonNull(entries, "entries"));
        if (entries.size() > FusedEnchantmentList.HARD_MAX_VESSEL_SLOTS)
            throw new IllegalArgumentException("too many curse policy entries");
        Set<Integer> slots = new HashSet<>();
        Set<UUID> installations = new HashSet<>();
        for (Entry entry : entries) {
            if (!slots.add(entry.slot()) || !installations.add(entry.installationId()))
                throw new IllegalArgumentException("duplicate curse policy slot or installation");
        }
    }

    public static CursePolicyState empty(UUID itemId) { return new CursePolicyState(itemId, List.of()); }

    public Optional<Entry> entry(int slot) {
        return entries.stream().filter(entry -> entry.slot() == slot).findFirst();
    }

    /** Legacy/untracked pairs may coexist; every tracked pair must match the actual ordered list. */
    public boolean matches(FusedEnchantmentList pairs) {
        if (pairs == null) return false;
        for (Entry entry : entries) {
            if (entry.slot() >= pairs.size() || !entry.pair().equals(pairs.pairs().get(entry.slot()))) return false;
        }
        return true;
    }

    /** Each new installation starts unbound and unreleased, even after extracting an identical pair. */
    public CursePolicyState install(int slot, UUID installationId, FusedPair pair) {
        if (entry(slot).isPresent()) throw new IllegalArgumentException("policy slot already occupied");
        List<Entry> next = new ArrayList<>(entries);
        next.add(new Entry(slot, installationId, pair, Optional.empty(), false));
        return new CursePolicyState(itemId, next);
    }

    /** The caller must prove the player is the legitimate carrier before assigning an owner. */
    public Optional<CursePolicyState> bind(int slot, UUID installationId, FusedPair pair, UUID owner) {
        Entry entry = entry(slot).orElse(null);
        if (entry == null || owner == null || !entry.installationId().equals(installationId)
            || !entry.pair().equals(pair) || !BINDING.equals(pair.secondaryId()) || entry.released()
            || (entry.boundOwner().isPresent() && !entry.boundOwner().get().equals(owner))) return Optional.empty();
        if (entry.boundOwner().isPresent()) return Optional.of(this);
        return Optional.of(replace(entry, new Entry(slot, installationId, pair, Optional.of(owner), false)));
    }

    /** Pure preparation only: the station must separately verify held identity, distance and fee atomically. */
    public Optional<CursePolicyState> release(UUID expectedItemId, int slot, UUID installationId,
                                              FusedPair pair, UUID owner) {
        Entry entry = entry(slot).orElse(null);
        if (!itemId.equals(expectedItemId) || entry == null || owner == null
            || !entry.installationId().equals(installationId) || !entry.pair().equals(pair)
            || !BINDING.equals(pair.secondaryId()) || entry.released()
            || entry.boundOwner().isEmpty() || !entry.boundOwner().get().equals(owner)) return Optional.empty();
        return Optional.of(replace(entry, new Entry(slot, installationId, pair, entry.boundOwner(), true)));
    }

    /** Preserve installation identity on a level/aberration change or an exact flip, never on replacement. */
    public Optional<CursePolicyState> transform(int slot, UUID installationId, FusedPair before, FusedPair after) {
        Entry entry = entry(slot).orElse(null);
        if (entry == null || after == null || !entry.installationId().equals(installationId)
            || !entry.pair().equals(before)) return Optional.empty();
        boolean sameDirection = before.primaryId().equals(after.primaryId()) && before.secondaryId().equals(after.secondaryId());
        if (!sameDirection && !before.flipped().equals(after)) return Optional.empty();
        return Optional.of(replace(entry, new Entry(slot, installationId, after, entry.boundOwner(), entry.released())));
    }

    /** Remove the entry for this pair and compact tracked indices without transferring their state. */
    public CursePolicyState removeAndCompact(int removedSlot) {
        if (removedSlot < 0 || removedSlot >= FusedEnchantmentList.HARD_MAX_VESSEL_SLOTS)
            throw new IllegalArgumentException("invalid removed slot");
        List<Entry> next = new ArrayList<>();
        for (Entry entry : entries) {
            if (entry.slot() == removedSlot) continue;
            int slot = entry.slot() > removedSlot ? entry.slot() - 1 : entry.slot();
            next.add(new Entry(slot, entry.installationId(), entry.pair(), entry.boundOwner(), entry.released()));
        }
        return new CursePolicyState(itemId, next);
    }

    private CursePolicyState replace(Entry before, Entry after) {
        List<Entry> next = new ArrayList<>(entries);
        next.set(next.indexOf(before), after);
        return new CursePolicyState(itemId, next);
    }

    public enum ReadStatus { ABSENT, VALID, INVALID }
    public record ReadResult(ReadStatus status, @Nullable CursePolicyState state) {}

    /** Invalid or future metadata is distinguished from absent legacy data; never silently migrate either. */
    public static ReadResult read(@Nullable CustomData data, FusedEnchantmentList actualPairs) {
        CompoundTag root = (data == null ? CustomData.EMPTY : data).copyTag();
        Tag encoded = root.get(STORAGE_KEY);
        if (encoded == null) return new ReadResult(ReadStatus.ABSENT, null);
        Optional<CursePolicyState> decoded = CODEC.parse(NbtOps.INSTANCE, encoded).result();
        return decoded.isPresent() && decoded.get().matches(actualPairs)
            ? new ReadResult(ReadStatus.VALID, decoded.get()) : new ReadResult(ReadStatus.INVALID, null);
    }

    /**
     * Prepare a replacement only if the old policy and old/new pair lists still match.
     * A future, corrupt or unexpectedly replaced tag is never overwritten as if legacy.
     * This does not commit an item mutation or charge a player.
     */
    public Optional<CustomData> writeIfUnchanged(@Nullable CustomData previous, FusedEnchantmentList oldPairs,
                                                  @Nullable CursePolicyState expectedOld, FusedEnchantmentList newPairs) {
        if (oldPairs == null || newPairs == null || !matches(newPairs)) return Optional.empty();
        ReadResult old = read(previous, oldPairs);
        if (old.status() == ReadStatus.INVALID
            || (expectedOld == null && old.status() != ReadStatus.ABSENT)
            || (expectedOld != null && (old.status() != ReadStatus.VALID || !expectedOld.equals(old.state())
                || !itemId.equals(expectedOld.itemId())))) return Optional.empty();
        Tag encoded = CODEC.encodeStart(NbtOps.INSTANCE, this).result().orElseThrow();
        CustomData result = (previous == null ? CustomData.EMPTY : previous)
            .update(root -> root.put(STORAGE_KEY, encoded.copy()));
        return Optional.of(result);
    }
}
