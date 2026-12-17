"""Architecture checks for the harvest route, not in-game provenance proof."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "src/main/java/enchantment_fusion"


class EventDropRecallScopeTest(unittest.TestCase):
    def test_matrix_defers_harvest_and_no_longer_scans_nearby_items(self):
        matrix = (ROOT / "mechanics/MatrixEffectExecutor.java").read_text()
        self.assertIn("firedTriggers.contains(TriggerType.ON_BLOCK_HARVEST)", matrix)
        self.assertEqual(2, matrix.count("if (harvestEvent) HarvestDropCapture.requestMatrixPull"))
        self.assertNotIn("pullNearbyDrops", matrix)
        self.assertNotIn("setNoPickUpDelay()", matrix)
        self.assertNotIn("getEntitiesOfClass(ItemEntity.class", matrix)

    def test_evidence_origin_and_success_order_are_explicit(self):
        capture = (ROOT / "mechanics/HarvestDropCapture.java").read_text()
        mixin = (ROOT / "mixin/ServerPlayerGameModeHarvestMixin.java").read_text()
        self.assertIn("private VerifiedDrop(ItemEntity entity, ItemStack stack, ItemStack snapshot)", capture)
        self.assertIn("loot.expected.get(stack)", capture)
        self.assertIn("item.getItem() != stack", capture)
        self.assertIn("frame.matrixCaptureCalls != 1", capture)
        self.assertIn("loot.verifiedCalls != 1", capture)
        self.assertIn("frame.matrixDrops = List.copyOf(loot.verified)", capture)
        self.assertLess(mixin.index("original.call(block, level, breaker, pos, state, blockEntity, lootTool)"),
                        mixin.index("HarvestDropCapture.prepareMatrixPull"))
        self.assertLess(mixin.index("if (destroyed &&"), mixin.index("HarvestDropCapture.commitMatrixPull"))
        self.assertLess(mixin.index("CrossDomainTransmutations.onPostDestroyBlockDrops"),
                        mixin.index("HarvestDropCapture.commitMatrixPull"))

    def test_recall_preserves_pickup_and_requires_unchanged_evidence_and_permissions(self):
        recall = (ROOT / "mechanics/EventDropRecall.java").read_text()
        for fragment in ("HarvestDropCapture.VerifiedDrop drop", "level.getEntity(item.getUUID()) == item",
                         "item.getItem() == stack", "ItemStack.matches(stack, drop.snapshot())",
                         "item.hasPickUpDelay()", "Objects.equals(route.thrower, thrower(item))",
                         "Objects.equals(route.target, target(item))", "permitted(level, owner, route.origin)",
                         "VirtualCombatSight.clear", "EventDropRecallRules.continuous",
                         "EventDropRecallRules.velocity", "item.setDeltaMovement(velocity)"):
            self.assertIn(fragment, recall)
        for forbidden in ("getEntitiesOfClass(", "teleportTo(", "setPos(", "setNoPickUpDelay(",
                          "setPickUpDelay(", "setTarget(", "setThrower(", "playerTouch(", "ExperienceOrb"):
            self.assertNotIn(forbidden, recall)

    def test_routes_have_bounded_lifecycle(self):
        code = (ROOT / "mechanics/EventDropRecall.java").read_text()
        hooks = (ROOT / "mechanics/MatrixRuntimeHooks.java").read_text()
        self.assertIn("MAX_ROUTES", code)
        self.assertIn("MAX_PER_OWNER", code)
        for fragment in ("EventDropRecall.tickServer(server)", "EventDropRecall.clearServer()",
                         "EventDropRecall.clearPlayer(pid)", "EventDropRecall.clearPlayer(deadPlayer.getUUID())"):
            self.assertIn(fragment, hooks)


if __name__ == "__main__":
    unittest.main()
