package enchantment_fusion;

import static org.junit.jupiter.api.Assertions.*;

import enchantment_fusion.mechanics.signatures.ServerAirAttackMiss;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class ServerAirAttackMissTest {
    @Test void customRangeRejectsIntersectionsIncludingAnOriginInsideTheTarget() {
        AABB target = new AABB(2, -0.5, -0.5, 3, 0.5, 0.5);
        assertTrue(ServerAirAttackMiss.intersects(target, Vec3.ZERO, new Vec3(4, 0, 0), 0));
        assertTrue(ServerAirAttackMiss.intersects(target, new Vec3(2.5, 0, 0), new Vec3(4, 0, 0), 0));
        assertFalse(ServerAirAttackMiss.intersects(target, Vec3.ZERO, new Vec3(1, 0, 0), 0));
        assertFalse(ServerAirAttackMiss.intersects(target, new Vec3(0, 0, 1), new Vec3(4, 0, 1), 0));
        assertTrue(ServerAirAttackMiss.intersects(target, new Vec3(0, 0, 1), new Vec3(4, 0, 1), 0.6));
    }

    @Test void malformedGeometryFailsClosed() {
        AABB target = new AABB(2, -0.5, -0.5, 3, 0.5, 0.5);
        assertTrue(ServerAirAttackMiss.intersects(null, Vec3.ZERO, new Vec3(4, 0, 0), 0));
        assertTrue(ServerAirAttackMiss.intersects(target, null, new Vec3(4, 0, 0), 0));
        assertTrue(ServerAirAttackMiss.intersects(target, Vec3.ZERO, new Vec3(Double.NaN, 0, 0), 0));
        assertTrue(ServerAirAttackMiss.intersects(target, Vec3.ZERO, new Vec3(4, 0, 0), Double.NaN));
        assertTrue(ServerAirAttackMiss.intersects(target, Vec3.ZERO, new Vec3(4, 0, 0), -0.1));
        assertTrue(ServerAirAttackMiss.intersects(target, Vec3.ZERO, new Vec3(4, 0, 0), 1.1));
    }
}
