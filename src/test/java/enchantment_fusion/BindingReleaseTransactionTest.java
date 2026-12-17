package enchantment_fusion;

import static org.junit.jupiter.api.Assertions.*;

import enchantment_fusion.mechanics.BindingReleaseTransaction;
import enchantment_fusion.mechanics.BindingReleaseTransaction.Ticket;
import enchantment_fusion.model.CursePolicyState;
import enchantment_fusion.model.FusedEnchantmentList;
import enchantment_fusion.model.FusedPair;
import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Preparing a replacement is not an inventory commit or an in-game payment test. */
class BindingReleaseTransactionTest {
    private static DataComponentType<FusedEnchantmentList> PAIRS;
    private final UUID owner = UUID.randomUUID(), itemId = UUID.randomUUID(), installationId = UUID.randomUUID();
    private final Object menu = new Object();
    private final FusedPair binding = FusedPair.clean("minecraft:sharpness", 4, CursePolicyState.BINDING, 1);
    private final FusedPair other = FusedPair.clean("minecraft:protection", 3, CursePolicyState.VANISHING, 1);
    private final FusedEnchantmentList pairs = new FusedEnchantmentList(List.of(binding, other));

    @BeforeAll static void bootstrap() {
        SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();
        // A direct unregistered fixture component avoids altering Minecraft's frozen registries.
        PAIRS = DataComponentType.<FusedEnchantmentList>builder().persistent(FusedEnchantmentList.CODEC)
            .networkSynchronized(FusedEnchantmentList.STREAM_CODEC).build();
    }

    private ItemStack held() {
        ItemStack stack = new ItemStack(Holder.direct(Items.DIAMOND_SWORD));
        CursePolicyState state = CursePolicyState.empty(itemId).install(0, installationId, binding)
            .bind(0, installationId, binding, owner).orElseThrow().install(1, UUID.randomUUID(), other);
        CompoundTag original = new CompoundTag(); original.putString("other_mod:note", "keep");
        CustomData data = state.writeIfUnchanged(CustomData.of(original), FusedEnchantmentList.EMPTY, null, pairs).orElseThrow();
        stack.set(PAIRS, pairs); stack.set(DataComponents.CUSTOM_DATA, data);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Named sword"));
        stack.set(DataComponents.REPAIR_COST, 7);
        return stack;
    }

    private Ticket ticket(ItemStack item) {
        return BindingReleaseTransaction.issue(owner, menu, 7, InteractionHand.MAIN_HAND, 2, item, PAIRS, 0, 10).orElseThrow();
    }

    @Test void validPreparationKeepsPairOtherFusionAndUnrelatedDataWithoutChargingOrMutating() {
        ItemStack item = held(), before = item.copy(); Ticket ticket = ticket(item);
        var result = ticket.prepare(ticket.nonce(), owner, menu, 7, InteractionHand.MAIN_HAND, 2,
            item, 10, 12, 1, true).orElseThrow();
        assertEquals(10, result.levelsToCharge());
        assertTrue(ItemStack.matches(before, item), "the original item is untouched until a later commit");
        ItemStack replacement = result.replacement();
        assertNotSame(item, replacement);
        assertEquals(pairs, replacement.get(PAIRS));
        assertEquals(before.get(DataComponents.CUSTOM_NAME), replacement.get(DataComponents.CUSTOM_NAME));
        assertEquals(before.get(DataComponents.REPAIR_COST), replacement.get(DataComponents.REPAIR_COST));
        assertEquals(before.get(DataComponents.ENCHANTMENTS), replacement.get(DataComponents.ENCHANTMENTS));
        CustomData custom = replacement.get(DataComponents.CUSTOM_DATA);
        assertEquals("keep", custom.copyTag().getStringOr("other_mod:note", ""));
        CursePolicyState old = CursePolicyState.read(item.get(DataComponents.CUSTOM_DATA), pairs).state();
        CursePolicyState updated = CursePolicyState.read(custom, pairs).state();
        assertNotNull(old); assertNotNull(updated);
        assertFalse(old.entry(0).orElseThrow().released());
        assertTrue(updated.entry(0).orElseThrow().released());
        assertEquals(old.entry(1).orElseThrow(), updated.entry(1).orElseThrow());
        assertEquals(itemId, updated.itemId());
        assertTrue(ticket.prepare(ticket.nonce(), owner, menu, 7, InteractionHand.MAIN_HAND, 2,
            item, 10, 12, 1, true).isEmpty(), "one successful preparation consumes the offer");
    }

