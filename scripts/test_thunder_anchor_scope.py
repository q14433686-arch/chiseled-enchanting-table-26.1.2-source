"""Source-contract checks only; these do not execute Minecraft or validate Mixin ordering."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]


def source(path):
    return (ROOT / path).read_text(encoding="utf-8")


class ThunderAnchorScopeTest(unittest.TestCase):
    def test_projection_keeps_throw_available_and_uses_secondary_rank(self):
        riptide = source("src/main/java/enchantment_fusion/mechanics/signatures/GrapnelRiptide.java")
        self.assertIn("player.isShiftKeyDown() ? ThunderAnchorSkills.selected(stack) : null", riptide)
        self.assertIn("ThunderAnchorSkills.isPair(pair) ? pair.secondaryLevel() : pair.primaryLevel()", riptide)
        self.assertIn("return projectSound(stack, world, null, component, nativeSound)", riptide)
        self.assertIn("ThunderAnchorSkills.prepare", riptide)
        self.assertIn("ThunderAnchorSkills.synchronize", riptide)
        mixin = source("src/main/java/enchantment_fusion/mixin/TridentChargeHeavyCrushMixin.java")
        self.assertIn("original.call(player, requested.x, requested.y, requested.z)", mixin)
        self.assertIn("ThunderAnchorRecovery.spawned(projectile, owner, consumed)", mixin)

    def test_hit_and_pickup_are_bound_to_the_original_projectile(self):
        recovery = source("src/main/java/enchantment_fusion/mechanics/signatures/ThunderAnchorRecovery.java")
        for needle in ("owner.getUseItemRemainingTicks() != remaining", "!frame.hand.isEmpty()",
                       "GrapnelTridentFlight.valid", "LoyaltyGuard.eligibleTarget",
                       "ConfirmedMeleeMath.actualLoss", "ConfirmedLivingDamage.register",
                       "hit.source() != attack.source", "attack.observedLosses == 1",
                       "RealInventoryInsertion.capture", "pickup.receipt.inserted", "touch.trident.isRemoved()",
                       "RealInventoryInsertion.unique"):
            self.assertIn(needle, recovery)
        self.assertNotIn("getEntitiesOfClass", recovery)
        mixin = source("src/main/java/enchantment_fusion/mixin/TridentHeavyCrushMixin.java")
        self.assertIn("ThunderAnchorRecovery.beforeDamage", mixin)
        self.assertIn("ThunderAnchorRecovery.afterDamage", mixin)
        self.assertIn("ThunderAnchorRecovery.endEntity", mixin)
        self.assertIn("ThunderAnchorRecovery.endTouch", mixin)

    def test_only_actual_safe_segment_discharges_and_other_carriers_keep_legacy(self):
        skills = source("src/main/java/enchantment_fusion/mechanics/signatures/ThunderAnchorSkills.java")
        for needle in ("ConfirmedPlayerMove.register", "ThunderAnchorMath.touches", "VirtualCombatSight.clear",
                       "GrapnelPositionTargets.allowedOrigin", "DASHES.remove(owner.getUUID(), dash)",
                       "VirtualArc.chain", "new ClientboundSetEntityMotionPacket(owner)"):
            self.assertIn(needle, skills)
        moved = skills[skills.index("@Override public void moved"):skills.index("@Override public void invalid")]
        self.assertIn("dash.contactFrom = from", moved)
        self.assertNotIn("discharge(", moved)
        self.assertIn("!near(owner.position(), dash.last)", skills)
        self.assertIn("DASHES.remove(entry.getKey(), dash) && contact", skills)
        self.assertIn("ServerTickEvents.END_SERVER_TICK.register", source(
            "src/main/java/enchantment_fusion/mechanics/MatrixRuntimeHooks.java"))
        self.assertNotIn("setPos(", skills)
        self.assertNotIn("setBlock", skills)
        self.assertIn("ThunderAnchorSkills.isPair(pair) && !ThunderAnchorSkills.supportsCarrier(actual)",
                      source("src/main/java/enchantment_fusion/mechanics/DirectionalHostRules.java"))
        self.assertIn("ThunderAnchorSkills.applies(pair, hostStack)",
                      source("src/main/java/enchantment_fusion/mechanics/MatrixEffectExecutor.java"))


if __name__ == "__main__":
    unittest.main()
