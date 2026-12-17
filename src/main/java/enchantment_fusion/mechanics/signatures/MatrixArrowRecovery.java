package enchantment_fusion.mechanics.signatures;

import enchantment_fusion.mechanics.ProjectilePathTracker;
import enchantment_fusion.mechanics.ProjectilePathTracker.PathSourceKind;
import enchantment_fusion.mixin.AbstractArrowAccessor;
import enchantment_fusion.model.FusedEnchantmentList;
import enchantment_fusion.registry.FusionDataComponents;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.SpectralArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Generic RETURN may recover only the same real, central vanilla arrow observed at launch.
 * A hit is not a pickup: wait for normal ground/shake/pickup conditions and delegate to
 * vanilla. Never fabricate ammunition, teleport the arrow, or clear a pickup restriction.
 */
public final class MatrixArrowRecovery {
    private static final int MAX_PENDING = 1024, MAX_PER_OWNER = 64;
    private static final EquipmentSlot[] SECONDARY = {
        EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private record Pending(UUID owner, ResourceKey<Level> dimension, long born, ItemStack original, ItemStack snapshot) {}
    private static final Map<AbstractArrow, Pending> PENDING = new HashMap<>();
    private static final ConfirmedArrow.InsertionListener TRACE_FUSED_SHOTS = new ConfirmedArrow.InsertionListener() {
        @Override public @Nullable Object capture(ServerPlayer owner, ItemStack launcher) {
            if (hasPairs(launcher)) return Boolean.TRUE;
            for (EquipmentSlot slot : SECONDARY) if (hasPairs(owner.getItemBySlot(slot))) return Boolean.TRUE;
            return null;
        }
        @Override public void inserted(ServerPlayer owner, ItemStack launcher, AbstractArrow arrow, Object captured) {
            // ConfirmedArrow itself publishes the exact in-world launch. Nothing is awarded here.
        }
    };
    private MatrixArrowRecovery() {}
    public static void init() { ConfirmedArrow.registerInsertion(TRACE_FUSED_SHOTS); }

    private static boolean hasPairs(ItemStack stack) {
        return stack != null && !stack.isEmpty()
            && !stack.getOrDefault(FusionDataComponents.FUSED_PAIRS, FusedEnchantmentList.EMPTY).isEmpty();
    }
    private static boolean supported(AbstractArrow arrow) {
        return (arrow.getClass() == Arrow.class && arrow.getType() == EntityType.ARROW)
            || (arrow.getClass() == SpectralArrow.class && arrow.getType() == EntityType.SPECTRAL_ARROW);
    }
    private static boolean eligible(AbstractArrow arrow, ItemStack pickup) {
        return pickup != null && !pickup.isEmpty() && MatrixArrowRecoveryRules.eligible(supported(arrow),
            arrow.pickup == AbstractArrow.Pickup.ALLOWED, arrow.isNoPhysics(),
            pickup.has(DataComponents.INTANGIBLE_PROJECTILE), pickup.getCount());
    }
    private static boolean pathMatches(ServerLevel level, ServerPlayer owner, AbstractArrow arrow) {
        return ProjectilePathTracker.pathForEvent(arrow.getUUID(), owner.getUUID(), level.dimension(), level.getGameTime())
            .filter(path -> path.sourceKind() == PathSourceKind.ARROW).isPresent();
    }

    /** The caller has already selected RETURN and rolled its chance for this exact event. */
    public static boolean request(ServerLevel level, ServerPlayer owner, @Nullable UUID eventFlightId) {
        if (level == null || owner == null || eventFlightId == null || owner.level() != level
            || PENDING.size() >= MAX_PENDING) return false;
        Entity entity = level.getEntity(eventFlightId);
        if (!(entity instanceof AbstractArrow arrow) || PENDING.containsKey(arrow)
            || !ConfirmedArrow.isProvenLiveLaunch(owner, arrow) || !pathMatches(level, owner, arrow)) return false;
        ItemStack original = arrow.getPickupItemStackOrigin();
        if (!eligible(arrow, original)
            || PENDING.values().stream().filter(pending -> pending.owner().equals(owner.getUUID())).count() >= MAX_PER_OWNER)
            return false;
        PENDING.put(arrow, new Pending(owner.getUUID(), level.dimension(), level.getGameTime(), original, original.copy()));
        return true;
    }

    private static boolean unchanged(ServerLevel level, ServerPlayer owner, AbstractArrow arrow, Pending pending) {
        ItemStack current = arrow.getPickupItemStackOrigin();
        return pending.dimension().equals(level.dimension()) && owner.level() == level
            && MatrixArrowRecoveryRules.withinWindow(pending.born(), level.getGameTime())
            && ConfirmedArrow.isProvenLiveLaunch(owner, arrow) && pathMatches(level, owner, arrow)
            && current == pending.original() && ItemStack.matches(current, pending.snapshot()) && eligible(arrow, current);
    }

    /** One bounded server-side attempt after the original arrow is physically pickable. */
    public static void tickServer(MinecraftServer server) {
        for (var entry : List.copyOf(PENDING.entrySet())) {
            AbstractArrow arrow = entry.getKey(); Pending pending = entry.getValue();
            if (PENDING.get(arrow) != pending) continue;
            ServerPlayer owner = server.getPlayerList().getPlayer(pending.owner());
            ServerLevel level = server.getLevel(pending.dimension());
            if (owner == null || level == null || !unchanged(level, owner, arrow, pending)) {
                PENDING.remove(arrow, pending); continue;
            }
            if (!MatrixArrowRecoveryRules.vanillaReady(((AbstractArrowAccessor) (Object) arrow).ef$isInGround(), arrow.shakeTime)) continue;
            Vec3 position = arrow.position(), eye = owner.getEyePosition();
            if (!RangedTideMath.finite(position) || !RangedTideMath.finite(eye)
                || !RangedSilkMath.inRange(eye.distanceToSqr(position))) continue;
            BlockPos block = arrow.blockPosition();
            if (!level.isInWorldBounds(block) || !level.hasChunkAt(block) || !level.mayInteract(owner, block)) continue;
            Vec3 outward = eye.subtract(position);
            Vec3 endpoint = outward.lengthSqr() < .01D ? position : position.add(outward.normalize().scale(.1D));
            if (!VirtualCombatSight.clear(level, owner, eye, endpoint)) continue;
            // Consume the offer before calling vanilla: a full inventory leaves the same arrow
            // on the ground, and a reentrant callback cannot spend this offer a second time.
            if (PENDING.remove(arrow, pending)) arrow.playerTouch(owner);
        }
    }
    public static void clearPlayer(UUID owner) { PENDING.entrySet().removeIf(entry -> entry.getValue().owner().equals(owner)); }
    public static void clearServer() { PENDING.clear(); }
}