    @Test void staleOrForeignRequestsAndIncorrectFeesNeverPrepareAResult() {
        ItemStack item = held(); Ticket t = ticket(item); UUID token = t.nonce();
        assertTrue(t.prepare(UUID.randomUUID(), owner, menu, 7, InteractionHand.MAIN_HAND, 2, item, 10, 10, 1, true).isEmpty());
        assertTrue(t.prepare(token, UUID.randomUUID(), menu, 7, InteractionHand.MAIN_HAND, 2, item, 10, 10, 1, true).isEmpty());
        assertTrue(t.prepare(token, owner, new Object(), 7, InteractionHand.MAIN_HAND, 2, item, 10, 10, 1, true).isEmpty());
        assertTrue(t.prepare(token, owner, menu, 8, InteractionHand.MAIN_HAND, 2, item, 10, 10, 1, true).isEmpty());
        assertTrue(t.prepare(token, owner, menu, 7, InteractionHand.OFF_HAND, 2, item, 10, 10, 1, true).isEmpty());
        assertTrue(t.prepare(token, owner, menu, 7, InteractionHand.MAIN_HAND, 3, item, 10, 10, 1, true).isEmpty());
        assertTrue(t.prepare(token, owner, menu, 7, InteractionHand.MAIN_HAND, 2, item.copy(), 10, 10, 1, true).isEmpty());
        assertTrue(t.prepare(token, owner, menu, 7, InteractionHand.MAIN_HAND, 2, item, 27, 27, 1, true).isEmpty());
        assertTrue(t.prepare(token, owner, menu, 7, InteractionHand.MAIN_HAND, 2, item, 10, 9, 1, true).isEmpty());
        assertTrue(t.prepare(token, owner, menu, 7, InteractionHand.MAIN_HAND, 2, item, 10, 10, 2, true).isEmpty());
        assertTrue(t.prepare(token, owner, menu, 7, InteractionHand.MAIN_HAND, 2, item, 10, 10, 1, false).isEmpty());
        assertTrue(t.prepare(token, owner, menu, 7, InteractionHand.MAIN_HAND, 2, item, 10, 10, 1, true).isPresent());
    }

    @Test void inPlaceComponentOrPairChangesAndIdenticalReplacementInvalidateTheSnapshot() {
        ItemStack first = held(); Ticket nameTicket = ticket(first);
        first.set(DataComponents.CUSTOM_NAME, Component.literal("Changed"));
        assertTrue(nameTicket.prepare(nameTicket.nonce(), owner, menu, 7, InteractionHand.MAIN_HAND, 2,
            first, 10, 20, 1, true).isEmpty());
        ItemStack second = held(); Ticket pairTicket = ticket(second);
        second.set(PAIRS, new FusedEnchantmentList(List.of(binding.withPrimaryLevel(5), other)));
        assertTrue(pairTicket.prepare(pairTicket.nonce(), owner, menu, 7, InteractionHand.MAIN_HAND, 2,
            second, 10, 20, 1, true).isEmpty());
        ItemStack third = held(); Ticket copiedTicket = ticket(third); ItemStack copy = third.copy();
        assertTrue(ItemStack.matches(third, copy));
        assertTrue(copiedTicket.prepare(copiedTicket.nonce(), owner, menu, 7, InteractionHand.MAIN_HAND, 2,
            copy, 10, 20, 1, true).isEmpty());
    }

    @Test void onlyTheActualHeldSlotAndAnOwnedUnreleasedBindingCanReceiveATicket() {
        ItemStack item = held();
        assertTrue(BindingReleaseTransaction.issue(owner, menu, 7, InteractionHand.MAIN_HAND, 9, item, PAIRS, 0, 10).isEmpty());
        assertTrue(BindingReleaseTransaction.issue(owner, menu, 7, InteractionHand.OFF_HAND, 2, item, PAIRS, 0, 10).isEmpty());
        assertTrue(BindingReleaseTransaction.issue(UUID.randomUUID(), menu, 7, InteractionHand.MAIN_HAND, 2, item, PAIRS, 0, 10).isEmpty());
        assertTrue(BindingReleaseTransaction.issue(owner, menu, 7, InteractionHand.MAIN_HAND, 2, item, PAIRS, 1, 10).isEmpty());
        assertTrue(BindingReleaseTransaction.issue(owner, menu, 7, InteractionHand.MAIN_HAND, 2, item, PAIRS, 0, -1).isEmpty());
        assertTrue(BindingReleaseTransaction.issue(owner, menu, 7, InteractionHand.MAIN_HAND, 2, item, PAIRS, 0, 101).isEmpty());
        Ticket offhand = BindingReleaseTransaction.issue(owner, menu, 7, InteractionHand.OFF_HAND,
            Inventory.SLOT_OFFHAND, item, PAIRS, 0, 0).orElseThrow();
        assertEquals(0, offhand.prepare(offhand.nonce(), owner, menu, 7, InteractionHand.OFF_HAND,
            Inventory.SLOT_OFFHAND, item, 0, 0, 1, true).orElseThrow().levelsToCharge());
        ItemStack legacy = held(); legacy.remove(DataComponents.CUSTOM_DATA);
        assertTrue(BindingReleaseTransaction.issue(owner, menu, 7, InteractionHand.MAIN_HAND, 2, legacy, PAIRS, 0, 10).isEmpty());
        ItemStack corrupt = held(); CompoundTag root = new CompoundTag(); root.putString(CursePolicyState.STORAGE_KEY, "bad");
        corrupt.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        assertTrue(BindingReleaseTransaction.issue(owner, menu, 7, InteractionHand.MAIN_HAND, 2, corrupt, PAIRS, 0, 10).isEmpty());
    }
}
