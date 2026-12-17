package enchantment_fusion.mechanics;

import enchantment_fusion.mechanics.signatures.ConfirmedMeleeMath;
import enchantment_fusion.mechanics.signatures.ExperienceOrbCountAccess;
import enchantment_fusion.mechanics.signatures.PhantomVolley;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Scoped evidence for resources produced by one actual flying-blade damage call.
 * It never scans a neighborhood or rerolls loot. Any nested/foreign death, award,
 * mismatched source, merged orb, or missing observer fails closed.
 */
public final class FlightResourceCapture {
    private static final int MAX_ORBS = 64;
    private static final ThreadLocal<Frame> CURRENT = new ThreadLocal<>();
    private record OrbCandidate(ExperienceOrb orb, int value) {}
    public static final class Frame {
        final @Nullable Frame previous;
        final ServerLevel level; final ServerPlayer owner; final LivingEntity victim; final DamageSource source;
        final UUID flight; final Vec3 initialPos; final float health, absorption;
        boolean ambiguous, inLoot, inAward;
        int damageDepth, damageCalls, deathDepth, deathCalls, lootCalls, awardCalls, loopDepth, loopCalls, addDepth, awardAmount;
        @Nullable Vec3 deathPos, awardPos;
        @Nullable EntityLootProvenance.Scope loot;
        List<EntityLootProvenance.Verified> drops = List.of();
        final List<OrbCandidate> orbs = new ArrayList<>();
        private Frame(@Nullable Frame previous, ServerLevel level, ServerPlayer owner, LivingEntity victim,
                      DamageSource source, UUID flight, boolean eligible) {
            this.previous = previous; this.level = level; this.owner = owner; this.victim = victim; this.source = source;
            this.flight = flight; this.initialPos = victim.position(); this.health = victim.getHealth();
            this.absorption = victim.getAbsorptionAmount(); this.ambiguous = previous != null || !eligible;
        }
    }
    /** These tokens can only be created after the full accepted damage/death scope completes. */
    static final class ItemEvidence {
        final UUID owner, flight; final BlockPos origin;
        final net.minecraft.world.entity.item.ItemEntity entity; final ItemStack stack, snapshot;
        private ItemEvidence(Frame frame, EntityLootProvenance.Verified drop) {
            owner = frame.owner.getUUID(); flight = frame.flight; origin = BlockPos.containing(frame.deathPos);
            entity = drop.entity(); stack = drop.stack(); snapshot = drop.snapshot();
        }
    }
    static final class OrbEvidence {
        final UUID owner, flight; final BlockPos origin; final ExperienceOrb orb; final int value;
        private OrbEvidence(Frame frame, OrbCandidate candidate) {
            owner = frame.owner.getUUID(); flight = frame.flight; origin = BlockPos.containing(frame.deathPos);
            orb = candidate.orb(); value = candidate.value();
        }
    }
    private FlightResourceCapture() {}
    private static int count(ExperienceOrb orb) { return ((ExperienceOrbCountAccess) (Object) orb).ef$pickupCount(); }
    private static boolean eligible(ServerLevel level, ServerPlayer owner, LivingEntity victim, DamageSource source, UUID flight) {
        BlockPos pos = victim.blockPosition();
        return owner.level() == level && owner.isAlive() && !owner.isSpectator() && !owner.isCreative()
            && victim instanceof Mob && victim.level() == level && victim.isAlive() && !PhantomVolley.isProtected(owner, victim)
            && source.getEntity() == owner && source.getDirectEntity() == owner
            && level.isInWorldBounds(pos) && level.hasChunkAt(pos) && level.mayInteract(owner, pos)
            && ProjectilePathTracker.pathForEvent(flight, owner.getUUID(), level.dimension(), level.getGameTime()).isPresent();
    }
    /** Called only immediately around the blade's own target.hurtServer invocation. */
    static @Nullable Frame begin(ServerLevel level, ServerPlayer owner, LivingEntity victim, DamageSource source, UUID flight) {
        Frame previous = CURRENT.get(); if (previous != null) previous.ambiguous = true;
        boolean eligible = eligible(level, owner, victim, source, flight);
        if (!eligible && previous == null) return null;
        Frame frame = new Frame(previous, level, owner, victim, source, flight, eligible); CURRENT.set(frame); return frame;
    }
    public static @Nullable Frame enterDamage(LivingEntity victim, ServerLevel level, DamageSource source) {
        Frame frame = CURRENT.get(); if (frame == null) return null;
        frame.damageDepth++; frame.damageCalls++;
        if (frame.damageDepth != 1 || frame.damageCalls != 1 || frame.victim != victim || frame.level != level || frame.source != source)
            frame.ambiguous = true;
        return frame;
    }
    public static void leaveDamage(@Nullable Frame frame, boolean completed) {
        if (frame == null) return;
        if (CURRENT.get() != frame || frame.damageDepth <= 0 || !completed) frame.ambiguous = true;
        if (frame.damageDepth > 0) frame.damageDepth--;
    }
    public static @Nullable Frame enterDeath(LivingEntity victim, ServerLevel level, DamageSource source) {
        Frame frame = CURRENT.get(); if (frame == null) return null;
        frame.deathDepth++; frame.deathCalls++;
        Vec3 position = victim.position();
        if (frame.deathDepth != 1 || frame.deathCalls != 1 || frame.damageDepth != 1 || frame.victim != victim
            || frame.level != level || frame.source != source || !EventDropRecallRules.finite(position)
            || !EventDropRecallRules.continuous(frame.initialPos, position)) frame.ambiguous = true;
        else frame.deathPos = position;
        return frame;
    }
    public static void leaveDeath(@Nullable Frame frame, boolean completed) {
        if (frame == null) return;
        if (CURRENT.get() != frame || frame.deathDepth <= 0 || !completed || frame.inLoot || frame.inAward
            || frame.loopDepth != 0 || frame.addDepth != 0) frame.ambiguous = true;
        if (frame.deathDepth > 0) frame.deathDepth--;
    }

