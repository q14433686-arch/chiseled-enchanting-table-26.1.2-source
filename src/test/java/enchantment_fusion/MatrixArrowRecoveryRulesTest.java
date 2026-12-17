package enchantment_fusion;

import static org.junit.jupiter.api.Assertions.*;

import enchantment_fusion.mechanics.signatures.MatrixArrowRecoveryRules;
import org.junit.jupiter.api.Test;

/** Predicate tests do not replace a real launch, pickup, or Mixin gameplay test. */
class MatrixArrowRecoveryRulesTest {
    @Test void onlyOneAllowedTangibleVanillaArrowWithPhysicsIsEligible() {
        assertTrue(MatrixArrowRecoveryRules.eligible(true, true, false, false, 1));
        assertFalse(MatrixArrowRecoveryRules.eligible(false, true, false, false, 1));
        assertFalse(MatrixArrowRecoveryRules.eligible(true, false, false, false, 1));
        assertFalse(MatrixArrowRecoveryRules.eligible(true, true, true, false, 1));
        assertFalse(MatrixArrowRecoveryRules.eligible(true, true, false, true, 1));
        assertFalse(MatrixArrowRecoveryRules.eligible(true, true, false, false, 0));
        assertFalse(MatrixArrowRecoveryRules.eligible(true, true, false, false, 2));
    }

    @Test void pickupMustWaitForGroundAndVanillaShake() {
        assertFalse(MatrixArrowRecoveryRules.vanillaReady(false, 0));
        assertFalse(MatrixArrowRecoveryRules.vanillaReady(true, 1));
        assertTrue(MatrixArrowRecoveryRules.vanillaReady(true, 0));
        assertTrue(MatrixArrowRecoveryRules.vanillaReady(true, -1));
    }

    @Test void recoveryWindowHasBoundedExclusiveEndAndRejectsClockReversal() {
        assertTrue(MatrixArrowRecoveryRules.withinWindow(10, 10));
        assertTrue(MatrixArrowRecoveryRules.withinWindow(10, 109));
        assertFalse(MatrixArrowRecoveryRules.withinWindow(10, 110));
        assertFalse(MatrixArrowRecoveryRules.withinWindow(10, 9));
        assertFalse(MatrixArrowRecoveryRules.withinWindow(-1, 0));
        assertFalse(MatrixArrowRecoveryRules.withinWindow(1, Long.MIN_VALUE));
        assertTrue(MatrixArrowRecoveryRules.withinWindow(Long.MAX_VALUE - 1, Long.MAX_VALUE));
    }
}
