package enchantment_fusion;

import static org.junit.jupiter.api.Assertions.*;

import enchantment_fusion.mechanics.EventDropRecallRules;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Geometry and clock tests only, not evidence that harvest or protection Mixins ran. */
class EventDropRecallRulesTest {
    @Test void boundedLifetimeRejectsExpiredAndReversedClocks() {
        assertTrue(EventDropRecallRules.active(10, 10));
        assertTrue(EventDropRecallRules.active(10, 109));
        assertFalse(EventDropRecallRules.active(10, 110));
        assertFalse(EventDropRecallRules.active(10, 9));
        assertFalse(EventDropRecallRules.active(-1, 0));
        assertFalse(EventDropRecallRules.active(1, Long.MIN_VALUE));
    }
    @Test void continuousEvidenceRejectsTeleportAndNonFinitePositions() {
        Vec3 origin = Vec3.ZERO;
        assertTrue(EventDropRecallRules.continuous(origin, new Vec3(2, 0, 0)));
        assertFalse(EventDropRecallRules.continuous(origin, new Vec3(2.01, 0, 0)));
        assertFalse(EventDropRecallRules.continuous(origin, new Vec3(Double.NaN, 0, 0)));
        assertFalse(EventDropRecallRules.continuous(null, origin));
    }
    @Test void velocityIsPhysicalFiniteBoundedAndNeverPointsAway() {
        Vec3 origin = Vec3.ZERO, target = new Vec3(8, 4, 0);
        Vec3 velocity = EventDropRecallRules.velocity(origin, target);
        assertTrue(velocity.length() > 0 && velocity.length() <= EventDropRecallRules.MAX_SPEED + 1.0E-9D);
        assertTrue(velocity.dot(target.subtract(origin)) > 0);
        assertEquals(Vec3.ZERO, EventDropRecallRules.velocity(origin, new Vec3(.1, 0, 0)));
        assertEquals(Vec3.ZERO, EventDropRecallRules.velocity(origin, new Vec3(17, 0, 0)));
        assertEquals(Vec3.ZERO, EventDropRecallRules.velocity(origin, new Vec3(Double.POSITIVE_INFINITY, 0, 0)));
        assertTrue(EventDropRecallRules.inRange(origin, new Vec3(16, 0, 0)));
        assertFalse(EventDropRecallRules.inRange(origin, new Vec3(16.001, 0, 0)));
    }
}
