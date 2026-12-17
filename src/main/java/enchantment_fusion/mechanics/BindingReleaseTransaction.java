package enchantment_fusion.mechanics;

import enchantment_fusion.model.CursePolicyState;
import enchantment_fusion.model.FusedEnchantmentList;
import enchantment_fusion.model.FusedPair;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * Inert preparation logic for a future held-item station transaction. It is not
 * registered as a menu action and never changes an inventory or charges XP.
 * The eventual caller must validate a live server player, table block/distance,
 * menu, server thread, and exactly one inventory reference, then commit the
 * prepared copy and charge together without yielding or invoking client code.
 */
public final class BindingReleaseTransaction {
    private BindingReleaseTransaction() {}

    /** A successful preparation is not a completed purchase. */
    public record Prepared(ItemStack replacement, int levelsToCharge) {}

    public static final class Ticket {
        private final UUID nonce = UUID.randomUUID();
        private final UUID actor;
        private final Object menuIdentity;
        private final int containerId, inventorySlot, pairSlot, quotedFee;
        private final InteractionHand hand;
        private final ItemStack reference, snapshot;
        private final DataComponentType<FusedEnchantmentList> pairsType;
        private final UUID itemId, installationId;
        private final FusedPair pair;
        private boolean used;

        private Ticket(UUID actor, Object menuIdentity, int containerId, InteractionHand hand, int inventorySlot,
                       ItemStack reference, DataComponentType<FusedEnchantmentList> pairsType,
                       int pairSlot, int quotedFee, CursePolicyState state, CursePolicyState.Entry entry) {
            this.actor = actor; this.menuIdentity = menuIdentity; this.containerId = containerId;
            this.hand = hand; this.inventorySlot = inventorySlot; this.reference = reference;
            this.snapshot = reference.copy(); this.pairsType = pairsType; this.pairSlot = pairSlot;
            this.quotedFee = quotedFee; this.itemId = state.itemId(); this.installationId = entry.installationId();
            this.pair = entry.pair();
        }

        /** An unpredictable per-offer token prevents an old menu's request authorizing a new one. */
        public UUID nonce() { return nonce; }
        public int quotedFee() { return quotedFee; }
        public int pairSlot() { return pairSlot; }
        public InteractionHand hand() { return hand; }

        /**
         * Revalidate all stored evidence and produce a copy with only our policy entry changed.
         * All arguments except the supplied token must come from current server state, not a client.
         * A successful ticket is one-use even if the caller later abandons the prepared result.
         */
        public synchronized Optional<Prepared> prepare(UUID suppliedToken, UUID currentActor, Object currentMenu,
                                                        int currentContainerId, InteractionHand currentHand,
                                                        int currentInventorySlot, ItemStack currentStack,
                                                        int currentFee, int currentLevels, int identicalReferences,
                                                        boolean serverContextValid) {
            if (used || !serverContextValid || !nonce.equals(suppliedToken) || !actor.equals(currentActor)
                || menuIdentity != currentMenu || containerId != currentContainerId || hand != currentHand
                || inventorySlot != currentInventorySlot || currentStack != reference
                || currentStack == null || currentStack.isEmpty() || currentStack.getCount() != 1
                || !ItemStack.matches(snapshot, currentStack) || identicalReferences != 1
                || currentFee != quotedFee || currentFee < 0 || currentFee > 100 || currentLevels < currentFee) {
                return Optional.empty();
            }
            FusedEnchantmentList pairs = currentStack.getOrDefault(pairsType, FusedEnchantmentList.EMPTY);
            CustomData custom = currentStack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
            CursePolicyState.ReadResult read = CursePolicyState.read(custom, pairs);
            if (read.status() != CursePolicyState.ReadStatus.VALID || read.state() == null) return Optional.empty();
            CursePolicyState old = read.state();
            Optional<CursePolicyState> changed = old.release(itemId, pairSlot, installationId, pair, actor);
            if (changed.isEmpty()) return Optional.empty();
            Optional<CustomData> nextData = changed.get().writeIfUnchanged(custom, pairs, old, pairs);
            if (nextData.isEmpty()) return Optional.empty();
            ItemStack replacement = currentStack.copy();
            replacement.set(DataComponents.CUSTOM_DATA, nextData.get());
            used = true;
            return Optional.of(new Prepared(replacement, currentFee));
        }
    }

    /**
     * Issue only after the server independently established that the specified
     * hand/slot is held by this player in this particular live fusion-table menu.
     */
    public static Optional<Ticket> issue(@Nullable UUID actor, @Nullable Object menuIdentity, int containerId,
                                         @Nullable InteractionHand hand, int inventorySlot, @Nullable ItemStack held,
                                         @Nullable DataComponentType<FusedEnchantmentList> pairsType,
                                         int pairSlot, int quotedFee) {
        if (actor == null || menuIdentity == null || containerId < 0 || hand == null || held == null
            || held.isEmpty() || held.getCount() != 1 || pairsType == null || quotedFee < 0 || quotedFee > 100
            || !heldSlotMatches(hand, inventorySlot)) return Optional.empty();
        FusedEnchantmentList pairs = held.getOrDefault(pairsType, FusedEnchantmentList.EMPTY);
        CustomData custom = held.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CursePolicyState.ReadResult read = CursePolicyState.read(custom, pairs);
        if (read.status() != CursePolicyState.ReadStatus.VALID || read.state() == null) return Optional.empty();
        CursePolicyState state = read.state();
        CursePolicyState.Entry entry = state.entry(pairSlot).orElse(null);
        if (entry == null || entry.released() || !CursePolicyState.BINDING.equals(entry.pair().secondaryId())
            || entry.boundOwner().isEmpty() || !entry.boundOwner().get().equals(actor)) return Optional.empty();
        return Optional.of(new Ticket(actor, menuIdentity, containerId, hand, inventorySlot, held,
            pairsType, pairSlot, quotedFee, state, entry));
    }

    private static boolean heldSlotMatches(InteractionHand hand, int slot) {
        return hand == InteractionHand.MAIN_HAND ? Inventory.isHotbarSlot(slot) : slot == Inventory.SLOT_OFFHAND;
    }
}
