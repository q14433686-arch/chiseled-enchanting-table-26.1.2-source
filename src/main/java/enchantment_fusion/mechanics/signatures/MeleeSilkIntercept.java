package enchantment_fusion.mechanics.signatures;

import enchantment_fusion.data.FusionMatrixRegistry;
import enchantment_fusion.mechanics.CompendiumDiscoveryTracker;
import enchantment_fusion.mixin.AbstractArrowAccessor;
import enchantment_fusion.model.FusedEnchantmentList;
import enchantment_fusion.model.FusedPair;
import enchantment_fusion.model.FusionCarrier;
import enchantment_fusion.registry.FusionDataComponents;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.SpectralArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 33.4/44.1 attack-first: hold and redirect one existing vanilla arrow, never make ammunition. */
public final class MeleeSilkIntercept {
    private static final int LIMIT = 256;
    private static final long HOLD_TICKS = 60L, REQUEST_TICKS = 2L;
    private static final double MAX_HOLD_DISTANCE = 6.0D;
    private static final Map<String, String> TAGS = Map.of(
        MeleeAttackThemes.SHARP, "enchantment_fusion.silk_reflect.sharp",
        MeleeAttackThemes.SMITE, "enchantment_fusion.silk_reflect.smite",
        MeleeAttackThemes.BANE, "enchantment_fusion.silk_reflect.bane");
    private static final Map<UUID, Held> HOLDS = new HashMap<>();
    private static final Map<AbstractArrow, Held> ARROWS = new IdentityHashMap<>();
    private static final Map<UUID, Request> REQUESTS = new HashMap<>();
    private static final ThreadLocal<SpearSwing> SPEAR = new ThreadLocal<>();
    private static final ThreadLocal<NormalSwing> NORMAL = new ThreadLocal<>();

