package enchantment_fusion.mechanics.signatures;

import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Bounded geometry for a real, collision-clipped dash toward an existing anchor. */
public final class ThunderAnchorMath {
    public static final double MAX_RANGE = 24.0D;
    private ThunderAnchorMath() {}
    private static boolean finite(@Nullable Vec3 value) {
        return value != null && Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
    }
    public static @Nullable Vec3 guide(@Nullable Vec3 from, @Nullable Vec3 anchor, @Nullable Vec3 original) {
        if (!finite(from) || !finite(anchor) || !finite(original)) return null;
        Vec3 direction = anchor.subtract(from); double distance = direction.lengthSqr(), speed = original.length();
        if (!Double.isFinite(distance) || distance < 0.25D || distance > MAX_RANGE * MAX_RANGE
            || !Double.isFinite(speed) || speed <= 1.0E-4D || speed > 12.0D) return null;
        return direction.normalize().scale(speed);
    }
    /** Euclidean swept-point distance; callers separately verify actual movement and block visibility. */
    public static boolean touches(@Nullable Vec3 from, @Nullable Vec3 to, @Nullable Vec3 anchor, double radius) {
        if (!finite(from) || !finite(to) || !finite(anchor) || !Double.isFinite(radius) || radius <= 0 || radius > 4.0D) return false;
        Vec3 line = to.subtract(from); double length = line.lengthSqr();
        if (!Double.isFinite(length) || length <= 1.0E-10D || length > 144.0D) return false;
        double t = Math.clamp(anchor.subtract(from).dot(line) / length, 0.0D, 1.0D);
        double distance = from.add(line.scale(t)).distanceToSqr(anchor);
        return Double.isFinite(distance) && distance <= radius * radius;
    }
}
