package enchantment_fusion;

import static org.junit.jupiter.api.Assertions.*;
import enchantment_fusion.mechanics.signatures.NoFireLightning;
import enchantment_fusion.mechanics.signatures.SignatureCatalog;
import enchantment_fusion.mechanics.signatures.ThunderAnchorMath;
import enchantment_fusion.mechanics.signatures.ThunderAnchorSkills;
import enchantment_fusion.model.FusedPair;
import enchantment_fusion.model.FusionCarrier;
import java.util.Set;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class ThunderAnchorTest {
    @Test void selectedOrderAndActualTridentCarrierAreRequired() {
        SignatureCatalog.reloadFromJson(null);
        FusedPair forward = FusedPair.clean(NoFireLightning.CHANNELING, 1, NoFireLightning.RIPTIDE, 3);
        assertTrue(ThunderAnchorSkills.isPair(forward));
        assertFalse(ThunderAnchorSkills.isPair(forward.flipped()));
        assertTrue(ThunderAnchorSkills.supportsCarrier(Set.of(FusionCarrier.TRIDENT)));
        assertFalse(ThunderAnchorSkills.supportsCarrier(Set.of(FusionCarrier.SPEAR, FusionCarrier.SWORD)));
        assertFalse(ThunderAnchorSkills.supportsCarrier(null));
    }
    @Test void directionKeepsOriginalSpeedAndRejectsInvalidOrDistantAnchors() {
        Vec3 guided = ThunderAnchorMath.guide(Vec3.ZERO, new Vec3(3, 4, 0), new Vec3(0, 0, 2));
        assertNotNull(guided);
        assertEquals(1.2D, guided.x, 1.0E-8D);
        assertEquals(1.6D, guided.y, 1.0E-8D);
        assertEquals(2.0D, guided.length(), 1.0E-8D);
        assertNotNull(ThunderAnchorMath.guide(Vec3.ZERO, new Vec3(24, 0, 0), new Vec3(1, 0, 0)));
        assertNull(ThunderAnchorMath.guide(Vec3.ZERO, new Vec3(24.01D, 0, 0), new Vec3(1, 0, 0)));
        assertNull(ThunderAnchorMath.guide(Vec3.ZERO, new Vec3(0.1D, 0, 0), new Vec3(1, 0, 0)));
        assertNull(ThunderAnchorMath.guide(Vec3.ZERO, new Vec3(1, 0, 0), Vec3.ZERO));
        assertNull(ThunderAnchorMath.guide(Vec3.ZERO, new Vec3(1, 0, 0), new Vec3(13, 0, 0)));
        assertNull(ThunderAnchorMath.guide(Vec3.ZERO, new Vec3(Double.NaN, 0, 0), new Vec3(1, 0, 0)));
        assertNull(ThunderAnchorMath.guide(null, Vec3.ZERO, new Vec3(1, 0, 0)));
    }
    @Test void contactRequiresARealBoundedSweptSegment() {
        Vec3 start = Vec3.ZERO, end = new Vec3(3, 0, 0);
        assertTrue(ThunderAnchorMath.touches(start, end, new Vec3(1.5D, 0.5D, 0), 1.0D));
        assertTrue(ThunderAnchorMath.touches(start, end, new Vec3(4, 0, 0), 1.0D));
        assertFalse(ThunderAnchorMath.touches(start, end, new Vec3(1.5D, 1.01D, 0), 1.0D));
        assertFalse(ThunderAnchorMath.touches(start, start, start, 1.0D));
        assertFalse(ThunderAnchorMath.touches(start, new Vec3(13, 0, 0), start, 1.0D));
        assertFalse(ThunderAnchorMath.touches(start, end, new Vec3(Double.POSITIVE_INFINITY, 0, 0), 1.0D));
        assertFalse(ThunderAnchorMath.touches(start, end, start, Double.NaN));
        assertFalse(ThunderAnchorMath.touches(start, end, start, 0));
    }
}
