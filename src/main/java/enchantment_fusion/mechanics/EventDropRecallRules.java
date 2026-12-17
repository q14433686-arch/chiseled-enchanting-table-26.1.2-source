package enchantment_fusion.mechanics;

import net.minecraft.world.phys.Vec3;

/** Bounded movement arithmetic; provenance and permissions must be established separately. */
public final class EventDropRecallRules {
    public static final long MAX_TICKS = 100L;
    public static final double MAX_DISTANCE = 16.0D, MAX_STEP_SQUARED = 4.0D, MAX_SPEED = .35D;
    private EventDropRecallRules() {}

    public static boolean finite(Vec3 v) {
        return v != null && Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z);
    }
    public static boolean active(long born, long now) {
        if (born < 0 || now < born) return false;
        long age = now - born;
        return age >= 0 && age < MAX_TICKS;
    }
    public static boolean continuous(Vec3 before, Vec3 now) {
        return finite(before) && finite(now) && before.distanceToSqr(now) <= MAX_STEP_SQUARED;
    }
    public static boolean inRange(Vec3 from, Vec3 to) {
        return finite(from) && finite(to) && from.distanceToSqr(to) <= MAX_DISTANCE * MAX_DISTANCE;
    }
    /** No teleport: produce only a small physical velocity towards the player. */
    public static Vec3 velocity(Vec3 from, Vec3 to) {
        if (!inRange(from, to)) return Vec3.ZERO;
        Vec3 delta = to.subtract(from);
        double distance = delta.length();
        return distance <= .2D ? Vec3.ZERO : delta.scale(Math.min(MAX_SPEED, distance * .18D) / distance);
    }
}
