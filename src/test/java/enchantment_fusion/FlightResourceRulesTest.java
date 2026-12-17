package enchantment_fusion;

import static org.junit.jupiter.api.Assertions.*;

import enchantment_fusion.mechanics.FlightResourceRules;
import org.junit.jupiter.api.Test;

/** These necessary conditions do not exercise death, loot, XP insertion, or Mixin order. */
class FlightResourceRulesTest {
    @Test void onlyOneAcceptedCompletedUnambiguousLethalCallCanSettle() {
        assertTrue(FlightResourceRules.acceptedKill(true, true, false, 1, 1, 2.0F));
        assertFalse(FlightResourceRules.acceptedKill(false, true, false, 1, 1, 2));
        assertFalse(FlightResourceRules.acceptedKill(true, false, false, 1, 1, 2));
        assertFalse(FlightResourceRules.acceptedKill(true, true, true, 1, 1, 2));
        assertFalse(FlightResourceRules.acceptedKill(true, true, false, 0, 1, 2));
        assertFalse(FlightResourceRules.acceptedKill(true, true, false, 2, 1, 2));
        assertFalse(FlightResourceRules.acceptedKill(true, true, false, 1, 0, 2));
        assertFalse(FlightResourceRules.acceptedKill(true, true, false, 1, 2, 2));
        assertFalse(FlightResourceRules.acceptedKill(true, true, false, 1, 1, 0));
        assertFalse(FlightResourceRules.acceptedKill(true, true, false, 1, 1, Float.NaN));
        assertFalse(FlightResourceRules.acceptedKill(true, true, false, 1, 1, Float.POSITIVE_INFINITY));
    }
    @Test void capturedXpCannotExceedTheRealAwardOrBeZero() {
        assertTrue(FlightResourceRules.boundedAward(7, 7));
        assertTrue(FlightResourceRules.boundedAward(1, 7));
        assertFalse(FlightResourceRules.boundedAward(0, 7));
        assertFalse(FlightResourceRules.boundedAward(-1, 7));
        assertFalse(FlightResourceRules.boundedAward(8, 7));
        assertFalse(FlightResourceRules.boundedAward(1, 0));
        assertFalse(FlightResourceRules.boundedAward(Long.MAX_VALUE, Integer.MAX_VALUE));
    }
}
