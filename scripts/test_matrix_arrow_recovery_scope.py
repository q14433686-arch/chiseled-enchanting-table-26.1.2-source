"""Source-contract checks, not proof that Mixins or actual gameplay work."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "src/main/java/enchantment_fusion"


class MatrixArrowRecoveryScopeTest(unittest.TestCase):
    def test_return_never_mints_a_replacement_arrow(self):
        matrix = (JAVA / "mechanics/MatrixEffectExecutor.java").read_text()
        branch = matrix[matrix.index("case RETURN -> {"):matrix.index("case PIERCE -> {")]
        self.assertIn("MatrixArrowRecovery.request(level, player, trajectoryPathId)", branch)
        self.assertNotIn("new ItemStack(Items.ARROW", branch)
        self.assertNotIn("placeItemBackInInventory", branch)

    def test_only_live_launch_and_original_pickup_are_used(self):
        code = (JAVA / "mechanics/signatures/MatrixArrowRecovery.java").read_text()
        for fragment in ("ConfirmedArrow.isProvenLiveLaunch(owner, arrow)",
                         "pathForEvent(arrow.getUUID()", "path.sourceKind() == PathSourceKind.ARROW",
                         "current == pending.original()", "ItemStack.matches(current, pending.snapshot())",
                         "AbstractArrow.Pickup.ALLOWED", "DataComponents.INTANGIBLE_PROJECTILE",
                         "MatrixArrowRecoveryRules.vanillaReady", "VirtualCombatSight.clear",
                         "level.mayInteract(owner, block)", "PENDING.remove(arrow, pending)) arrow.playerTouch(owner)"):
            self.assertIn(fragment, code)
        for forbidden in ("new ItemStack(", "setNoPickUpDelay(", "teleportTo(", "setOwner("):
            self.assertNotIn(forbidden, code)
        self.assertNotRegex(code, r"\.pickup\s*=(?!=)")

    def test_owner_reassignment_seals_the_launch(self):
        confirmed = (JAVA / "mechanics/signatures/ConfirmedArrow.java").read_text()
        mixin = (JAVA / "mixin/ProjectileImpactFusionMixin.java").read_text()
        self.assertIn("flight != null && !flight.owner.equals(owner)) flight.invalid = true", confirmed)
        self.assertIn("flight != null && flight.published && !flight.invalid", confirmed)
        self.assertIn("ConfirmedArrow.observeOwner(arrow, ownerId)", mixin)

    def test_bounded_lifecycle_is_wired(self):
        main = (JAVA / "EnchantmentFusion.java").read_text()
        hooks = (JAVA / "mechanics/MatrixRuntimeHooks.java").read_text()
        code = (JAVA / "mechanics/signatures/MatrixArrowRecovery.java").read_text()
        self.assertIn("MatrixArrowRecovery.init()", main)
        for fragment in ("MatrixArrowRecovery.tickServer(server)", "MatrixArrowRecovery.clearServer()",
                         "MatrixArrowRecovery.clearPlayer(pid)", "MatrixArrowRecovery.clearPlayer(deadPlayer.getUUID())"):
            self.assertIn(fragment, hooks)
        self.assertIn("MAX_PENDING", code)
        self.assertIn("MAX_PER_OWNER", code)


if __name__ == "__main__":
    unittest.main()