    /** Fallback only when another specialized loot observer has not claimed this loot call. */
    public static @Nullable EntityLootProvenance.Scope beginLoot(LivingEntity victim, ServerLevel level,
                                                                 DamageSource source, LootParams params) {
        Frame frame = CURRENT.get(); if (frame == null) return null;
        frame.lootCalls++;
        if (frame.ambiguous || frame.lootCalls != 1 || frame.inLoot || frame.deathDepth != 1 || frame.damageDepth != 1
            || frame.victim != victim || frame.level != level || frame.source != source || frame.deathPos == null
            || params.getLevel() != level || params.contextMap().getOptional(LootContextParams.THIS_ENTITY) != victim
            || params.contextMap().getOptional(LootContextParams.DAMAGE_SOURCE) != source
            || params.contextMap().getOptional(LootContextParams.ATTACKING_ENTITY) != frame.owner
            || params.contextMap().getOptional(LootContextParams.DIRECT_ATTACKING_ENTITY) != frame.owner
            || !frame.deathPos.equals(params.contextMap().getOptional(LootContextParams.ORIGIN))) {
            frame.ambiguous = true; return null;
        }
        frame.inLoot = true;
        frame.loot = EntityLootProvenance.open(level, frame.owner, victim, source);
        return frame.loot;
    }
    public static void endLoot(@Nullable EntityLootProvenance.Scope scope, boolean completed) {
        if (scope == null) return;
        List<EntityLootProvenance.Verified> drops = EntityLootProvenance.close(scope, completed);
        Frame frame = CURRENT.get();
        if (frame == null || frame.loot != scope || !frame.inLoot || !completed) {
            if (frame != null) frame.ambiguous = true; return;
        }
        frame.loot = null; frame.inLoot = false; frame.drops = drops;
    }

