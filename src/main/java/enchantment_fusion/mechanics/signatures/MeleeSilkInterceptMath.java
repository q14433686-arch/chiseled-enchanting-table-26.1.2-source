package enchantment_fusion.mechanics.signatures;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Bounded front-cone selection and velocity preservation for one actual projectile. */
public final class MeleeSilkInterceptMath {
    public static final double MAX_REACH = 3.5D, MIN_REACH = 0.65D, MAX_SPEED = 8.0D;
    private MeleeSilkInterceptMath() {}
    private static boolean finite(@Nullable Vec3 value) {
        return value != null && Double.isFinite(value.x) && Double.isFinite(value.y) && Double.isFinite(value.z);
    }
    public static boolean incoming(@Nullable Vec3 eye, @Nullable Vec3 look, @Nullable Vec3 position, @Nullable Vec3 velocity) {
        if (!finite(eye) || !finite(look) || !finite(position) || !finite(velocity)) return false;
        Vec3 offset = position.subtract(eye);
        double distance = offset.lengthSqr(), direction = look.lengthSqr(), speed = velocity.lengthSqr();
        if (!Double.isFinite(distance) || !Double.isFinite(direction) || !Double.isFinite(speed)
            || distance < MIN_REACH * MIN_REACH || distance > MAX_REACH * MAX_REACH
            || direction < 1.0E-8D || speed < 0.04D || speed > MAX_SPEED * MAX_SPEED) return false;
        // Both the weapon and the incoming projectile must be substantially facing one another.
        return look.dot(offset) > 0.80D * Math.sqrt(direction * distance)
            && velocity.dot(offset) < -0.35D * Math.sqrt(speed * distance);
    }
    public static @Nullable Vec3 redirect(@Nullable Vec3 look, @Nullable Vec3 previousVelocity) {
        if (!finite(look) || !finite(previousVelocity)) return null;
        double direction = look.lengthSqr(), speed = previousVelocity.length();
        if (!Double.isFinite(direction) || direction < 1.0E-8D || !Double.isFinite(speed)
            || speed < 0.2D || speed > MAX_SPEED) return null;
        return look.normalize().scale(speed);
    }
    /** Keep the stricter vanilla rule if another hook changes pickup during our deflection. */
    public static AbstractArrow.Pickup restrictivePickup(AbstractArrow.Pickup before, AbstractArrow.Pickup after) {
        if (before == AbstractArrow.Pickup.DISALLOWED
            || before == AbstractArrow.Pickup.CREATIVE_ONLY && after == AbstractArrow.Pickup.ALLOWED) return before;
        return after;
    }
}
