package enchantment_fusion;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import enchantment_fusion.mechanics.signatures.MeleeAttackThemes;
import enchantment_fusion.mechanics.signatures.MeleeSilkIntercept;
import enchantment_fusion.mechanics.signatures.MeleeSilkInterceptMath;
import enchantment_fusion.mechanics.signatures.MeleeSilkSealSkills;
import enchantment_fusion.mechanics.signatures.SignatureCatalog;
import enchantment_fusion.model.FusedPair;
import enchantment_fusion.model.FusionCarrier;
import java.util.Set;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

final class MeleeSilkInterceptTest {
    @Test void attackFirstOnlyAndAllFourSelectedHosts() {
        SignatureCatalog.reloadFromJson(null);
        try {
            for (String attack : new String[] {MeleeAttackThemes.SHARP, MeleeAttackThemes.SMITE, MeleeAttackThemes.BANE}) {
                FusedPair pair = FusedPair.clean(attack, 4, MeleeSilkSealSkills.SILK, 1);
                assertTrue(MeleeSilkIntercept.matches(pair), attack);
                assertFalse(MeleeSilkIntercept.matches(pair.flipped()), attack);
            }
            for (FusionCarrier role : new FusionCarrier[]{FusionCarrier.SWORD, FusionCarrier.AXE, FusionCarrier.SPEAR, FusionCarrier.MACE})
                assertTrue(MeleeSilkIntercept.supportsCarrier(Set.of(role)), role.toString());
            assertFalse(MeleeSilkIntercept.supportsCarrier(Set.of(FusionCarrier.TRIDENT)));
            assertFalse(MeleeSilkIntercept.supportsCarrier(Set.of(FusionCarrier.PICKAXE)));
            assertFalse(MeleeSilkIntercept.supportsCarrier(null));
        } finally { SignatureCatalog.reloadFromJson(null); }
    }
    @Test void datapackExactAndWildcardKeepPriority() {
        FusedPair smite = FusedPair.clean(MeleeAttackThemes.SMITE, 2, MeleeSilkSealSkills.SILK, 1);
        FusedPair bane = FusedPair.clean(MeleeAttackThemes.BANE, 2, MeleeSilkSealSkills.SILK, 1);
        try {
            SignatureCatalog.reloadFromJson(JsonParser.parseString("""
                {"signatures":{"custom":{"primary":"minecraft:smite","secondary":"minecraft:silk_touch"}}}
                """).getAsJsonObject());
            assertFalse(MeleeSilkIntercept.matches(smite));
            assertTrue(MeleeSilkIntercept.matches(bane));
            SignatureCatalog.reloadFromJson(JsonParser.parseString("""
                {"signatures":{"custom":{"primary":"*","secondary":"minecraft:silk_touch"}}}
                """).getAsJsonObject());
            assertFalse(MeleeSilkIntercept.matches(smite));
            assertFalse(MeleeSilkIntercept.matches(bane));
        } finally { SignatureCatalog.reloadFromJson(null); }
    }
    @Test void interceptRequiresFiniteApproachingArrowWithinFrontCone() {
        Vec3 eye = Vec3.ZERO, look = new Vec3(1, 0, 0), incoming = new Vec3(-2, 0, 0);
        assertTrue(MeleeSilkInterceptMath.incoming(eye, look, new Vec3(2, 0, 0), incoming));
        assertTrue(MeleeSilkInterceptMath.incoming(eye, look, new Vec3(3.5, 0, 0), incoming));
        assertFalse(MeleeSilkInterceptMath.incoming(eye, look, new Vec3(3.51, 0, 0), incoming));
        assertFalse(MeleeSilkInterceptMath.incoming(eye, look, new Vec3(.5, 0, 0), incoming));
        assertFalse(MeleeSilkInterceptMath.incoming(eye, look, new Vec3(-2, 0, 0), incoming));
        assertFalse(MeleeSilkInterceptMath.incoming(eye, look, new Vec3(2, 2, 0), incoming));
        assertFalse(MeleeSilkInterceptMath.incoming(eye, look, new Vec3(2, 0, 0), new Vec3(2, 0, 0)));
        assertFalse(MeleeSilkInterceptMath.incoming(eye, look, new Vec3(2, 0, 0), new Vec3(-9, 0, 0)));
        assertFalse(MeleeSilkInterceptMath.incoming(eye, Vec3.ZERO, new Vec3(2, 0, 0), incoming));
        assertFalse(MeleeSilkInterceptMath.incoming(eye, look, new Vec3(Double.NaN, 0, 0), incoming));
        assertFalse(MeleeSilkInterceptMath.incoming(null, look, new Vec3(2, 0, 0), incoming));
    }
    @Test void pickupGuardKeepsTheStricterRuleForAllNineTransitions() {
        Pickup[] rules = {Pickup.ALLOWED, Pickup.CREATIVE_ONLY, Pickup.DISALLOWED};
        for (int before = 0; before < rules.length; before++) {
            for (int after = 0; after < rules.length; after++) {
                assertEquals(rules[Math.max(before, after)], MeleeSilkInterceptMath.restrictivePickup(rules[before], rules[after]),
                    rules[before] + " -> " + rules[after]);
            }
        }
    }
    @Test void redirectionKeepsSpeedAndRejectsInvalidInputs() {
        Vec3 result = MeleeSilkInterceptMath.redirect(new Vec3(0, 3, 4), new Vec3(-3, 4, 0));
        assertNotNull(result);
        assertEquals(5.0D, result.length(), 1.0E-8D);
        assertEquals(3.0D, result.y, 1.0E-8D);
        assertEquals(4.0D, result.z, 1.0E-8D);
        assertNull(MeleeSilkInterceptMath.redirect(Vec3.ZERO, new Vec3(1, 0, 0)));
        assertNull(MeleeSilkInterceptMath.redirect(new Vec3(1, 0, 0), Vec3.ZERO));
        assertNull(MeleeSilkInterceptMath.redirect(new Vec3(1, 0, 0), new Vec3(9, 0, 0)));
        assertNull(MeleeSilkInterceptMath.redirect(new Vec3(Double.NaN, 0, 0), new Vec3(1, 0, 0)));
    }
}