    /** Enter only the victim's actual vanilla death-XP award. Existing/merged orbs are never captured. */
    public static @Nullable Frame enterAward(LivingEntity victim, ServerLevel level, Vec3 pos, int amount) {
        Frame frame = CURRENT.get(); if (frame == null) return null;
        frame.awardCalls++;
        if (frame.ambiguous || frame.awardCalls != 1 || frame.inAward || frame.deathDepth != 1 || frame.damageDepth != 1
            || frame.victim != victim || frame.level != level || frame.deathPos == null || amount < 0
            || !EventDropRecallRules.finite(pos) || pos.distanceToSqr(frame.deathPos) > 1.0E-6D) {
            frame.ambiguous = true; return null;
        }
        frame.inAward = true; frame.awardAmount = amount; frame.awardPos = pos; return frame;
    }
    public static void leaveAward(@Nullable Frame frame, boolean completed) {
        if (frame == null) return;
        if (CURRENT.get() != frame || !frame.inAward || !completed || frame.loopDepth != 0 || frame.addDepth != 0)
            frame.ambiguous = true;
        frame.inAward = false;
    }
    public static @Nullable Frame enterAwardLoop(ServerLevel level, Vec3 pos, int amount) {
        Frame frame = CURRENT.get(); if (frame == null || !frame.inAward) return null;
        frame.loopDepth++; frame.loopCalls++;
        if (frame.level != level || frame.loopDepth != 1 || frame.loopCalls != 1
            || frame.awardPos == null || !frame.awardPos.equals(pos) || frame.awardAmount != amount) frame.ambiguous = true;
        return frame;
    }
    public static void leaveAwardLoop(@Nullable Frame frame, boolean completed) {
        if (frame == null) return;
        if (CURRENT.get() != frame || frame.loopDepth <= 0 || !completed || frame.addDepth != 0) frame.ambiguous = true;
        if (frame.loopDepth > 0) frame.loopDepth--;
    }
    public static @Nullable Frame enterOrbAdd(ServerLevel level) {
        Frame frame = CURRENT.get(); if (frame == null || !frame.inAward || frame.loopDepth != 1) return null;
        frame.addDepth++;
        if (frame.level != level || frame.addDepth != 1) frame.ambiguous = true;
        return frame;
    }
    public static void leaveOrbAdd(@Nullable Frame frame) {
        if (frame == null) return;
        if (CURRENT.get() != frame || frame.addDepth <= 0) frame.ambiguous = true;
        if (frame.addDepth > 0) frame.addDepth--;
    }
    public static void orbAdded(ServerLevel level, ExperienceOrb orb) {
        Frame frame = CURRENT.get();
        if (frame == null || !frame.inAward || frame.loopDepth != 1 || frame.addDepth != 1 || frame.level != level
            || frame.awardPos == null) return;
        if (frame.orbs.size() >= MAX_ORBS || orb.getClass() != ExperienceOrb.class || !orb.isAlive() || orb.level() != level
            || level.getEntity(orb.getUUID()) != orb || count(orb) != 1 || orb.getValue() <= 0
            || orb.position().distanceToSqr(frame.awardPos) > 1.0E-6D
            || frame.orbs.stream().anyMatch(candidate -> candidate.orb() == orb)) {
            frame.ambiguous = true; return;
        }
        frame.orbs.add(new OrbCandidate(orb, orb.getValue()));
    }

    /** Commit routing only after the exact call returned accepted damage and the death scope closed. */
    static void finish(@Nullable Frame frame, boolean completed, boolean accepted) {
        if (frame == null) return;
        if (CURRENT.get() != frame) { CURRENT.remove(); if (frame.previous != null) frame.previous.ambiguous = true; return; }
        if (frame.previous == null) CURRENT.remove(); else CURRENT.set(frame.previous);
        float loss = ConfirmedMeleeMath.actualLoss(frame.health, frame.absorption,
            frame.victim.getHealth(), frame.victim.getAbsorptionAmount());
        if (!FlightResourceRules.acceptedKill(completed, accepted, frame.ambiguous, frame.damageCalls, frame.deathCalls, loss)
            || frame.damageDepth != 0 || frame.deathDepth != 0 || frame.inLoot || frame.inAward
            || frame.loopDepth != 0 || frame.addDepth != 0 || frame.deathPos == null
            || !frame.victim.isDeadOrDying() || frame.victim.level() != frame.level || frame.owner.level() != frame.level
            || ProjectilePathTracker.pathForEvent(frame.flight, frame.owner.getUUID(), frame.level.dimension(), frame.level.getGameTime()).isEmpty()) return;
        for (EntityLootProvenance.Verified drop : frame.drops)
            EventDropRecall.offerFlight(frame.level, frame.owner, new ItemEvidence(frame, drop));
        if (frame.awardCalls != 1 || frame.loopCalls != 1 || frame.awardAmount <= 0 || frame.awardPos == null) return;
        long total = 0;
        for (OrbCandidate candidate : frame.orbs) {
            ExperienceOrb orb = candidate.orb();
            if (orb.isAlive() && orb.level() == frame.level && frame.level.getEntity(orb.getUUID()) == orb
                && count(orb) == 1 && candidate.value() > 0 && orb.getValue() == candidate.value()
                && orb.position().distanceToSqr(frame.awardPos) <= 1.0E-6D) total += candidate.value();
        }
        if (!FlightResourceRules.boundedAward(total, frame.awardAmount)) return;
        for (OrbCandidate candidate : frame.orbs) {
            ExperienceOrb orb = candidate.orb();
            if (orb.isAlive() && orb.level() == frame.level && frame.level.getEntity(orb.getUUID()) == orb
                && count(orb) == 1 && candidate.value() > 0 && orb.getValue() == candidate.value()
                && orb.position().distanceToSqr(frame.awardPos) <= 1.0E-6D)
                EventOrbRecall.offer(frame.level, frame.owner, new OrbEvidence(frame, candidate));
        }
    }
    public static void clear() { CURRENT.remove(); }
}