    private record Request(ServerPlayer owner, ServerLevel level, ItemStack weapon, ItemStack weaponValue,
                           @Nullable FusedPair pair, long tick, boolean spear, @Nullable SoulBladeSkills.AirAttack blade) {}
    private static final class NormalSwing {
        final Request request; final Vec3 eye, look, head; boolean ambiguous;
        NormalSwing(Request request) {
            this.request = request; eye = request.owner().getEyePosition();
            look = request.owner().getLookAngle(); head = request.owner().getHeadLookAngle();
        }
    }
    public static final class SpearSwing {
        private final @Nullable SpearSwing previous;
        private final LivingEntity attacker;
        private final EquipmentSlot slot;
        private @Nullable Request request;
        private @Nullable Vec3 eye, look, head;
        private final SpearResetEvidence reset = new SpearResetEvidence();
        private boolean collision, ambiguous;
        private SpearSwing(@Nullable SpearSwing previous, LivingEntity attacker, EquipmentSlot slot) {
            this.previous = previous; this.attacker = attacker; this.slot = slot;
        }
    }
    private static final class Held {
        final UUID owner; final ServerLevel level; final ItemStack weapon; final FusedPair pair;
        final AbstractArrow arrow; final LivingEntity shooter; final Vec3 position, velocity;
        final ItemStack pickup, pickupValue; final @Nullable ItemStack launcher, launcherValue;
        final AbstractArrow.Pickup pickupRule; final double baseDamage; final int fireTicks, pierce;
        final boolean critical; final long created, expires;
        Held(ServerPlayer owner, ItemStack weapon, FusedPair pair, AbstractArrow arrow, LivingEntity shooter) {
            this.owner = owner.getUUID(); this.level = owner.level(); this.weapon = weapon; this.pair = pair;
            this.arrow = arrow; this.shooter = shooter; this.position = arrow.position(); this.velocity = arrow.getDeltaMovement();
            pickup = arrow.getPickupItemStackOrigin(); pickupValue = pickup.copy(); launcher = arrow.getWeaponItem();
            launcherValue = launcher == null ? null : launcher.copy(); pickupRule = arrow.pickup;
            baseDamage = ((AbstractArrowAccessor) (Object) arrow).ef$getBaseDamage(); fireTicks = arrow.getRemainingFireTicks();
            pierce = arrow.getPierceLevel(); critical = arrow.isCritArrow(); created = level.getGameTime(); expires = created + HOLD_TICKS;
        }
    }
    private MeleeSilkIntercept() {}
    public static void init() {
        MeleeAttackThemes.registerPrimaryTemplate("melee_silk_intercept", MeleeSilkIntercept::applies);
    }
    public static boolean matches(@Nullable FusedPair pair) {
        return pair != null && MeleeAttackThemes.isAttack(pair.primaryId()) && MeleeSilkSealSkills.SILK.equals(pair.secondaryId())
            && SignatureCatalog.resolve(pair).isEmpty();
    }
    public static boolean supportsCarrier(@Nullable Set<FusionCarrier> roles) { return MeleeSilkSealSkills.supportsCarrier(roles); }
    public static boolean applies(@Nullable FusedPair pair, @Nullable ItemStack stack) {
        return matches(pair) && stack != null && !stack.isEmpty() && supportsCarrier(FusionCarrier.classify(stack));
    }
    private static @Nullable FusedPair selected(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.isBroken()) return null;
        FusedPair found = null;
        for (FusedPair pair : stack.getOrDefault(FusionDataComponents.FUSED_PAIRS, FusedEnchantmentList.EMPTY).pairs()) {
            if (!applies(pair, stack)) continue;
            if (found != null) return null; // ambiguous pair provenance cannot seize another entity
            found = pair;
        }
        return found;
    }
    private static boolean canObserveMiss(ServerPlayer owner) {
        return owner.isAlive() && !owner.isSpectator() && owner.containerMenu == owner.inventoryMenu && !owner.isUsingItem();
    }
    private static boolean ready(ServerPlayer owner) {
        return canObserveMiss(owner) && !owner.isCreative() && !owner.hasInfiniteMaterials();
    }
    private static boolean close(Vec3 first, Vec3 second) { return first.distanceToSqr(second) <= 1.0E-8D; }
    private static boolean stationary(AbstractArrow arrow) { return arrow.getDeltaMovement().lengthSqr() <= 1.0E-10D; }
    private static boolean hasReflectionTag(AbstractArrow arrow) {
        return TAGS.values().stream().anyMatch(arrow.entityTags()::contains);
    }
    private static boolean airborne(AbstractArrow arrow) {
        return (arrow.getClass() == Arrow.class || arrow.getClass() == SpectralArrow.class) && arrow.isAlive()
            && !arrow.isPassenger() && !arrow.isVehicle() && !arrow.isNoPhysics()
            && !((AbstractArrowAccessor) (Object) arrow).ef$isInGround()
            && !PhantomVolley.isGhost(arrow) && !hasReflectionTag(arrow);
    }
    private static boolean hostile(ServerPlayer owner, LivingEntity shooter) {
        return shooter.level() == owner.level() && owner.level().getEntity(shooter.getUUID()) == shooter
            && LoyaltyGuard.eligibleTarget(owner, shooter)
            && GrapnelPositionTargets.allowedOrigin(owner, shooter.position(), false)
            && (!(shooter instanceof Player other) || other.canHarmPlayer(owner));
    }
    private static boolean candidate(ServerPlayer owner, AbstractArrow arrow, Vec3 eye, Vec3 look) {
        if (!airborne(arrow) || arrow.level() != owner.level() || owner.level().getEntity(arrow.getUUID()) != arrow
            || ARROWS.containsKey(arrow) || ((SilkHeldArrowAccess) (Object) arrow).ef$isSilkHeld()
            || !(arrow.getOwner() instanceof LivingEntity shooter) || !hostile(owner, shooter)) return false;
        Vec3 position = arrow.position();
        return MeleeSilkInterceptMath.incoming(eye, look, position, arrow.getDeltaMovement())
            && GrapnelPositionTargets.allowedOrigin(owner, position, false)
            && owner.level().noCollision(arrow, arrow.getBoundingBox())
            && VirtualCombatSight.clear(owner.level(), owner, eye, position);
    }
    private static boolean fullSwing(ServerPlayer owner, ItemStack weapon) {
        return !owner.cannotAttackWithItem(weapon, 5)
            && owner.getAttackStrengthScale(0.5F) >= FusionMatrixRegistry.serverSnapshot().economy().meleeFullCharge();
    }
    private static boolean sameRequestContext(ServerPlayer owner, Request request) {
        return request.owner() == owner && owner.level() == request.level() && canObserveMiss(owner)
            && owner.getMainHandItem() == request.weapon() && ItemStack.matches(request.weapon(), request.weaponValue())
            && request.weapon().isItemEnabled(owner.level().enabledFeatures())
            && (request.pair() == null || (ready(owner) && request.pair().equals(selected(request.weapon()))));
    }
    private static boolean validRequest(ServerPlayer owner, Request request) {
        long now = request.level().getGameTime();
        return now >= request.tick() && now - request.tick() <= REQUEST_TICKS && sameRequestContext(owner, request);
    }
    private static boolean actionStillValid(ServerPlayer owner, Request request) {
        if (!validRequest(owner, request)) return false;
        if (!request.spear()) {
            NormalSwing swing = NORMAL.get();
            return swing != null && swing.request == request && !swing.ambiguous && SPEAR.get() == null
                && close(swing.eye, owner.getEyePosition()) && close(swing.look, owner.getLookAngle())
                && close(swing.head, owner.getHeadLookAngle()) && fullSwing(owner, request.weapon());
        }
        SpearSwing swing = SPEAR.get();
        return swing != null && swing.request == request && swing.attacker == owner && !swing.ambiguous && !swing.collision
            && swing.reset.isUnambiguous() && swing.eye != null && swing.look != null && swing.head != null
            && close(swing.eye, owner.getEyePosition()) && close(swing.look, owner.getLookAngle())
            && close(swing.head, owner.getHeadLookAngle());
    }
    /** A client miss is only a short-lived request, not authority to spend either ability. */
    public static boolean requestAirAttack(ServerPlayer owner) {
        NormalSwing normal = NORMAL.get(); SpearSwing spear = SPEAR.get();
        if (normal != null || spear != null) {
            if (normal != null) normal.ambiguous = true;
            if (spear != null) spear.ambiguous = true;
            REQUESTS.remove(owner.getUUID()); return false;
        }
        Request previous = REQUESTS.remove(owner.getUUID());
        if (previous != null && validRequest(owner, previous)) return false; // overlapping reports are ambiguous
        ItemStack weapon = owner.getMainHandItem();
        if (!canObserveMiss(owner) || weapon.isEmpty() || !weapon.isItemEnabled(owner.level().enabledFeatures())
            || REQUESTS.size() >= LIMIT) return false;
        FusedPair pair = ready(owner) ? selected(weapon) : null;
        SoulBladeSkills.AirAttack blade = SoulBladeSkills.reserveAirAttack(owner);
        if (pair == null && blade == null) return false;
        REQUESTS.put(owner.getUUID(), new Request(owner, owner.level(), weapon, weapon.copy(), pair,
            owner.level().getGameTime(), weapon.has(DataComponents.PIERCING_WEAPON), blade));
        return true;
    }
    /** Normal miss branch sends this request immediately before vanilla's main-hand swing packet. */
    public static void onSwing(ServerPlayer owner, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return;
        Request request = REQUESTS.remove(owner.getUUID());
        NormalSwing nestedNormal = NORMAL.get(); SpearSwing nestedSpear = SPEAR.get();
        if (nestedNormal != null || nestedSpear != null) {
            if (nestedNormal != null) nestedNormal.ambiguous = true;
            if (nestedSpear != null) nestedSpear.ambiguous = true;
            return;
        }
        if (request == null || request.spear() || !validRequest(owner, request) || !fullSwing(owner, request.weapon())) return;
        NormalSwing swing = new NormalSwing(request); NORMAL.set(swing);
        try {
            if (!ServerAirAttackMiss.isMiss(owner, request.weapon()) || !actionStillValid(owner, request)) return;
            if (request.pair() != null && catchArrow(owner, request)) return;
            if (actionStillValid(owner, request) && ServerAirAttackMiss.isMiss(owner, request.weapon())
                && actionStillValid(owner, request)) SoulBladeSkills.resolveAirAttack(request.blade(), true, swing.look);
        } finally { NORMAL.remove(); }
    }
    /** Spear stabs reset charge during PiercingWeapon.attack, so validate it before the real attack. */
    public static SpearSwing beginSpear(LivingEntity attacker, EquipmentSlot slot, Object behavior) {
        SpearSwing previous = SPEAR.get(); NormalSwing normal = NORMAL.get();
        if (previous != null) previous.ambiguous = true;
        if (normal != null) normal.ambiguous = true;
        // Install the fence before querying the world, including for ineligible nested attacks.
        SpearSwing swing = new SpearSwing(previous, attacker, slot); SPEAR.set(swing);
        try {
            if (attacker instanceof ServerPlayer owner && slot == EquipmentSlot.MAINHAND) {
                Request pending = REQUESTS.remove(owner.getUUID());
                Vec3 eye = owner.getEyePosition(), look = owner.getLookAngle(), head = owner.getHeadLookAngle();
                if (normal == null && pending != null && pending.spear() && validRequest(owner, pending)
                    && pending.weapon().get(DataComponents.PIERCING_WEAPON) == behavior && fullSwing(owner, pending.weapon())
                    && ServerAirAttackMiss.isMiss(owner, pending.weapon()) && SPEAR.get() == swing && !swing.ambiguous
                    && validRequest(owner, pending) && fullSwing(owner, pending.weapon())
                    && close(eye, owner.getEyePosition()) && close(look, owner.getLookAngle()) && close(head, owner.getHeadLookAngle())) {
                    swing.request = pending; swing.eye = eye; swing.look = look; swing.head = head;
                }
            }
            return swing;
        } catch (RuntimeException | Error error) {
            restoreSpearScope(swing); throw error;
        }
    }
    private static void restoreSpearScope(SpearSwing swing) {
        if (SPEAR.get() != swing) {
            SPEAR.remove(); if (swing.previous != null) swing.previous.ambiguous = true;
        } else if (swing.previous == null) SPEAR.remove(); else SPEAR.set(swing.previous);
    }
    /** A later real attack or charge reset invalidates an uncorrelated miss request. */
    public static void invalidatePendingAttack(Player attacker) {
        NormalSwing normal = NORMAL.get();
        if (normal != null) normal.ambiguous = true;
        if (attacker instanceof ServerPlayer owner) REQUESTS.remove(owner.getUUID());
    }
    /** The native spear has exactly one scoped onAttack/resetOnlyAttackStrengthTicker call. */
    public static @Nullable SpearSwing beginSpearReset(LivingEntity attacker) {
        SpearSwing swing = SPEAR.get();
        if (swing == null) return null;
        if (swing.attacker != attacker) swing.ambiguous = true;
        else swing.reset.begin();
        return swing;
    }
    public static void endSpearReset(@Nullable SpearSwing swing, LivingEntity attacker, boolean completed) {
        if (swing == null) return;
        if (SPEAR.get() != swing || swing.attacker != attacker) { swing.ambiguous = true; return; }
        swing.reset.end(completed);
    }
    /** Any other charge reset during a spear action makes its miss observation ambiguous. */
    public static void attackChargeReset(Player player, boolean attackOnly) {
        invalidatePendingAttack(player);
        SpearSwing swing = SPEAR.get();
        if (swing != null && swing.attacker == player) swing.reset.observe(attackOnly);
    }
    /** A client-side MISS is not enough: the server spear ray may still have struck an entity. */
    public static void spearCollision(Player attacker, EquipmentSlot slot) {
        SpearSwing swing = SPEAR.get();
        if (swing == null) return;
        if (swing.attacker == attacker && swing.slot == slot) swing.collision = true;
        else swing.ambiguous = true;
    }
    /** Only an unambiguous, completed native spear miss can catch. */
    public static void endSpear(SpearSwing swing, boolean completed) {
        if (SPEAR.get() != swing) { restoreSpearScope(swing); return; }
        try {
            if (!completed || swing.collision || swing.ambiguous || swing.request == null
                || !swing.reset.isUnambiguous() || swing.eye == null || swing.look == null || swing.head == null) return;
            Request request = swing.request; ServerPlayer owner = request.owner();
            if (!actionStillValid(owner, request) || !ServerAirAttackMiss.isMiss(owner, request.weapon())
                || !actionStillValid(owner, request)) return;
            if (request.pair() != null && catchArrow(owner, request)) return;
            if (actionStillValid(owner, request) && ServerAirAttackMiss.isMiss(owner, request.weapon())
                && actionStillValid(owner, request)) {
                // Only the observed native reset may replace the ordinary post-action charge check.
                SoulBladeSkills.resolveAirAttack(request.blade(), false, swing.look);
            }
        } finally { restoreSpearScope(swing); }
    }
    private static boolean catchArrow(ServerPlayer owner, Request request) {
        if (request.pair() == null || !actionStillValid(owner, request) || HOLDS.containsKey(owner.getUUID()) || HOLDS.size() >= LIMIT) return false;
        ItemStack weapon = request.weapon(); FusedPair pair = request.pair();
        Vec3 eye = owner.getEyePosition(), look = owner.getLookAngle();
        AbstractArrow arrow = owner.level().getEntitiesOfClass(AbstractArrow.class, new AABB(eye, eye).inflate(MeleeSilkInterceptMath.MAX_REACH),
            projectile -> candidate(owner, projectile, eye, look)).stream()
            .min(Comparator.comparingDouble(projectile -> projectile.position().distanceToSqr(eye))).orElse(null);
        if (arrow == null || !(arrow.getOwner() instanceof LivingEntity shooter) || !actionStillValid(owner, request)
            || !ServerAirAttackMiss.isMiss(owner, weapon) || !actionStillValid(owner, request)
            || !candidate(owner, arrow, eye, look)) return false;
        Held held = new Held(owner, weapon, pair, arrow, shooter);
        if (!actionStillValid(owner, request) || HOLDS.containsKey(owner.getUUID()) || HOLDS.size() >= LIMIT || ARROWS.containsKey(arrow)
            || arrow.getOwner() != shooter || !close(arrow.position(), held.position) || !close(arrow.getDeltaMovement(), held.velocity)
            || !sameContents(held) || !actionStillValid(owner, request)) return false;
        HOLDS.put(owner.getUUID(), held); ARROWS.put(arrow, held);
        try {
            arrow.setDeltaMovement(Vec3.ZERO); arrow.needsSync = true;
            ((SilkHeldArrowAccess) (Object) arrow).ef$setSilkHeld(true);
        } catch (RuntimeException error) {
            resume(held); throw error;
        }
        if (!request.spear()) owner.resetAttackStrengthTicker(); // the native spear attack already reset its own charge
        owner.level().sendParticles(ParticleTypes.CRIT, held.position.x, held.position.y, held.position.z, 6, 0.08D, 0.08D, 0.08D, 0.01D);
        owner.sendSystemMessage(Component.translatable("message.enchantment_fusion.melee_silk_held"), true);
        return true;
    }
    private static boolean sameContents(Held held) {
        AbstractArrow arrow = held.arrow; ItemStack currentLauncher = arrow.getWeaponItem();
        return arrow.getPickupItemStackOrigin() == held.pickup && ItemStack.matches(held.pickup, held.pickupValue)
            && currentLauncher == held.launcher && (currentLauncher == null || ItemStack.matches(currentLauncher, held.launcherValue))
            && arrow.pickup == held.pickupRule && ((AbstractArrowAccessor) (Object) arrow).ef$getBaseDamage() == held.baseDamage
            && arrow.getRemainingFireTicks() == held.fireTicks && arrow.getPierceLevel() == held.pierce && arrow.isCritArrow() == held.critical;
    }
    private static boolean valid(ServerPlayer owner, Held held) {
        long now = held.level.getGameTime(); AbstractArrow arrow = held.arrow;
        return HOLDS.get(owner.getUUID()) == held && ARROWS.get(arrow) == held && owner.getUUID().equals(held.owner)
            && ready(owner) && owner.level() == held.level && now >= held.created && now < held.expires
            && owner.getMainHandItem() == held.weapon && held.pair.equals(selected(held.weapon))
            && arrow.level() == held.level && held.level.getEntity(arrow.getUUID()) == arrow && airborne(arrow)
            && arrow.getOwner() == held.shooter && hostile(owner, held.shooter)
            && close(arrow.position(), held.position) && stationary(arrow) && sameContents(held)
            && owner.getEyePosition().distanceToSqr(held.position) <= MAX_HOLD_DISTANCE * MAX_HOLD_DISTANCE
            && GrapnelPositionTargets.allowedOrigin(owner, held.position, false)
            && held.level.noCollision(arrow, arrow.getBoundingBox())
            && VirtualCombatSight.clear(held.level, owner, owner.getEyePosition(), held.position);
    }
    /** Client flag prevents local flight prediction; the server additionally verifies the real hold every tick. */
    public static boolean freeze(AbstractArrow arrow) {
        SilkHeldArrowAccess access = (SilkHeldArrowAccess) (Object) arrow;
        if (arrow.level().isClientSide()) return access.ef$isSilkHeld();
        Held held = ARROWS.get(arrow);
        if (held == null) { if (access.ef$isSilkHeld()) access.ef$setSilkHeld(false); return false; }
        ServerPlayer owner = held.level.getServer().getPlayerList().getPlayer(held.owner);
        if (owner == null || !valid(owner, held)) { resume(held); return false; }
        return true;
    }
    public static boolean blocksPickup(AbstractArrow arrow) { return ARROWS.containsKey(arrow); }
    /** A held or reflected arrow is not a new shot by its current owner. */
    public static boolean isolateLauncherEffects(@Nullable Entity entity) {
        return entity instanceof AbstractArrow arrow && (ARROWS.containsKey(arrow) || hasReflectionTag(arrow));
    }
    public static boolean hasEquipped(ServerPlayer owner) { return selected(owner.getMainHandItem()) != null; }
    /** Autosaves/crashes must reload the original real flight, not the transient zero-velocity hold. */
    public static Vec3 velocityForSave(Entity entity, Vec3 original) {
        if (!(entity instanceof AbstractArrow arrow) || !(entity.level() instanceof ServerLevel)) return original;
        Held held = ARROWS.get(arrow);
        return held != null && arrow.isAlive() && arrow.level() == held.level && arrow.getOwner() == held.shooter
            && close(arrow.position(), held.position) && stationary(arrow) && close(original, Vec3.ZERO) ? held.velocity : original;
    }
    private static void detach(Held held) {
        HOLDS.remove(held.owner, held); ARROWS.remove(held.arrow, held);
        ((SilkHeldArrowAccess) (Object) held.arrow).ef$setSilkHeld(false);
    }
    /** Only restore our zero velocity; never recreate an entity or overwrite another mod's move. */
    private static void resume(Held held) {
        detach(held); AbstractArrow arrow = held.arrow;
        if (arrow.isAlive() && arrow.level() == held.level && arrow.getOwner() == held.shooter
            && close(arrow.position(), held.position) && stationary(arrow)) {
            arrow.setDeltaMovement(held.velocity); arrow.needsSync = true;
        }
    }
    /** Aim and press the skill key; crouch-key activation instead returns the original flight. */
    public static boolean activate(ServerPlayer owner) {
        Held held = HOLDS.get(owner.getUUID());
        if (held == null) return false;
        if (!valid(owner, held)) { resume(held); return false; }
        if (owner.isShiftKeyDown()) {
            resume(held); owner.sendSystemMessage(Component.translatable("message.enchantment_fusion.melee_silk_cancelled"), true); return true;
        }
        Vec3 velocity = MeleeSilkInterceptMath.redirect(owner.getLookAngle(), held.velocity);
        String tag = TAGS.get(held.pair.primaryId());
        if (velocity == null || tag == null || !held.arrow.addTag(tag)) { resume(held); return false; }
        detach(held);
        ProjectileDeflection directed = (projectile, defender, random) -> { projectile.setDeltaMovement(velocity); projectile.needsSync = true; };
        boolean success = false, completed = false, redirected = false;
        try {
            redirected = held.arrow.deflect(directed, owner, EntityReference.of(owner), true);
            completed = true;
        } finally {
            // Vanilla deflect uses setOwner(EntityReference), not AbstractArrow's public
            // setOwner(Entity) overload. A mixin may still change pickup during deflection;
            // retain whichever rule is stricter, without manufacturing ammunition.
            held.arrow.pickup = MeleeSilkInterceptMath.restrictivePickup(held.pickupRule, held.arrow.pickup);
            success = completed && redirected && held.arrow.isAlive() && held.arrow.getOwner() == owner
                && held.arrow.pickup == held.pickupRule;
            if (!success && held.arrow.getOwner() == held.shooter) {
                // If attribution changed before an exception, retain the guard marker instead of
                // leaving an unguarded player-owned projectile in the world.
                held.arrow.removeTag(tag);
                if (held.arrow.isAlive() && close(held.arrow.position(), held.position)
                    && (stationary(held.arrow) || close(held.arrow.getDeltaMovement(), velocity))) {
                    held.arrow.setDeltaMovement(held.velocity); held.arrow.needsSync = true;
                }
            }
        }
        if (!success) return false;
        owner.level().sendParticles(ParticleTypes.SWEEP_ATTACK, held.position.x, held.position.y, held.position.z, 1, 0, 0, 0, 0);
        owner.sendSystemMessage(Component.translatable("message.enchantment_fusion.melee_silk_released"), true);
        CompendiumDiscoveryTracker.recordDiscovery(owner, held.pair.primaryId(), held.pair.secondaryId());
        return true;
    }
    /** The marker persists with the real arrow so a reload cannot turn it against an ally. */
    public static boolean reflected(AbstractArrow arrow) { return hasReflectionTag(arrow); }
    public static boolean mayHit(AbstractArrow arrow, Entity target) {
        if (!(arrow.getOwner() instanceof ServerPlayer owner) || !(target instanceof LivingEntity living)) return false;
        String primary = null;
        for (var entry : TAGS.entrySet()) if (arrow.entityTags().contains(entry.getValue())) {
            if (primary != null) return false;
            primary = entry.getKey();
        }
        return primary != null && owner.isAlive() && !owner.isSpectator() && MeleeAttackThemes.eligible(owner, living, primary)
            && GrapnelPositionTargets.allowedOrigin(owner, living.position(), false);
    }
    public static void tickServer(MinecraftServer server) {
        // A missing or expired action is ambiguous: discard the observation without spending charge.
        REQUESTS.entrySet().removeIf(entry -> server.getPlayerList().getPlayer(entry.getKey()) != entry.getValue().owner()
            || !validRequest(entry.getValue().owner(), entry.getValue()));
        for (Held held : List.copyOf(HOLDS.values())) {
            ServerPlayer owner = server.getPlayerList().getPlayer(held.owner);
            if (owner == null || !valid(owner, held)) resume(held);
        }
    }
    public static void unloaded(AbstractArrow arrow) { Held held = ARROWS.get(arrow); if (held != null) resume(held); }
    public static void clearPlayer(UUID owner) {
        REQUESTS.remove(owner); Held held = HOLDS.get(owner); if (held != null) resume(held);
    }
    public static void clearServer() {
        REQUESTS.clear(); SPEAR.remove(); NORMAL.remove(); for (Held held : List.copyOf(HOLDS.values())) resume(held);
    }
}
