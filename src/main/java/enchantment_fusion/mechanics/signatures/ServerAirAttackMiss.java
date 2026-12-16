package enchantment_fusion.mechanics.signatures;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A conservative server-side spatial check for a reported empty-air attack.
 * A swing packet by itself is only an animation and a client MISS is not authority.
 * This is evaluated against the server's current eye position, rotation and loaded
 * world, not against client-supplied coordinates. Packet provenance and the client's
 * more recent interpolated view are not provable from an animation packet.
 */
public final class ServerAirAttackMiss {
    private static final double MAX_REACH = 64.0D;
    private ServerAirAttackMiss() {}

    private static boolean finite(@Nullable Vec3 value) {
        return value != null && Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
    }
    private static boolean direction(Vec3 value) {
        return finite(value) && Math.abs(value.lengthSqr() - 1.0D) < 0.001D;
    }
    private static boolean reach(double value) { return Double.isFinite(value) && value >= 0 && value <= MAX_REACH; }

    /** Includes a ray beginning inside an entity, and fails closed on invalid numbers. */
    public static boolean intersects(AABB bounds, Vec3 from, Vec3 to, double margin) {
        if (bounds == null || !finite(from) || !finite(to) || !Double.isFinite(margin) || margin < 0 || margin > 1.0D
            || !Double.isFinite(bounds.minX) || !Double.isFinite(bounds.minY) || !Double.isFinite(bounds.minZ)
            || !Double.isFinite(bounds.maxX) || !Double.isFinite(bounds.maxY) || !Double.isFinite(bounds.maxZ)) return true;
        AABB box = bounds.inflate(margin);
        return box.contains(from) || box.clip(from, to).isPresent();
    }

    private static boolean clearBlocks(ServerPlayer player, Vec3 from, Vec3 to) {
        return player.level().clipIncludingBorder(new ClipContext(from, to, ClipContext.Block.OUTLINE,
            ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS;
    }

    /**
     * Custom attack ranges use a wider native entity margin and head look. Checking
     * both head and body view from the eye is deliberately stricter than vanilla's
     * minimum-range and occlusion selection: ambiguous cases do not spend a skill.
     */
    private static boolean clearCustomRay(ServerPlayer player, Vec3 from, Vec3 direction, double distance, double margin) {
        Vec3 to = from.add(direction.scale(distance));
        if (!clearBlocks(player, from, to)) return false;
        AABB search = new AABB(from, to).inflate(1.0D + margin);
        for (Entity entity : player.level().getEntities(player, search, EntitySelector.CAN_BE_PICKED)) {
            if (intersects(entity.getBoundingBox(), from, to, margin)) return false;
        }
        return true;
    }

    public static boolean isMiss(ServerPlayer player, ItemStack weapon) {
        Vec3 from = player.getEyePosition(), view = player.getViewVector(1.0F), head = player.getHeadLookAngle();
        double blockReach = player.blockInteractionRange(), entityReach = player.entityInteractionRange();
        if (!finite(from) || !direction(view) || !direction(head) || !reach(blockReach) || !reach(entityReach)) return false;
        AttackRange custom = weapon.get(DataComponents.ATTACK_RANGE);
        double customReach = 0, customMargin = 0;
        if (custom != null) {
            Vec3 movement = player.getKnownMovement();
            double minimum = custom.effectiveMinRange(player), maximum = custom.effectiveMaxRange(player);
            customMargin = custom.hitboxMargin();
            if (!finite(movement) || !reach(minimum) || !reach(maximum) || !Double.isFinite(customMargin)
                || customMargin < 0 || customMargin > 1.0D) return false;
            customReach = Math.max(minimum, maximum + Math.max(0, movement.dot(head)));
            if (!reach(customReach)) return false;
        }

        // Never load chunks for a speculative client report. Include the extra
        // margin used by the entity search, on both possible server look rays.
        double viewReach = Math.max(Math.max(blockReach, entityReach), customReach);
        AABB bounds = new AABB(from, from.add(view.scale(viewReach))).inflate(2.0D);
        if (custom != null) bounds = bounds.minmax(new AABB(from, from.add(head.scale(customReach))).inflate(2.0D));
        if (!player.level().hasChunksAt(Mth.floor(bounds.minX), Mth.floor(bounds.minZ),
            Mth.floor(bounds.maxX), Mth.floor(bounds.maxZ))) return false;

        Vec3 blockEnd = from.add(view.scale(blockReach));
        if (!clearBlocks(player, from, blockEnd)) return false;
        Vec3 entityEnd = from.add(view.scale(entityReach));
        AABB search = player.getBoundingBox().expandTowards(view.scale(entityReach)).inflate(1.0D);
        var entity = ProjectileUtil.getEntityHitResult(player, from, entityEnd, search, EntitySelector.CAN_BE_PICKED,
            entityReach * entityReach);
        if (entity != null) return false;
        return custom == null || (clearCustomRay(player, from, view, customReach, customMargin)
            && clearCustomRay(player, from, head, customReach, customMargin));
    }
}
