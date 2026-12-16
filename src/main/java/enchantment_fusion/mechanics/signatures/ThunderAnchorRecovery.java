package enchantment_fusion.mechanics.signatures;

import enchantment_fusion.mechanics.MatrixEffectExecutor;
import enchantment_fusion.model.FusedPair;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Proven held throw, direct enemy damage, and pickup of that same projectile; never scan for equal items. */
public final class ThunderAnchorRecovery {
    private static final int LIMIT = 4096;
    private static final long FLIGHT_TICKS = 1200L, ANCHOR_TICKS = 200L;
    private static final Map<ThrownTrident, Flight> FLIGHTS = new WeakHashMap<>();
    private static final Map<ThrownTrident, Hit> HITS = new WeakHashMap<>();
    private static final ThreadLocal<Release> RELEASE = new ThreadLocal<>();
    private static final ThreadLocal<Attack> ATTACK = new ThreadLocal<>();
    private static final ThreadLocal<Touch> TOUCH = new ThreadLocal<>();
    private static boolean initialized;

    private record Flight(UUID owner, ResourceKey<Level> dimension, ItemStack stack, FusedPair pair, long expires) {}
    private record Hit(Flight flight, Vec3 position, long expires) {}
    public static final class Release {
        final @Nullable Release previous; final ServerPlayer owner; final ServerLevel level; final ItemStack hand, snapshot;
        final FusedPair pair; final EquipmentSlot slot; final long tick;
        @Nullable ThrownTrident spawned; boolean ambiguous;
        Release(@Nullable Release previous, ServerPlayer owner, ItemStack hand, FusedPair pair, EquipmentSlot slot) {
            this.previous = previous; this.owner = owner; level = owner.level(); this.hand = hand; snapshot = hand.copy();
            this.pair = pair; this.slot = slot; tick = level.getGameTime();
        }
    }
    public static final class Attack {
        final @Nullable Attack previous; final ServerPlayer owner; final ServerLevel level; final ThrownTrident trident;
        final Flight flight; final LivingEntity target; final Vec3 position; final long tick;
        @Nullable DamageSource source;
        int observedLosses; boolean damageSeen, confirmed, ambiguous;
        Attack(@Nullable Attack previous, ServerPlayer owner, ThrownTrident trident, Flight flight, LivingEntity target, Vec3 position) {
            this.previous = previous; this.owner = owner; level = owner.level(); this.trident = trident; this.flight = flight;
            this.target = target; this.position = position; tick = level.getGameTime();
        }
    }
    public static final class Damage {
        final Attack attack; final float health, absorption;
        Damage(Attack attack) { this.attack = attack; health = attack.target.getHealth(); absorption = attack.target.getAbsorptionAmount(); }
    }
    public static final class Touch {
        final @Nullable Touch previous; final ServerPlayer owner; final ServerLevel level; final ThrownTrident trident;
        final Hit hit; final ItemStack expected; final long tick;
        boolean ambiguous, pickupSeen, pickupSucceeded; @Nullable ItemStack inserted;
        Touch(@Nullable Touch previous, ServerPlayer owner, ThrownTrident trident, Hit hit) {
            this.previous = previous; this.owner = owner; level = owner.level(); this.trident = trident; this.hit = hit;
            expected = hit.flight().stack().copy(); tick = level.getGameTime();
        }
    }
    public static final class Pickup {
        final Touch touch; final RealInventoryInsertion receipt;
        Pickup(Touch touch) { this.touch = touch; receipt = RealInventoryInsertion.capture(touch.owner.getInventory()); }
    }
    private ThunderAnchorRecovery() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        ConfirmedLivingDamage.register(ThunderAnchorRecovery::observeLoss);
    }
    /** Other or repeated losses to this target during the hit make its attribution ambiguous. */
    private static void observeLoss(ConfirmedLivingDamage.Hit hit) {
        Attack attack = ATTACK.get();
        if (attack == null || hit.victim() != attack.target) return;
        if (hit.level() != attack.level || attack.source == null || hit.source() != attack.source
            || ++attack.observedLosses != 1) attack.ambiguous = true;
    }

    private static boolean sameExceptWear(ItemStack before, ItemStack after) {
        if (before.isEmpty() || after.isEmpty() || before.getCount() != 1 || after.getCount() != 1
            || after.getDamageValue() < before.getDamageValue()) return false;
        ItemStack expected = before.copy(); expected.setDamageValue(after.getDamageValue());
        return ItemStack.matches(expected, after);
    }
    /** A fabricated releaseUsing elapsed argument alone cannot create throw provenance. */
    public static @Nullable Release beginRelease(ItemStack stack, Level level, LivingEntity user, int remaining) {
        Release previous = RELEASE.get(); if (previous != null) previous.ambiguous = true;
        if (!(user instanceof ServerPlayer owner) || owner.level() != level || !ThunderAnchorSkills.ready(owner)
            || MatrixEffectExecutor.isExecuting() || !owner.isUsingItem() || owner.getUseItem() != stack
            || owner.getUseItemRemainingTicks() != remaining || stack.getUseDuration(user) - remaining < 10
            || stack.getCount() != 1 || stack.nextDamageWillBreak()) return null;
        EquipmentSlot slot = owner.getUsedItemHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
        FusedPair pair = ThunderAnchorSkills.selected(stack);
        if (owner.getItemBySlot(slot) != stack || pair == null || !ThunderAnchorSkills.unambiguous(stack)) return null;
        Release frame = new Release(previous, owner, stack, pair, slot); RELEASE.set(frame); return frame;
    }
    /** The shared launch hook has already verified world insertion and the real projectile stack. */
    public static void spawned(Projectile projectile, LivingEntity user, ItemStack consumed) {
        Release frame = RELEASE.get(); if (frame == null) return;
        if (frame.spawned != null) { frame.ambiguous = true; return; }
        if (!(projectile instanceof ThrownTrident trident) || trident.getClass() != ThrownTrident.class
            || user != frame.owner || !frame.hand.isEmpty() || !sameExceptWear(frame.snapshot, consumed)
            || !ItemStack.matches(trident.getWeaponItem(), consumed)
            || !GrapnelTridentFlight.valid(frame.owner, trident, trident.getWeaponItem(), frame.pair)) return;
        frame.spawned = trident;
    }
    public static void endRelease(@Nullable Release frame, boolean result, boolean completed) {
        if (frame == null) return;
        try {
            ThrownTrident trident = frame.spawned;
            if (RELEASE.get() != frame || !completed || !result || frame.ambiguous || trident == null || !frame.hand.isEmpty()
                || frame.owner.level() != frame.level || frame.level.getGameTime() != frame.tick || !ThunderAnchorSkills.ready(frame.owner)
                || (!FLIGHTS.containsKey(trident) && FLIGHTS.size() >= LIMIT)) return;
            ItemStack source = trident.getWeaponItem();
            if (!sameExceptWear(frame.snapshot, source) || !ThunderAnchorSkills.unambiguous(source)
                || !GrapnelTridentFlight.valid(frame.owner, trident, source, frame.pair)) return;
            FLIGHTS.put(trident, new Flight(frame.owner.getUUID(), frame.level.dimension(), source, frame.pair, frame.tick + FLIGHT_TICKS));
        } finally {
            if (RELEASE.get() != frame) RELEASE.remove();
            else if (frame.previous == null) RELEASE.remove(); else RELEASE.set(frame.previous);
        }
    }
    private static boolean valid(ServerPlayer owner, ThrownTrident trident, Flight flight) {
        return ThunderAnchorSkills.ready(owner) && flight.owner().equals(owner.getUUID())
            && flight.dimension().equals(owner.level().dimension()) && owner.level().getGameTime() < flight.expires()
            && FLIGHTS.get(trident) == flight && ThunderAnchorSkills.unambiguous(flight.stack())
            && GrapnelTridentFlight.valid(owner, trident, flight.stack(), flight.pair());
    }
    public static @Nullable Attack beginEntity(ThrownTrident trident, EntityHitResult hit) {
        Attack previous = ATTACK.get(); if (previous != null) previous.ambiguous = true;
        if (!(trident.getOwner() instanceof ServerPlayer owner) || !(hit.getEntity() instanceof LivingEntity target)
            || target.level() != owner.level() || !LoyaltyGuard.eligibleTarget(owner, target)) return null;
        Flight flight = FLIGHTS.get(trident); Vec3 position = hit.getLocation();
        if (flight == null || !valid(owner, trident, flight) || !GrapnelPositionTargets.allowedOrigin(owner, position, false)) return null;
        Attack attack = new Attack(previous, owner, trident, flight, target, position); ATTACK.set(attack); return attack;
    }
    public static @Nullable Damage beforeDamage(ThrownTrident trident, Entity target, DamageSource source) {
        Attack attack = ATTACK.get();
        if (attack == null || attack.trident != trident || attack.target != target) return null;
        if (attack.damageSeen) { attack.ambiguous = true; return null; }
        attack.damageSeen = true;
        if (source.getDirectEntity() != trident || source.getEntity() != attack.owner
            || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.is(DamageTypeTags.BYPASSES_EFFECTS)
            || source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS)) return null;
        attack.source = source;
        return new Damage(attack);
    }
    public static void afterDamage(@Nullable Damage damage, boolean accepted) {
        if (damage == null) return;
        Attack attack = damage.attack;
        if (ATTACK.get() != attack) { attack.ambiguous = true; return; }
        attack.confirmed = accepted && !attack.ambiguous && attack.observedLosses == 1
            && ConfirmedMeleeMath.actualLoss(damage.health, damage.absorption,
                attack.target.getHealth(), attack.target.getAbsorptionAmount()) > 0;
    }
    public static void endEntity(@Nullable Attack attack, boolean completed) {
        if (attack == null) return;
        try {
            if (ATTACK.get() != attack || !completed || attack.ambiguous || !attack.damageSeen || !attack.confirmed
                || attack.owner.level() != attack.level || attack.level.getGameTime() != attack.tick
                || !valid(attack.owner, attack.trident, attack.flight)
                || !GrapnelPositionTargets.allowedOrigin(attack.owner, attack.position, false)
                || (!HITS.containsKey(attack.trident) && HITS.size() >= LIMIT)) return;
            HITS.put(attack.trident, new Hit(attack.flight, attack.position, attack.tick + ANCHOR_TICKS));
            attack.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, attack.position.x, attack.position.y, attack.position.z,
                8, 0.15D, 0.15D, 0.15D, 0.01D);
        } finally {
            if (ATTACK.get() != attack) ATTACK.remove();
            else if (attack.previous == null) ATTACK.remove(); else ATTACK.set(attack.previous);
        }
    }
    private static boolean validHit(ServerPlayer owner, ThrownTrident trident, Hit hit) {
        return HITS.get(trident) == hit && owner.level().getGameTime() < hit.expires() && valid(owner, trident, hit.flight())
            && GrapnelPositionTargets.allowedOrigin(owner, hit.position(), false);
    }
    /** Both ordinary ground pickup and an independent real Loyalty return are allowed. */
    public static @Nullable Touch beginTouch(ThrownTrident trident, Player player) {
        Touch previous = TOUCH.get(); if (previous != null) previous.ambiguous = true;
        if (!(player instanceof ServerPlayer owner)) return null;
        Hit hit = HITS.get(trident);
        if (hit == null || !validHit(owner, trident, hit) || trident.pickup != AbstractArrow.Pickup.ALLOWED
            || !owner.getBoundingBox().inflate(1.0D, 0.5D, 1.0D).intersects(trident.getBoundingBox())) return null;
        Touch touch = new Touch(previous, owner, trident, hit); TOUCH.set(touch); return touch;
    }
    public static @Nullable Pickup beginPickup(ThrownTrident trident, Player player) {
        Touch touch = TOUCH.get();
        if (touch == null || touch.trident != trident || touch.owner != player) return null;
        if (touch.pickupSeen) { touch.ambiguous = true; return null; }
        touch.pickupSeen = true;
        if (!validHit(touch.owner, trident, touch.hit) || !ItemStack.matches(touch.hit.flight().stack(), touch.expected)) return null;
        return new Pickup(touch);
    }
    public static void endPickup(@Nullable Pickup pickup, boolean result, boolean completed) {
        if (pickup == null) return;
        Touch touch = pickup.touch;
        if (TOUCH.get() != touch || !completed || !result || touch.ambiguous || !validHit(touch.owner, touch.trident, touch.hit)
            || !ItemStack.matches(touch.hit.flight().stack(), touch.expected)) return;
        touch.inserted = pickup.receipt.inserted(touch.owner.getInventory(), touch.expected);
        touch.pickupSucceeded = touch.inserted != null;
    }
    public static void endTouch(@Nullable Touch touch, boolean completed) {
        if (touch == null) return;
        try {
            if (TOUCH.get() != touch || !completed || touch.ambiguous || !touch.pickupSucceeded || touch.inserted == null
                || HITS.get(touch.trident) != touch.hit || !touch.trident.isRemoved() || touch.owner.level() != touch.level
                || touch.level.getGameTime() != touch.tick || touch.tick >= touch.hit.expires() || !ThunderAnchorSkills.ready(touch.owner)
                || !ItemStack.matches(touch.inserted, touch.expected) || !RealInventoryInsertion.unique(touch.owner.getInventory(), touch.inserted)) return;
            ThunderAnchorSkills.markRecovered(touch.owner, touch.inserted, touch.hit.flight().pair(), touch.hit.position(), touch.hit.expires());
        } finally {
            if (touch.trident.isRemoved()) { HITS.remove(touch.trident); FLIGHTS.remove(touch.trident); }
            if (TOUCH.get() != touch) TOUCH.remove();
            else if (touch.previous == null) TOUCH.remove(); else TOUCH.set(touch.previous);
        }
    }
    public static void tickServer(MinecraftServer server) {
        FLIGHTS.entrySet().removeIf(entry -> {
            Flight flight = entry.getValue(); ServerPlayer owner = server.getPlayerList().getPlayer(flight.owner());
            return owner == null || !valid(owner, entry.getKey(), flight);
        });
        HITS.entrySet().removeIf(entry -> {
            Hit hit = entry.getValue(); ServerPlayer owner = server.getPlayerList().getPlayer(hit.flight().owner());
            if (owner == null || !validHit(owner, entry.getKey(), hit)) return true;
            if (owner.level().getGameTime() % 10 == 0)
                owner.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, hit.position().x, hit.position().y, hit.position().z,
                    2, 0.08D, 0.08D, 0.08D, 0.005D);
            return false;
        });
    }
    public static void clearPlayer(UUID owner) {
        HITS.values().removeIf(hit -> hit.flight().owner().equals(owner));
        FLIGHTS.values().removeIf(flight -> flight.owner().equals(owner));
    }
    public static void clearServer() { HITS.clear(); FLIGHTS.clear(); RELEASE.remove(); ATTACK.remove(); TOUCH.remove(); }
}
