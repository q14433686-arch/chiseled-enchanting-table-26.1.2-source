package enchantment_fusion.mechanics.signatures;

import enchantment_fusion.mechanics.CompendiumDiscoveryTracker;
import enchantment_fusion.mechanics.SignaturePairs.SignatureEntry;
import enchantment_fusion.model.FusedEnchantmentList;
import enchantment_fusion.model.FusedPair;
import enchantment_fusion.model.FusionCarrier;
import enchantment_fusion.model.RetainedEnchant;
import enchantment_fusion.registry.FusionDataComponents;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Channeling -> Riptide: recover the real thrown item, then guide its next real Riptide toward the impact anchor. */
public final class ThunderAnchorSkills {
    private static final int LIMIT = 256, MAX_STEPS = 64;
    private static final long DASH_TICKS = 25L;
    private static final double CONTACT = 1.0D, MAX_PATH = 32.0D;
    private static final Map<UUID, Mark> MARKS = new HashMap<>();
    private static final Map<UUID, Dash> DASHES = new HashMap<>();
    private static boolean initialized;
    private record Mark(ItemStack stack, FusedPair pair, ResourceKey<Level> dimension, Vec3 position, long expires) {}
    public static final class Guidance {
        final Mark mark; final ServerPlayer owner; final EquipmentSlot slot; final Vec3 requested;
        Guidance(Mark mark, ServerPlayer owner, EquipmentSlot slot, Vec3 requested) {
            this.mark = mark; this.owner = owner; this.slot = slot; this.requested = requested;
        }
        public Vec3 requested() { return requested; }
    }
    private static final class Dash {
        final Mark mark; final EquipmentSlot slot; final ResourceKey<Level> dimension; final long expires; final Vec3 impulse;
        Vec3 last; @Nullable Vec3 contactFrom, contactTo; double traveled; int steps;
        Dash(Guidance guidance, Vec3 impulse) {
            mark = guidance.mark; slot = guidance.slot; dimension = guidance.owner.level().dimension();
            expires = guidance.owner.level().getGameTime() + DASH_TICKS; last = guidance.owner.position(); this.impulse = impulse;
        }
    }
    private ThunderAnchorSkills() {}
    public static void init() {
        if (initialized) return;
        initialized = true;
        ThunderAnchorRecovery.init();
        ConfirmedPlayerMove.register(new ConfirmedPlayerMove.Observer() {
            @Override public boolean interested(ServerPlayer owner) { return DASHES.containsKey(owner.getUUID()); }
            @Override public double maxStep() { return 12.0D; }
            @Override public @Nullable Object before(ServerPlayer owner, Vec3 requested) {
                Dash dash = DASHES.get(owner.getUUID());
                if (dash == null) return null;
                if (!valid(owner, dash) || !owner.isAutoSpinAttack() || owner.getWeaponItem() != dash.mark.stack()) {
                    DASHES.remove(owner.getUUID(), dash); return null;
                }
                return dash;
            }
            @Override public void moved(ServerPlayer owner, ConfirmedPlayerMove.Step step, @Nullable Object evidence) {
                Dash dash = DASHES.get(owner.getUUID());
                if (dash == null) return;
                if (evidence != dash || !valid(owner, dash) || !near(dash.last, step.from()) || dash.steps >= MAX_STEPS
                    || (dash.steps == 0 && !GrapnelRiptide.matchesDirection(step.to().subtract(step.from()), dash.impulse))) {
                    DASHES.remove(owner.getUUID(), dash); return;
                }
                double traveled = dash.traveled + step.from().distanceTo(step.to());
                if (!Double.isFinite(traveled) || traveled > MAX_PATH) { DASHES.remove(owner.getUUID(), dash); return; }
                dash.last = step.to(); dash.traveled = traveled; dash.steps++;
                double height = owner.getBbHeight() * 0.5D;
                Vec3 from = step.from().add(0, height, 0), to = step.to().add(0, height, 0);
                // The movement packet may still be rejected or corrected after Entity.move returns.
                // Record the collision now but wait for the end-of-tick position check before damage.
                if (dash.contactFrom == null && ThunderAnchorMath.touches(from, to, dash.mark.position(), CONTACT)
                    && GrapnelPositionTargets.allowedOrigin(owner, dash.mark.position(), false)
                    && VirtualCombatSight.clear(owner.level(), owner, from, dash.mark.position())) {
                    dash.contactFrom = from; dash.contactTo = to;
                }
            }
            @Override public void invalid(ServerPlayer owner) { DASHES.remove(owner.getUUID()); }
        });
    }
    public static boolean selectedSignature(@Nullable SignatureEntry entry) {
        return entry != null && NoFireLightning.SIGNATURE.equals(entry.id())
            && NoFireLightning.CHANNELING.equals(entry.primaryId()) && NoFireLightning.RIPTIDE.equals(entry.secondaryId());
    }
    public static boolean isPair(@Nullable FusedPair pair) { return NoFireLightning.isSelected(pair); }
    public static boolean supportsCarrier(@Nullable Set<FusionCarrier> roles) { return roles != null && roles.contains(FusionCarrier.TRIDENT); }
    public static boolean applies(@Nullable FusedPair pair, @Nullable ItemStack stack) {
        return isPair(pair) && stack != null && !stack.isEmpty() && supportsCarrier(FusionCarrier.classify(stack));
    }
    public static @Nullable FusedPair selected(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.isBroken()) return null;
        FusedPair best = null;
        for (FusedPair pair : stack.getOrDefault(FusionDataComponents.FUSED_PAIRS, FusedEnchantmentList.EMPTY).pairs())
            if (applies(pair, stack) && (best == null || pair.primaryLevel() > best.primaryLevel())) best = pair;
        return best;
    }
    static boolean unambiguous(ItemStack stack) {
        List<FusedPair> pairs = stack.getOrDefault(FusionDataComponents.FUSED_PAIRS, FusedEnchantmentList.EMPTY).pairs();
        List<RetainedEnchant> retained = stack.getOrDefault(FusionDataComponents.RETAINED_ENCHANTS, List.of());
        return pairs.stream().filter(pair -> pair.involves(NoFireLightning.CHANNELING)).count() == 1
            && pairs.stream().filter(pair -> pair.involves(NoFireLightning.RIPTIDE)).count() == 1
            && retained.stream().noneMatch(value -> NoFireLightning.CHANNELING.equals(value.id()) || NoFireLightning.RIPTIDE.equals(value.id()));
    }
    static boolean ready(ServerPlayer owner) {
        return owner.isAlive() && !owner.isSpectator() && !owner.isCreative() && !owner.hasInfiniteMaterials()
            && !owner.isPassenger() && !owner.getAbilities().flying && !owner.isFallFlying();
    }
    private static boolean near(Vec3 a, Vec3 b) { return a.distanceToSqr(b) <= 1.0E-6D; }
    private static boolean live(ServerPlayer owner, Mark mark) {
        return ready(owner) && owner.level().dimension().equals(mark.dimension()) && owner.level().getGameTime() < mark.expires()
            && mark.pair().equals(selected(mark.stack())) && unambiguous(mark.stack())
            && RealInventoryInsertion.unique(owner.getInventory(), mark.stack());
    }
    private static boolean valid(ServerPlayer owner, Dash dash) {
        return ready(owner) && owner.level().dimension().equals(dash.dimension) && owner.level().getGameTime() < dash.expires
            && owner.getItemBySlot(dash.slot) == dash.mark.stack() && dash.mark.pair().equals(selected(dash.mark.stack()))
            && unambiguous(dash.mark.stack()) && owner.level().getGameTime() < dash.mark.expires();
    }
    static void markRecovered(ServerPlayer owner, ItemStack inserted, FusedPair pair, Vec3 position, long expires) {
        if (!ready(owner) || expires <= owner.level().getGameTime() || !pair.equals(selected(inserted)) || !unambiguous(inserted)
            || !RealInventoryInsertion.unique(owner.getInventory(), inserted) || !GrapnelPositionTargets.allowedOrigin(owner, position, false)
            || (!MARKS.containsKey(owner.getUUID()) && MARKS.size() >= LIMIT)) return;
        MARKS.put(owner.getUUID(), new Mark(inserted, pair, owner.level().dimension(), position, expires));
        owner.sendSystemMessage(Component.translatable("message.enchantment_fusion.thunder_anchor_ready"), true);
    }
    /** Called inside the shared real release's own push; null leaves ordinary Riptide direction untouched. */
    static @Nullable Guidance prepare(ServerPlayer owner, ItemStack stack, FusedPair pair, EquipmentSlot slot, Vec3 original) {
        Mark mark = MARKS.get(owner.getUUID());
        if (mark == null || mark.stack() != stack || !mark.pair().equals(pair) || !live(owner, mark)
            || owner.getItemBySlot(slot) != stack || !owner.isShiftKeyDown()
            || !GrapnelPositionTargets.allowedOrigin(owner, mark.position(), false)
            || (!DASHES.containsKey(owner.getUUID()) && DASHES.size() >= LIMIT)) return null;
        Vec3 from = owner.position().add(0, owner.getBbHeight() * 0.5D, 0);
        Vec3 directed = ThunderAnchorMath.guide(from, mark.position(), original);
        return directed != null && VirtualCombatSight.clear(owner.level(), owner, from, mark.position())
            ? new Guidance(mark, owner, slot, directed) : null;
    }
    /** The client predicts vanilla's look direction; report any server-directed push even if later attribution fails. */
    static void synchronize(Guidance guidance) {
        ServerPlayer owner = guidance.owner;
        owner.hurtMarked = true;
        owner.connection.send(new ClientboundSetEntityMotionPacket(owner));
    }
    /** Consume only after the original release and its same actual push have completed. */
    static void released(@Nullable Guidance guidance, Vec3 actualImpulse) {
        if (guidance == null) return;
        ServerPlayer owner = guidance.owner; Mark mark = guidance.mark;
        if (!live(owner, mark) || owner.getItemBySlot(guidance.slot) != mark.stack() || !owner.isAutoSpinAttack()
            || owner.getWeaponItem() != mark.stack() || !GrapnelRiptide.matchesDirection(actualImpulse, guidance.requested)
            || !GrapnelPositionTargets.allowedOrigin(owner, mark.position(), false)
            || (!DASHES.containsKey(owner.getUUID()) && DASHES.size() >= LIMIT)
            || !MARKS.remove(owner.getUUID(), mark)) return;
        DASHES.put(owner.getUUID(), new Dash(guidance, actualImpulse));
    }
    private static boolean target(ServerPlayer owner, LivingEntity victim) {
        return victim.level() == owner.level() && LoyaltyGuard.eligibleTarget(owner, victim)
            && (!(victim instanceof Player player) || player.canHarmPlayer(owner))
            && GrapnelPositionTargets.allowedOrigin(owner, victim.position(), false);
    }
    private static void discharge(ServerPlayer owner, Mark mark) {
        owner.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, mark.position().x, mark.position().y, mark.position().z,
            18, 0.25D, 0.25D, 0.25D, 0.04D);
        float damage = Math.min(8.0F, 2.0F + 0.5F * Math.clamp(mark.pair().primaryLevel(), 1, 6)
            + 0.5F * Math.clamp(mark.pair().secondaryLevel(), 1, 6));
        VirtualArc.chain(owner, mark.position(), null, victim -> target(owner, victim), damage, 3);
        CompendiumDiscoveryTracker.recordDiscovery(owner, mark.pair().primaryId(), mark.pair().secondaryId());
    }
    public static void tickServer(MinecraftServer server) {
        MARKS.entrySet().removeIf(entry -> {
            ServerPlayer owner = server.getPlayerList().getPlayer(entry.getKey()); Mark mark = entry.getValue();
            if (owner == null || !live(owner, mark)) return true;
            if (owner.level().getGameTime() % 10 == 0 && GrapnelPositionTargets.allowedOrigin(owner, mark.position(), false))
                owner.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, mark.position().x, mark.position().y, mark.position().z,
                    2, 0.08D, 0.08D, 0.08D, 0.005D);
            return false;
        });
        for (var entry : List.copyOf(DASHES.entrySet())) {
            ServerPlayer owner = server.getPlayerList().getPlayer(entry.getKey()); Dash dash = entry.getValue();
            if (owner == null || !valid(owner, dash) || !near(owner.position(), dash.last)) {
                DASHES.remove(entry.getKey(), dash); continue;
            }
            Vec3 from = dash.contactFrom, to = dash.contactTo;
            if (from != null && to != null) {
                // The spin may end on a legitimate entity or block collision after this step.
                // Recheck the path and permission at settlement, and consume before callbacks.
                boolean contact = ThunderAnchorMath.touches(from, to, dash.mark.position(), CONTACT)
                    && GrapnelPositionTargets.allowedOrigin(owner, dash.mark.position(), false)
                    && VirtualCombatSight.clear(owner.level(), owner, from, dash.mark.position());
                if (DASHES.remove(entry.getKey(), dash) && contact) discharge(owner, dash.mark);
            } else if (!owner.isAutoSpinAttack() || owner.getWeaponItem() != dash.mark.stack()) {
                DASHES.remove(entry.getKey(), dash);
            }
        }
    }
    public static void clearPlayer(UUID owner) { MARKS.remove(owner); DASHES.remove(owner); }
    public static void clearServer() { MARKS.clear(); DASHES.clear(); }
}
