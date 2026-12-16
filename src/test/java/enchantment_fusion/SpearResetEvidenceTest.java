package enchantment_fusion;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import enchantment_fusion.mechanics.signatures.SpearResetEvidence;
import org.junit.jupiter.api.Test;

/** Pure reset-state tests; these do not prove Mixin ordering or a real game packet sequence. */
final class SpearResetEvidenceTest {
    @Test void exactlyOneScopedAttackResetMayComplete() {
        SpearResetEvidence evidence = new SpearResetEvidence();
        assertFalse(evidence.isUnambiguous());
        evidence.begin();
        evidence.observe(true);
        assertFalse(evidence.isUnambiguous());
        evidence.end(true);
        assertTrue(evidence.isUnambiguous());
    }

    @Test void missingWrongDuplicateAndUnscopedResetsFailClosed() {
        SpearResetEvidence missing = new SpearResetEvidence();
        missing.begin(); missing.end(true);
        assertFalse(missing.isUnambiguous());

        SpearResetEvidence wrong = new SpearResetEvidence();
        wrong.begin(); wrong.observe(false); wrong.observe(true); wrong.end(true);
        assertFalse(wrong.isUnambiguous());

        SpearResetEvidence duplicate = new SpearResetEvidence();
        duplicate.begin(); duplicate.observe(true); duplicate.observe(true); duplicate.end(true);
        assertFalse(duplicate.isUnambiguous());

        SpearResetEvidence before = new SpearResetEvidence();
        before.observe(true); before.begin(); before.observe(true); before.end(true);
        assertFalse(before.isUnambiguous());

        SpearResetEvidence after = new SpearResetEvidence();
        after.begin(); after.observe(true); after.end(true); after.observe(true);
        assertFalse(after.isUnambiguous());
    }

    @Test void incompleteNestedRepeatedAndOutOfOrderCallsFailClosed() {
        SpearResetEvidence failed = new SpearResetEvidence();
        failed.begin(); failed.observe(true); failed.end(false);
        assertFalse(failed.isUnambiguous());

        SpearResetEvidence nested = new SpearResetEvidence();
        nested.begin(); nested.begin(); nested.observe(true); nested.end(true); nested.end(true);
        assertFalse(nested.isUnambiguous());

        SpearResetEvidence repeated = new SpearResetEvidence();
        repeated.begin(); repeated.observe(true); repeated.end(true);
        repeated.begin(); repeated.observe(true); repeated.end(true);
        assertFalse(repeated.isUnambiguous());

        SpearResetEvidence missingBegin = new SpearResetEvidence();
        missingBegin.end(true); missingBegin.begin(); missingBegin.observe(true); missingBegin.end(true);
        assertFalse(missingBegin.isUnambiguous());
    }
}
